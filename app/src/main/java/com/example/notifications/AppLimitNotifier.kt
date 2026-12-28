package com.example.notifications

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
import com.example.data.DailyReceipt
import com.example.data.PreferencesRepository
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences

object AppLimitNotifier {

    const val CHANNEL_ID = "per_app_limit_alerts"
    private const val NOTIFICATION_BASE_ID = 3400

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_limit_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notif_limit_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    suspend fun checkAndNotify(
        context: Context,
        receipt: DailyReceipt,
        prefs: ReceiptPreferences,
    ) {
        if (!prefs.perAppAlertsEnabled || prefs.perAppLimits.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val prefsRepo = PreferencesRepository(context)
        val alreadyNotified = prefsRepo.getNotifiedPackagesForDate(receipt.dateKey)
        val manager = NotificationManagerCompat.from(context)
        var channelEnsured = false

        for (item in receipt.items) {
            val limitMinutes = prefs.perAppLimits[item.packageName] ?: continue
            if (item.packageName in alreadyNotified) continue
            val limitMs = limitMinutes * 60_000L
            if (item.totalTimeMs < limitMs) continue

            if (!channelEnsured) {
                ensureChannel(context)
                channelEnsured = true
            }

            val usedLabel = ReceiptFormatters.formatDuration(item.totalTimeMs, prefs.durationFormat, false)
            val limitLabel = ReceiptFormatters.formatMinutesBudget(limitMinutes)
            val title = context.getString(R.string.notif_limit_title, item.appName)
            val body = context.getString(R.string.notif_limit_body, usedLabel, limitLabel)

            val notifId = NOTIFICATION_BASE_ID + (item.packageName.hashCode() and 0x0FFF)
            val openIntent = PendingIntent.getActivity(
                context,
                notifId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_receipt)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            try {
                manager.notify(notifId, notification)
                prefsRepo.markLimitNotified(receipt.dateKey, item.packageName)
            } catch (_: SecurityException) {
                return
            }
        }
    }
}
