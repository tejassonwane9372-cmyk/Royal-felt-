package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object RoyalFeltPrefs {
    private const val PREFS_NAME = "royal_felt_prefs"
    private const val KEY_COUNTRY_CODE = "last_country_code"
    private const val KEY_PHONE_DIGITS = "last_phone_digits"
    private const val KEY_AUTO_LOGIN = "auto_login_enabled"
    private const val KEY_NOTIFICATIONS = "notifications_enabled"
    private const val KEY_DARK_THEME = "dark_theme_enabled"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePhone(context: Context, countryCode: String, digits: String) {
        prefs(context).edit()
            .putString(KEY_COUNTRY_CODE, countryCode)
            .putString(KEY_PHONE_DIGITS, digits.filter(Char::isDigit).take(12))
            .apply()
    }

    fun getCountryCode(context: Context): String =
        prefs(context).getString(KEY_COUNTRY_CODE, "+91") ?: "+91"

    fun getPhoneDigits(context: Context): String =
        prefs(context).getString(KEY_PHONE_DIGITS, "").orEmpty()

    fun isAutoLoginEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_LOGIN, true)

    fun setAutoLoginEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_LOGIN, enabled).apply()
    }

    fun isNotificationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFICATIONS, true)

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
    }

    fun isDarkTheme(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DARK_THEME, true)

    fun setDarkTheme(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}

object RoyalFeltNotifications {
    private const val CHANNEL_ID = "royal_felt_alerts"
    private const val CHANNEL_NAME = "Royal Felt Game & Security Alerts"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Login confirmations, daily bonuses, and match alerts from Royal Felt."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun post(context: Context, notificationId: Int, title: String, body: String) {
        if (!RoyalFeltPrefs.isNotificationsEnabled(context)) return
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_spade)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    fun notifyLoginSuccess(context: Context, displayName: String) {
        post(
            context = context,
            notificationId = 1001,
            title = "Royal Felt • Login Verified",
            body = "Welcome back, $displayName! Auto-login is active for quick entry."
        )
    }

    fun notifyDailyBonus(context: Context) {
        post(
            context = context,
            notificationId = 1002,
            title = "Royal Felt • Daily Bonus Credited",
            body = "+₹10.00 sandbox loyalty chips added to your wallet."
        )
    }

    fun notifyMatchWin(context: Context, gameName: String, payoutText: String) {
        post(
            context = context,
            notificationId = 1003,
            title = "Royal Felt • $gameName Win!",
            body = "You won $payoutText at the table. Tap to jump into the next hand."
        )
    }

    fun notifyTestAlert(context: Context) {
        post(
            context = context,
            notificationId = 1099,
            title = "Royal Felt • Alerts Active",
            body = "Notifications and login security alerts are working on this device."
        )
    }
}
