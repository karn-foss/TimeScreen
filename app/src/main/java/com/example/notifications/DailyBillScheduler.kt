package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import java.util.Calendar

object DailyBillScheduler {

    const val CHANNEL_ID = "daily_bill_2200"
    const val NOTIFICATION_ID = 2200
    private const val REQUEST_CODE = 2200
    const val ALARM_HOUR = 22
    const val ALARM_MINUTE = 0

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notif_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Schedules a daily 22:00 (10:00 PM) bill notification using AlarmManager.setWindow
     * (no restricted exact-alarm permission required). The receiver reschedules the next day.
     */
    fun scheduleDaily22(context: Context): Long {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return 0L
        val pendingIntent = buildPendingIntent(context)
        val nextTrigger = computeNext22Millis()
        // 5-minute delivery window keeps notifications punctual at ~22:00 without restricted permissions
        alarmManager.setWindow(
            AlarmManager.RTC_WAKEUP,
            nextTrigger,
            5 * 60 * 1000L,
            pendingIntent,
        )
        return nextTrigger
    }

    fun cancelDaily(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        alarmManager.cancel(buildPendingIntent(context))
    }

    fun computeNext22Millis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, ALARM_HOUR)
            set(Calendar.MINUTE, ALARM_MINUTE)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis + 1_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailyReceiptReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
