package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.AutoBackupSchedule
import java.util.Calendar

/**
 * Schedules periodic rolling history backups via AlarmManager.setWindow
 * (no restricted exact-alarm permission required). AutoBackupReceiver reschedules the next run.
 */
object AutoBackupScheduler {

    private const val REQUEST_CODE = 3200
    private const val BACKUP_HOUR = 2
    private const val BACKUP_MINUTE = 30
    private const val WINDOW_MS = 15 * 60 * 1000L

    fun schedule(context: Context, schedule: AutoBackupSchedule): Long {
        if (schedule == AutoBackupSchedule.OFF) {
            cancel(context)
            return 0L
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return 0L
        val nextTrigger = computeNextTriggerMillis(schedule)
        alarmManager.setWindow(
            AlarmManager.RTC_WAKEUP,
            nextTrigger,
            WINDOW_MS,
            buildPendingIntent(context),
        )
        return nextTrigger
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        alarmManager.cancel(buildPendingIntent(context))
    }

    fun computeNextTriggerMillis(
        schedule: AutoBackupSchedule,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        val intervalDays = schedule.intervalDays.coerceAtLeast(1)
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, BACKUP_HOUR)
            set(Calendar.MINUTE, BACKUP_MINUTE)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis + 60_000L) {
                add(Calendar.DAY_OF_YEAR, intervalDays)
            } else if (intervalDays > 1) {
                // For weekly/biweekly/monthly schedules, wait the scheduled interval from today
                add(Calendar.DAY_OF_YEAR, intervalDays - 1)
            }
        }.timeInMillis
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AutoBackupReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
