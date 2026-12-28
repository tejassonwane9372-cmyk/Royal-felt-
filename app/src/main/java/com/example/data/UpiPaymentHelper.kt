package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import java.util.Locale

enum class UpiApp(
    val id: String,
    val label: String,
    val shortName: String,
    val packageName: String?
) {
    GPAY("gpay", "GPay UPI", "GPay", "com.google.android.apps.nbu.paisa.user"),
    PHONEPE("phonepe", "PhonePe UPI", "PhonePe", "com.phonepe.app"),
    PAYTM("paytm", "Paytm UPI", "Paytm", "net.one97.paytm"),
    BHIM("bhim", "BHIM UPI", "BHIM", "in.org.npci.upiapp"),
    OTHER("other", "Other UPI", "Other UPI", null);

    companion object {
        fun fromLabel(label: String): UpiApp =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) || it.shortName.equals(label, ignoreCase = true) }
                ?: OTHER
    }
}

sealed class UpiPaymentOutcome {
    data class Success(val txnId: String, val approvalRef: String, val rawStatus: String) : UpiPaymentOutcome()
    data class Submitted(val txnId: String, val rawStatus: String) : UpiPaymentOutcome()
    data class Cancelled(val message: String) : UpiPaymentOutcome()
    data class Failed(val message: String) : UpiPaymentOutcome()
}

object UpiPaymentHelper {

    val UPI_ID_REGEX = Regex("^[a-zA-Z0-9.\\-_]{2,}@[a-zA-Z]{2,}$")

    fun merchantVpa(): String = BuildConfig.UPI_MERCHANT_VPA.trim()

    fun merchantName(): String = BuildConfig.UPI_MERCHANT_NAME.trim().ifEmpty { "Royal Felt" }

    fun isValidUpiVpa(vpa: String): Boolean {
        val clean = vpa.trim()
        return clean.isNotEmpty() &&
            !clean.equals("NOT_CONFIGURED", ignoreCase = true) &&
            UPI_ID_REGEX.matches(clean)
    }

    fun isMerchantConfigured(): Boolean = isValidUpiVpa(merchantVpa())

    fun formatAmountForUpi(amountPaise: Long): String =
        String.format(Locale.US, "%.2f", amountPaise / 100.0)

    fun isAppInstalled(context: Context, app: UpiApp): Boolean {
        val pm = context.packageManager
        val genericIntent = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay"))
        return if (app.packageName != null) {
            val targeted = Intent(genericIntent).setPackage(app.packageName)
            pm.resolveActivity(targeted, 0) != null || pm.getLaunchIntentForPackage(app.packageName) != null
        } else {
            pm.resolveActivity(genericIntent, 0) != null
        }
    }

    fun getInstalledUpiAppIds(context: Context): Set<String> =
        UpiApp.entries.filter { isAppInstalled(context, it) }.map { it.id }.toSet()

    /**
     * Builds a real NPCI `upi://pay` Intent targeting the user's selected UPI app
     * when installed, or falls back to the system UPI chooser. Returns null if no
     * UPI app is installed on the device.
     */
    fun buildUpiPayIntent(
        context: Context,
        app: UpiApp,
        amountPaise: Long,
        merchantVpa: String = this.merchantVpa(),
        merchantName: String = this.merchantName(),
        txnRef: String,
        note: String = "Royal Felt wallet deposit"
    ): Intent? {
        if (!isValidUpiVpa(merchantVpa) || amountPaise <= 0L) return null
        val uri = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", merchantVpa.trim())
            .appendQueryParameter("pn", merchantName.trim())
            .appendQueryParameter("tr", txnRef)
            .appendQueryParameter("tn", note)
            .appendQueryParameter("am", formatAmountForUpi(amountPaise))
            .appendQueryParameter("cu", "INR")
            .build()

        val baseIntent = Intent(Intent.ACTION_VIEW, uri)
        val pm = context.packageManager

        if (app.packageName != null) {
            val targeted = Intent(baseIntent).setPackage(app.packageName)
            if (pm.resolveActivity(targeted, 0) != null) {
                return targeted
            }
        }

        if (pm.resolveActivity(baseIntent, 0) != null) {
            return Intent.createChooser(baseIntent, "Pay ₹${formatAmountForUpi(amountPaise)} via UPI")
        }
        return null
    }

    /**
     * Opens the selected UPI app so a player can inspect bank/payout credit history.
     * Note: Android UPI intents cannot push merchant payouts directly.
     */
    fun buildOpenUpiAppIntent(context: Context, app: UpiApp): Intent? {
        val pm = context.packageManager
        if (app.packageName != null) {
            val launch = pm.getLaunchIntentForPackage(app.packageName)
            if (launch != null) return launch
        }
        return null
    }

    /**
     * Parses an NPCI UPI app activity result strictly.
     * Client-side SUCCESS is NOT proof of settlement — a server-side payment gateway
     * webhook must verify every real-money transaction before crediting wallet balance.
     */
    fun parseUpiResult(resultCode: Int, data: Intent?): UpiPaymentOutcome {
        val rawResponse = data?.getStringExtra("response").orEmpty()
        return parseUpiResponseString(resultCode, rawResponse)
    }

    fun parseUpiResponseString(resultCode: Int, rawResponse: String): UpiPaymentOutcome {
        if (resultCode == Activity.RESULT_CANCELED && rawResponse.isBlank()) {
            return UpiPaymentOutcome.Cancelled("Payment cancelled before completion.")
        }
        if (rawResponse.isBlank()) {
            return UpiPaymentOutcome.Cancelled("No confirmation returned from UPI app.")
        }

        val pairs = rawResponse.split("&").mapNotNull { segment ->
            val idx = segment.indexOf('=')
            if (idx <= 0) null
            else segment.substring(0, idx).trim().lowercase(Locale.US) to
                segment.substring(idx + 1).trim()
        }.toMap()

        val status = pairs["status"].orEmpty().lowercase(Locale.US)
        val txnId = pairs["txnid"].orEmpty().ifBlank { pairs["txnref"].orEmpty() }
        val approvalRef = pairs["approvalrefno"].orEmpty()

        return when (status) {
            "success" -> UpiPaymentOutcome.Success(
                txnId = txnId,
                approvalRef = approvalRef,
                rawStatus = status
            )
            "submitted", "pending" -> UpiPaymentOutcome.Submitted(
                txnId = txnId,
                rawStatus = status
            )
            "failure", "failed", "declined" -> UpiPaymentOutcome.Failed(
                "UPI payment failed or was declined."
            )
            "cancelled", "canceled" -> UpiPaymentOutcome.Cancelled(
                "Payment cancelled in UPI app."
            )
            else -> if (resultCode == Activity.RESULT_OK) {
                UpiPaymentOutcome.Submitted(txnId = txnId, rawStatus = status.ifBlank { "unknown" })
            } else {
                UpiPaymentOutcome.Cancelled("Payment was not completed.")
            }
        }
    }
}
