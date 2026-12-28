package com.example.data

import android.app.Activity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiPaymentHelperTest {

    @Test
    fun isValidUpiVpa_acceptsRealFormatsAndRejectsPlaceholders() {
        assertTrue(UpiPaymentHelper.isValidUpiVpa("royalfelt@icici"))
        assertTrue(UpiPaymentHelper.isValidUpiVpa("player.name-1@okaxis"))
        assertFalse(UpiPaymentHelper.isValidUpiVpa(""))
        assertFalse(UpiPaymentHelper.isValidUpiVpa("NOT_CONFIGURED"))
        assertFalse(UpiPaymentHelper.isValidUpiVpa("invalid-vpa"))
        assertFalse(UpiPaymentHelper.isValidUpiVpa("a@b"))
    }

    @Test
    fun formatAmountForUpi_formatsPaiseAsTwoDecimalInr() {
        assertEquals("10.00", UpiPaymentHelper.formatAmountForUpi(1000L))
        assertEquals("300.50", UpiPaymentHelper.formatAmountForUpi(30050L))
    }

    @Test
    fun parseUpiResponseString_handlesAllStatusesSafely() {
        val success = UpiPaymentHelper.parseUpiResponseString(
            Activity.RESULT_OK,
            "txnId=UPI123&responseCode=00&Status=SUCCESS&txnRef=RF001&ApprovalRefNo=998877"
        )
        assertTrue(success is UpiPaymentOutcome.Success)
        success as UpiPaymentOutcome.Success
        assertEquals("UPI123", success.txnId)
        assertEquals("998877", success.approvalRef)

        val submitted = UpiPaymentHelper.parseUpiResponseString(
            Activity.RESULT_OK,
            "txnId=UPI456&Status=SUBMITTED"
        )
        assertTrue(submitted is UpiPaymentOutcome.Submitted)

        val failed = UpiPaymentHelper.parseUpiResponseString(
            Activity.RESULT_OK,
            "txnId=UPI789&Status=FAILURE"
        )
        assertTrue(failed is UpiPaymentOutcome.Failed)

        val cancelled = UpiPaymentHelper.parseUpiResponseString(Activity.RESULT_CANCELED, "")
        assertTrue(cancelled is UpiPaymentOutcome.Cancelled)

        val emptyOk = UpiPaymentHelper.parseUpiResponseString(Activity.RESULT_OK, "")
        assertTrue(emptyOk is UpiPaymentOutcome.Cancelled)
    }

    @Test
    fun upiApp_fromLabel_resolvesKnownPackages() {
        assertEquals("com.google.android.apps.nbu.paisa.user", UpiApp.fromLabel("GPay UPI").packageName)
        assertEquals("com.phonepe.app", UpiApp.fromLabel("PhonePe").packageName)
        assertEquals("net.one97.paytm", UpiApp.fromLabel("Paytm UPI").packageName)
        assertEquals("in.org.npci.upiapp", UpiApp.fromLabel("BHIM UPI").packageName)
        assertEquals(null, UpiApp.fromLabel("Other UPI").packageName)
    }
}
