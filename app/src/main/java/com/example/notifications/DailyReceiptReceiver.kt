package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LedgerDaySummary
import com.example.data.PreferencesRepository
import com.example.data.ReceiptFormatters
import com.example.data.UsageHistoryRepository
import com.example.data.UsageStatsRepository
import com.example.data.WeekOverWeekComparison
import com.example.data.db.TimeCheckDatabase
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailyReceiptReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefsRepo = PreferencesRepository(context)
                val prefs = prefsRepo.getCurrentPreferences()
                if (prefs.dailyNotificationEnabled) {
                    postTodayBillNotification(context)
                    com.example.widgets.ReceiptWidgetUpdater.updateAllWidgets(context)
                    // Reschedule tomorrow's 22:00 check
                    DailyBillScheduler.scheduleDaily22(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        suspend fun postTodayBillNotification(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }

            DailyBillScheduler.ensureChannel(context)
            val prefs = PreferencesRepository(context).getCurrentPreferences()
            val usageRepo = UsageStatsRepository(context)
            val historyRepo = UsageHistoryRepository(
                TimeCheckDatabase.getInstance(context).dailyUsageDao()
            )

            val receipt = usageRepo.loadDailyReceipt(dayOffsetFromToday = 0, preferences = prefs)
            if (receipt.totalTimeMs > 0L) {
                historyRepo.saveIfBetter(
                    LedgerDaySummary(
                        dateKey = receipt.dateKey,
                        dateMillis = receipt.dateMillis,
                        checkNumber = receipt.checkNumber,
                        totalTimeMs = receipt.totalTimeMs,
                        itemCount = receipt.items.size,
                        pickupCount = receipt.pickupCount,
                        topAppName = receipt.items.maxByOrNull { it.totalTimeMs }?.appName,
                    )
                )
            }

            val totalFormatted = ReceiptFormatters.formatDuration(
                receipt.totalTimeMs,
                prefs.durationFormat,
                showSecondsWhenTiny = false,
            )
            val budgetMs = prefs.dailyBudgetMinutes * 60_000L
            val statusLabel = when {
                !usageRepo.hasUsageAccess() -> context.getString(R.string.notif_access_needed)
                receipt.items.isEmpty() -> context.getString(R.string.receipt_stamp_empty)
                receipt.totalTimeMs > budgetMs -> context.getString(R.string.receipt_stamp_over)
                else -> context.getString(R.string.receipt_stamp_under)
            }

            val lastWeekCal = ReceiptFormatters.startOfDay(-7)
            val lastWeekArchived = historyRepo.getByDateKey(ReceiptFormatters.dateKey(lastWeekCal))
            val lastWeekMs = lastWeekArchived?.totalTimeMs
                ?: usageRepo.loadDaySummary(-7, prefs)?.totalTimeMs
                ?: 0L
            val cmp = WeekOverWeekComparison.compute(receipt.totalTimeMs, lastWeekMs, lastWeekCal.timeInMillis)

            val summaryLine = if (usageRepo.hasUsageAccess()) {
                "CHK ${receipt.checkNumber} · ${receipt.items.size} apps · ${receipt.pickupCount} pickups · $statusLabel"
            } else {
                statusLabel
            }

            val bodyBuilder = StringBuilder().apply {
                append(summaryLine)
                val top3 = receipt.items.take(3)
                if (top3.isNotEmpty()) {
                    append("\n")
                    top3.forEach { item ->
                        val amt = ReceiptFormatters.formatDuration(item.totalTimeMs, prefs.durationFormat)
                        append("\n${item.openCount}× ${item.appName.uppercase(Locale.getDefault())} — $amt")
                    }
                }
                if (cmp.hasBaseline) {
                    val pct = cmp.percentDiff ?: 0
                    val cmpLine = when {
                        pct > 0 -> context.getString(R.string.comparison_more, pct)
                        pct < 0 -> context.getString(R.string.comparison_less, abs(pct))
                        else -> context.getString(R.string.comparison_same)
                    }
                    append("\n\n$cmpLine")
                }
            }

            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                DailyBillScheduler.NOTIFICATION_ID,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val title = if (usageRepo.hasUsageAccess()) {
                context.getString(R.string.notif_bill_title, totalFormatted)
            } else {
                context.getString(R.string.notif_bill_title_empty)
            }

            val notification = NotificationCompat.Builder(context, DailyBillScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_receipt)
                .setContentTitle(title)
                .setContentText(summaryLine)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bodyBuilder.toString()))
                .setContentIntent(contentPendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            return try {
                NotificationManagerCompat.from(context).notify(
                    DailyBillScheduler.NOTIFICATION_ID,
                    notification,
                )
                true
            } catch (_: SecurityException) {
                false
            }
        }
    }
}
