package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.DailyReceipt
import com.example.data.PreferencesRepository
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.UsageHistoryRepository
import com.example.data.UsageStatsRepository
import com.example.data.WeekOverWeekComparison
import com.example.data.db.TimeCheckDatabase
import com.example.ui.theme.paletteForStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ReceiptWidgetUpdater {

    const val ACTION_REFRESH_WIDGETS = "com.example.action.REFRESH_RECEIPT_WIDGETS"

    suspend fun updateAllWidgets(context: Context) = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        val compactIds = manager.getAppWidgetIds(
            ComponentName(context, TimeCheckCompactWidgetProvider::class.java)
        )
        val billIds = manager.getAppWidgetIds(
            ComponentName(context, TimeCheckReceiptWidgetProvider::class.java)
        )
        if (compactIds.isEmpty() && billIds.isEmpty()) return@withContext

        val prefs = PreferencesRepository(context).getCurrentPreferences()
        val usageRepo = UsageStatsRepository(context)
        val hasAccess = usageRepo.hasUsageAccess()
        val receipt = if (hasAccess) {
            usageRepo.loadDailyReceipt(dayOffsetFromToday = 0, preferences = prefs)
        } else null

        val comparison = if (receipt != null) {
            val historyRepo = UsageHistoryRepository(
                TimeCheckDatabase.getInstance(context).dailyUsageDao()
            )
            val lastWeekCal = ReceiptFormatters.startOfDay(-7)
            val lastWeekMs = historyRepo.getByDateKey(ReceiptFormatters.dateKey(lastWeekCal))?.totalTimeMs
                ?: usageRepo.loadDaySummary(-7, prefs)?.totalTimeMs
                ?: 0L
            WeekOverWeekComparison.compute(receipt.totalTimeMs, lastWeekMs, lastWeekCal.timeInMillis)
        } else null

        for (id in compactIds) {
            val views = buildCompactViews(context, hasAccess, receipt, comparison, prefs)
            manager.updateAppWidget(id, views)
        }
        for (id in billIds) {
            val views = buildBillViews(context, hasAccess, receipt, comparison, prefs)
            manager.updateAppWidget(id, views)
        }
    }

    private fun buildCompactViews(
        context: Context,
        hasAccess: Boolean,
        receipt: DailyReceipt?,
        comparison: WeekOverWeekComparison?,
        prefs: ReceiptPreferences,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact_receipt)
        val palette = paletteForStyle(prefs.receiptThemeStyle)

        val paper = palette.paper.toArgbInt()
        val paperSubtle = palette.paperSubtle.toArgbInt()
        val ink = palette.ink.toArgbInt()
        val muted = palette.inkMuted.toArgbInt()
        val sage = palette.sage.toArgbInt()
        val crimson = palette.crimson.toArgbInt()
        val amber = palette.amber.toArgbInt()

        views.setInt(R.id.widget_compact_root, "setBackgroundColor", paper)
        views.setInt(R.id.widget_compact_delta, "setBackgroundColor", paperSubtle)
        views.setInt(R.id.widget_compact_refresh, "setColorFilter", ink)

        views.setTextColor(R.id.widget_compact_header, muted)
        views.setTextColor(R.id.widget_compact_total, ink)

        if (!hasAccess || receipt == null) {
            views.setTextViewText(R.id.widget_compact_header, "TIMECHECK · CHECK CLOSED")
            views.setTextViewText(R.id.widget_compact_total, "—")
            views.setTextViewText(R.id.widget_compact_meta, "TAP TO GRANT ACCESS")
            views.setTextColor(R.id.widget_compact_meta, crimson)
            views.setTextViewText(R.id.widget_compact_delta, "—")
            views.setTextColor(R.id.widget_compact_delta, muted)
        } else {
            val budgetMs = prefs.dailyBudgetMinutes * 60_000L
            val isOver = receipt.totalTimeMs > budgetMs
            val statusColor = when {
                receipt.items.isEmpty() -> amber
                isOver -> crimson
                else -> sage
            }
            val statusText = when {
                receipt.items.isEmpty() -> context.getString(R.string.receipt_stamp_empty)
                isOver -> context.getString(R.string.receipt_stamp_over)
                else -> context.getString(R.string.receipt_stamp_under)
            }
            views.setTextViewText(
                R.id.widget_compact_header,
                "TIMECHECK · CHK ${receipt.checkNumber}",
            )
            views.setTextViewText(
                R.id.widget_compact_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.widget_compact_total, if (isOver) crimson else ink)
            views.setTextViewText(R.id.widget_compact_meta, statusText)
            views.setTextColor(R.id.widget_compact_meta, statusColor)

            val pct = comparison?.percentDiff
            if (comparison?.hasBaseline == true && pct != null) {
                val deltaText = when {
                    pct > 0 -> "▲ +$pct%"
                    pct < 0 -> "▼ $pct%"
                    else -> "= 0%"
                }
                views.setTextViewText(R.id.widget_compact_delta, deltaText)
                views.setTextColor(
                    R.id.widget_compact_delta,
                    when {
                        pct > 0 -> crimson
                        pct < 0 -> sage
                        else -> amber
                    },
                )
            } else {
                views.setTextViewText(R.id.widget_compact_delta, "${receipt.items.size} apps")
                views.setTextColor(R.id.widget_compact_delta, muted)
            }
        }

        views.setOnClickPendingIntent(R.id.widget_compact_root, openAppPendingIntent(context, 401))
        views.setOnClickPendingIntent(R.id.widget_compact_refresh, refreshPendingIntent(context, 402))
        return views
    }

    private fun buildBillViews(
        context: Context,
        hasAccess: Boolean,
        receipt: DailyReceipt?,
        comparison: WeekOverWeekComparison?,
        prefs: ReceiptPreferences,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_receipt_bill)
        val palette = paletteForStyle(prefs.receiptThemeStyle)

        val paper = palette.paper.toArgbInt()
        val ink = palette.ink.toArgbInt()
        val muted = palette.inkMuted.toArgbInt()
        val faint = palette.inkFaint.toArgbInt()
        val rule = palette.rule.toArgbInt()
        val sage = palette.sage.toArgbInt()
        val crimson = palette.crimson.toArgbInt()
        val amber = palette.amber.toArgbInt()

        views.setInt(R.id.widget_bill_root, "setBackgroundColor", paper)
        views.setInt(R.id.widget_bill_rule_top, "setBackgroundColor", rule)
        views.setInt(R.id.widget_bill_rule_bottom, "setBackgroundColor", rule)
        views.setInt(R.id.widget_bill_refresh, "setColorFilter", ink)

        views.setTextViewText(R.id.widget_bill_title, prefs.headerTitle.uppercase(Locale.US))
        views.setTextColor(R.id.widget_bill_title, ink)
        views.setTextColor(R.id.widget_bill_subtitle, muted)
        views.setTextColor(R.id.widget_bill_total_label, muted)
        views.setTextColor(R.id.widget_bill_empty, faint)

        val rowIds = listOf(
            Triple(R.id.widget_row_1, R.id.widget_row_1_name, R.id.widget_row_1_time),
            Triple(R.id.widget_row_2, R.id.widget_row_2_name, R.id.widget_row_2_time),
            Triple(R.id.widget_row_3, R.id.widget_row_3_name, R.id.widget_row_3_time),
            Triple(R.id.widget_row_4, R.id.widget_row_4_name, R.id.widget_row_4_time),
        )

        if (!hasAccess || receipt == null) {
            views.setTextViewText(R.id.widget_bill_subtitle, "ACCESS REQUIRED")
            rowIds.forEach { (container, _, _) -> views.setViewVisibility(container, View.GONE) }
            views.setViewVisibility(R.id.widget_bill_empty, View.VISIBLE)
            views.setTextViewText(R.id.widget_bill_empty, "TAP TO GRANT USAGE ACCESS")
            views.setTextViewText(R.id.widget_bill_total, "—")
            views.setTextColor(R.id.widget_bill_total, ink)
            views.setTextViewText(R.id.widget_bill_comparison, "")
        } else {
            views.setTextViewText(
                R.id.widget_bill_subtitle,
                "CHK ${receipt.checkNumber} · ${ReceiptFormatters.displayDate(receipt.dateMillis).uppercase(Locale.getDefault())}",
            )
            val topItems = receipt.items.take(4)
            if (topItems.isEmpty()) {
                rowIds.forEach { (container, _, _) -> views.setViewVisibility(container, View.GONE) }
                views.setViewVisibility(R.id.widget_bill_empty, View.VISIBLE)
                views.setTextViewText(R.id.widget_bill_empty, "NO ORDERS YET TODAY")
            } else {
                views.setViewVisibility(R.id.widget_bill_empty, View.GONE)
                rowIds.forEachIndexed { idx, (container, nameId, timeId) ->
                    val item = topItems.getOrNull(idx)
                    if (item == null) {
                        views.setViewVisibility(container, View.GONE)
                    } else {
                        views.setViewVisibility(container, View.VISIBLE)
                        views.setTextViewText(
                            nameId,
                            "${item.openCount}x ${item.appName.uppercase(Locale.getDefault())}",
                        )
                        views.setTextViewText(
                            timeId,
                            ReceiptFormatters.formatDuration(item.totalTimeMs, prefs.durationFormat),
                        )
                        views.setTextColor(nameId, ink)
                        views.setTextColor(timeId, ink)
                    }
                }
            }

            val budgetMs = prefs.dailyBudgetMinutes * 60_000L
            val isOver = receipt.totalTimeMs > budgetMs
            views.setTextViewText(
                R.id.widget_bill_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.widget_bill_total, if (isOver) crimson else ink)

            val pct = comparison?.percentDiff
            if (comparison?.hasBaseline == true && pct != null) {
                val cmpText = when {
                    pct > 0 -> "▲ +$pct% vs last ${comparison.lastWeekDayName}"
                    pct < 0 -> "▼ ${abs(pct)}% less vs last ${comparison.lastWeekDayName}"
                    else -> "= Same as last ${comparison.lastWeekDayName}"
                }
                views.setTextViewText(R.id.widget_bill_comparison, cmpText)
                views.setTextColor(
                    R.id.widget_bill_comparison,
                    when {
                        pct > 0 -> crimson
                        pct < 0 -> sage
                        else -> amber
                    },
                )
            } else {
                views.setTextViewText(
                    R.id.widget_bill_comparison,
                    if (isOver) "OVER BUDGET" else "ON BUDGET",
                )
                views.setTextColor(R.id.widget_bill_comparison, if (isOver) crimson else sage)
            }
        }

        views.setOnClickPendingIntent(R.id.widget_bill_root, openAppPendingIntent(context, 403))
        views.setOnClickPendingIntent(R.id.widget_bill_refresh, refreshPendingIntent(context, 404))
        return views
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun refreshPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, TimeCheckReceiptWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGETS
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int = Color.argb(
        (alpha * 255).toInt(),
        (red * 255).toInt(),
        (green * 255).toInt(),
        (blue * 255).toInt(),
    )
}
