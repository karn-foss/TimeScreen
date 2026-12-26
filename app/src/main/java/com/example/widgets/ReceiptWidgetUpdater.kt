package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.example.MainActivity
import com.example.R
import com.example.data.AppUsageLineItem
import com.example.data.DailyReceipt
import com.example.data.DurationFormat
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun BroadcastReceiver.runWidgetAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

object ReceiptWidgetUpdater {

    const val ACTION_REFRESH_WIDGETS = "com.example.action.REFRESH_RECEIPT_WIDGETS"

    private val BILL_ROW_IDS = arrayOf(
        intArrayOf(R.id.widget_row_1, R.id.widget_row_1_name, R.id.widget_row_1_time),
        intArrayOf(R.id.widget_row_2, R.id.widget_row_2_name, R.id.widget_row_2_time),
        intArrayOf(R.id.widget_row_3, R.id.widget_row_3_name, R.id.widget_row_3_time),
        intArrayOf(R.id.widget_row_4, R.id.widget_row_4_name, R.id.widget_row_4_time),
        intArrayOf(R.id.widget_row_5, R.id.widget_row_5_name, R.id.widget_row_5_time),
        intArrayOf(R.id.widget_row_6, R.id.widget_row_6_name, R.id.widget_row_6_time),
    )

    private val RETRO_ROW_IDS = arrayOf(
        intArrayOf(R.id.widget_retro_row_1, R.id.widget_retro_row_1_name, R.id.widget_retro_row_1_time),
        intArrayOf(R.id.widget_retro_row_2, R.id.widget_retro_row_2_name, R.id.widget_retro_row_2_time),
        intArrayOf(R.id.widget_retro_row_3, R.id.widget_retro_row_3_name, R.id.widget_retro_row_3_time),
        intArrayOf(R.id.widget_retro_row_4, R.id.widget_retro_row_4_name, R.id.widget_retro_row_4_time),
        intArrayOf(R.id.widget_retro_row_5, R.id.widget_retro_row_5_name, R.id.widget_retro_row_5_time),
        intArrayOf(R.id.widget_retro_row_6, R.id.widget_retro_row_6_name, R.id.widget_retro_row_6_time),
    )

    private val STYLED_ROW_IDS = arrayOf(
        intArrayOf(R.id.ws_row_1, R.id.ws_row_1_name, R.id.ws_row_1_time),
        intArrayOf(R.id.ws_row_2, R.id.ws_row_2_name, R.id.ws_row_2_time),
        intArrayOf(R.id.ws_row_3, R.id.ws_row_3_name, R.id.ws_row_3_time),
        intArrayOf(R.id.ws_row_4, R.id.ws_row_4_name, R.id.ws_row_4_time),
        intArrayOf(R.id.ws_row_5, R.id.ws_row_5_name, R.id.ws_row_5_time),
        intArrayOf(R.id.ws_row_6, R.id.ws_row_6_name, R.id.ws_row_6_time),
    )

    private const val RETRO_CREAM = 0xFFFFF6DF.toInt()
    private const val RETRO_INK = 0xFF362214.toInt()
    private const val RETRO_CRIMSON = 0xFFB92E24.toInt()
    private const val RETRO_SAGE = 0xFF256347.toInt()

    private data class WidgetSnapshot(
        val prefs: ReceiptPreferences,
        val hasAccess: Boolean,
        val receipt: DailyReceipt?,
        val comparison: WeekOverWeekComparison?,
    )

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val prefs = PreferencesRepository(context).getCurrentPreferences()
        val usageRepo = UsageStatsRepository(context)
        val hasAccess = usageRepo.hasUsageAccess()
        val receipt = if (hasAccess) usageRepo.loadDailyReceipt(0, prefs) else null
        val comparison = receipt?.let {
            val historyRepo = UsageHistoryRepository(TimeCheckDatabase.getInstance(context).dailyUsageDao())
            val lastWeekCal = ReceiptFormatters.startOfDay(-7)
            val lastWeekMs = historyRepo.getByDateKey(ReceiptFormatters.dateKey(lastWeekCal))?.totalTimeMs
                ?: usageRepo.loadDaySummary(-7, prefs)?.totalTimeMs
                ?: 0L
            WeekOverWeekComparison.compute(it.totalTimeMs, lastWeekMs, lastWeekCal.timeInMillis)
        }
        return WidgetSnapshot(prefs, hasAccess, receipt, comparison)
    }

    suspend fun updateAllWidgets(context: Context) = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        val compactIds = manager.getAppWidgetIds(ComponentName(context, TimeCheckCompactWidgetProvider::class.java))
        val billIds = manager.getAppWidgetIds(ComponentName(context, TimeCheckReceiptWidgetProvider::class.java))
        val retroIds = manager.getAppWidgetIds(ComponentName(context, TimeCheckRetroWidgetProvider::class.java))
        val styledTargets = StyledWidgetLook.entries.mapNotNull { look ->
            manager.getAppWidgetIds(ComponentName(context, look.providerClassName))
                .takeIf { it.isNotEmpty() }
                ?.let { look to it }
        }
        if (compactIds.isEmpty() && billIds.isEmpty() && retroIds.isEmpty() && styledTargets.isEmpty()) {
            return@withContext
        }

        val snapshot = loadSnapshot(context)
        for (id in compactIds) {
            manager.updateAppWidget(id, buildCompactViews(context, snapshot, manager.getAppWidgetOptions(id)))
        }
        for (id in billIds) {
            manager.updateAppWidget(id, buildBillViews(context, snapshot, manager.getAppWidgetOptions(id)))
        }
        for (id in retroIds) {
            manager.updateAppWidget(id, buildRetroViews(context, snapshot, manager.getAppWidgetOptions(id)))
        }
        for ((look, ids) in styledTargets) {
            for (id in ids) {
                manager.updateAppWidget(id, buildStyledViews(context, look, snapshot, manager.getAppWidgetOptions(id)))
            }
        }
    }

    suspend fun updateSingleWidget(
        context: Context,
        appWidgetId: Int,
        newOptions: Bundle? = null,
    ) = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        val info = manager.getAppWidgetInfo(appWidgetId) ?: return@withContext
        val options = newOptions ?: manager.getAppWidgetOptions(appWidgetId)
        val snapshot = loadSnapshot(context)

        val views = when (info.provider.className) {
            TimeCheckCompactWidgetProvider::class.java.name -> buildCompactViews(context, snapshot, options)
            TimeCheckReceiptWidgetProvider::class.java.name -> buildBillViews(context, snapshot, options)
            TimeCheckRetroWidgetProvider::class.java.name -> buildRetroViews(context, snapshot, options)
            else -> StyledWidgetLook.byProviderClass(info.provider.className)
                ?.let { buildStyledViews(context, it, snapshot, options) }
                ?: return@withContext
        }
        manager.updateAppWidget(appWidgetId, views)
    }

    suspend fun updateSingleStyledWidget(
        context: Context,
        look: StyledWidgetLook,
        appWidgetId: Int,
        newOptions: Bundle? = null,
    ) = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        val options = newOptions ?: manager.getAppWidgetOptions(appWidgetId)
        val snapshot = loadSnapshot(context)
        manager.updateAppWidget(appWidgetId, buildStyledViews(context, look, snapshot, options))
    }

    private fun Bundle?.dp(key: String, fallback: Int): Int =
        this?.getInt(key, 0)?.takeIf { it > 0 } ?: fallback

    private fun bindItemRows(
        views: RemoteViews,
        rowIds: Array<IntArray>,
        emptyViewId: Int,
        items: List<AppUsageLineItem>?,
        maxRows: Int,
        durationFormat: DurationFormat,
        rowTextSizeSp: Float,
        emptyText: String,
        textColor: Int? = null,
        timeTextColor: Int? = textColor,
    ) {
        if (maxRows == 0) {
            rowIds.forEach { views.setViewVisibility(it[0], View.GONE) }
            views.setViewVisibility(emptyViewId, View.GONE)
            return
        }
        if (items.isNullOrEmpty()) {
            rowIds.forEach { views.setViewVisibility(it[0], View.GONE) }
            views.setViewVisibility(emptyViewId, View.VISIBLE)
            views.setTextViewText(emptyViewId, emptyText)
            return
        }
        views.setViewVisibility(emptyViewId, View.GONE)
        val locale = Locale.getDefault()
        for (idx in rowIds.indices) {
            val ids = rowIds[idx]
            val item = if (idx < maxRows) items.getOrNull(idx) else null
            if (item == null) {
                views.setViewVisibility(ids[0], View.GONE)
            } else {
                views.setViewVisibility(ids[0], View.VISIBLE)
                views.setTextViewText(ids[1], "${item.openCount}x ${item.appName.uppercase(locale)}")
                views.setTextViewText(ids[2], ReceiptFormatters.formatDuration(item.totalTimeMs, durationFormat))
                views.setTextViewTextSize(ids[1], TypedValue.COMPLEX_UNIT_SP, rowTextSizeSp)
                views.setTextViewTextSize(ids[2], TypedValue.COMPLEX_UNIT_SP, rowTextSizeSp)
                if (textColor != null) {
                    views.setTextColor(ids[1], textColor)
                }
                if (timeTextColor != null) {
                    views.setTextColor(ids[2], timeTextColor)
                }
            }
        }
    }

    private fun buildCompactViews(
        context: Context,
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val comparison = snapshot.comparison
        val views = RemoteViews(context.packageName, R.layout.widget_compact_receipt)
        val palette = paletteForStyle(prefs.receiptThemeStyle)

        val minW = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 200)
        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 72)
        val isNarrow = minW < 160
        val isSpacious = minW >= 250 || minH >= 120

        views.setViewVisibility(R.id.widget_compact_delta, if (isNarrow) View.GONE else View.VISIBLE)
        views.setTextViewTextSize(
            R.id.widget_compact_total,
            TypedValue.COMPLEX_UNIT_SP,
            when {
                isNarrow -> 20f
                isSpacious -> 30f
                else -> 26f
            },
        )

        val ink = palette.ink.toArgb()
        val muted = palette.inkMuted.toArgb()
        val sage = palette.sage.toArgb()
        val crimson = palette.crimson.toArgb()
        val amber = palette.amber.toArgb()

        views.setInt(R.id.widget_compact_root, "setBackgroundColor", palette.paper.toArgb())
        views.setInt(R.id.widget_compact_delta, "setBackgroundColor", palette.paperSubtle.toArgb())
        views.setInt(R.id.widget_compact_refresh, "setColorFilter", ink)
        views.setTextColor(R.id.widget_compact_header, muted)

        if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.widget_compact_header, "TIMECHECK · CHECK CLOSED")
            views.setTextViewText(R.id.widget_compact_total, "—")
            views.setTextColor(R.id.widget_compact_total, ink)
            views.setTextViewText(R.id.widget_compact_meta, "TAP TO GRANT ACCESS")
            views.setTextColor(R.id.widget_compact_meta, crimson)
            views.setTextViewText(R.id.widget_compact_delta, "—")
            views.setTextColor(R.id.widget_compact_delta, muted)
        } else {
            val isOver = receipt.totalTimeMs > prefs.dailyBudgetMinutes * 60_000L
            val statusColor = when {
                receipt.items.isEmpty() -> amber
                isOver -> crimson
                else -> sage
            }
            val statusText = context.getString(
                when {
                    receipt.items.isEmpty() -> R.string.receipt_stamp_empty
                    isOver -> R.string.receipt_stamp_over
                    else -> R.string.receipt_stamp_under
                }
            )
            views.setTextViewText(R.id.widget_compact_header, "TIMECHECK · CHK ${receipt.checkNumber}")
            views.setTextViewText(
                R.id.widget_compact_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.widget_compact_total, if (isOver) crimson else ink)
            views.setTextViewText(R.id.widget_compact_meta, statusText)
            views.setTextColor(R.id.widget_compact_meta, statusColor)

            val pct = comparison?.percentDiff
            if (comparison?.hasBaseline == true && pct != null) {
                views.setTextViewText(
                    R.id.widget_compact_delta,
                    when {
                        pct > 0 -> "▲ +$pct%"
                        pct < 0 -> "▼ $pct%"
                        else -> "= 0%"
                    },
                )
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
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val comparison = snapshot.comparison
        val views = RemoteViews(context.packageName, R.layout.widget_receipt_bill)
        val palette = paletteForStyle(prefs.receiptThemeStyle)

        val minW = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        val maxRows = when {
            minH < 105 -> 0
            minH < 135 -> 2
            minH < 175 -> 3
            minH < 220 -> 4
            minH < 265 -> 5
            else -> 6
        }
        val rowTextSize = if (minW >= 280 && minH >= 260) 12f else 11f
        val totalTextSize = when {
            minW < 200 -> 16f
            minH >= 240 && minW >= 260 -> 24f
            else -> 20f
        }
        views.setTextViewTextSize(R.id.widget_bill_total, TypedValue.COMPLEX_UNIT_SP, totalTextSize)
        views.setViewVisibility(R.id.widget_bill_comparison, if (minH < 95) View.GONE else View.VISIBLE)

        val ink = palette.ink.toArgb()
        val muted = palette.inkMuted.toArgb()
        val rule = palette.rule.toArgb()
        val sage = palette.sage.toArgb()
        val crimson = palette.crimson.toArgb()
        val amber = palette.amber.toArgb()

        views.setInt(R.id.widget_bill_root, "setBackgroundColor", palette.paper.toArgb())
        views.setInt(R.id.widget_bill_rule_top, "setBackgroundColor", rule)
        views.setInt(R.id.widget_bill_rule_bottom, "setBackgroundColor", rule)
        views.setInt(R.id.widget_bill_refresh, "setColorFilter", ink)

        views.setTextViewText(R.id.widget_bill_title, prefs.headerTitle.uppercase(Locale.US))
        views.setTextColor(R.id.widget_bill_title, ink)
        views.setTextColor(R.id.widget_bill_subtitle, muted)
        views.setTextColor(R.id.widget_bill_total_label, muted)
        views.setTextColor(R.id.widget_bill_empty, palette.inkFaint.toArgb())

        if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.widget_bill_subtitle, "ACCESS REQUIRED")
            bindItemRows(
                views, BILL_ROW_IDS, R.id.widget_bill_empty, null, maxRows,
                prefs.durationFormat, rowTextSize, "TAP TO GRANT USAGE ACCESS", ink,
            )
            views.setTextViewText(R.id.widget_bill_total, "—")
            views.setTextColor(R.id.widget_bill_total, ink)
            views.setTextViewText(R.id.widget_bill_comparison, "")
        } else {
            views.setTextViewText(
                R.id.widget_bill_subtitle,
                "CHK ${receipt.checkNumber} · ${ReceiptFormatters.displayDate(receipt.dateMillis).uppercase(Locale.getDefault())}",
            )
            bindItemRows(
                views, BILL_ROW_IDS, R.id.widget_bill_empty, receipt.items, maxRows,
                prefs.durationFormat, rowTextSize, "NO ORDERS YET TODAY", ink,
            )

            val isOver = receipt.totalTimeMs > prefs.dailyBudgetMinutes * 60_000L
            views.setTextViewText(
                R.id.widget_bill_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.widget_bill_total, if (isOver) crimson else ink)

            val pct = comparison?.percentDiff
            if (comparison?.hasBaseline == true && pct != null) {
                views.setTextViewText(
                    R.id.widget_bill_comparison,
                    when {
                        pct > 0 -> "▲ +$pct% vs last ${comparison.lastWeekDayName}"
                        pct < 0 -> "▼ ${abs(pct)}% less vs last ${comparison.lastWeekDayName}"
                        else -> "= Same as last ${comparison.lastWeekDayName}"
                    },
                )
                views.setTextColor(
                    R.id.widget_bill_comparison,
                    when {
                        pct > 0 -> crimson
                        pct < 0 -> sage
                        else -> amber
                    },
                )
            } else {
                views.setTextViewText(R.id.widget_bill_comparison, if (isOver) "OVER BUDGET" else "ON BUDGET")
                views.setTextColor(R.id.widget_bill_comparison, if (isOver) crimson else sage)
            }
        }

        views.setOnClickPendingIntent(R.id.widget_bill_root, openAppPendingIntent(context, 403))
        views.setOnClickPendingIntent(R.id.widget_bill_refresh, refreshPendingIntent(context, 404))
        return views
    }

    private fun buildRetroViews(
        context: Context,
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val comparison = snapshot.comparison
        val views = RemoteViews(context.packageName, R.layout.widget_retro_receipt)

        val minW = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        val maxRows = when {
            minH < 110 -> 1
            minH < 145 -> 2
            minH < 180 -> 3
            minH < 225 -> 4
            minH < 270 -> 5
            else -> 6
        }
        val rowTextSize = if (minW >= 280 && minH >= 260) 12f else 11f
        val totalTextSize = when {
            minW < 200 || minH < 120 -> 16f
            minH >= 250 && minW >= 260 -> 24f
            else -> 20f
        }
        views.setTextViewTextSize(R.id.widget_retro_total, TypedValue.COMPLEX_UNIT_SP, totalTextSize)
        views.setViewVisibility(R.id.widget_retro_footer, if (minH < 130) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_retro_stamp, if (minW < 180) View.GONE else View.VISIBLE)

        views.setInt(R.id.widget_retro_refresh, "setColorFilter", RETRO_CREAM)
        views.setTextViewText(R.id.widget_retro_title, "★ ${prefs.headerTitle.take(18).uppercase(Locale.US)} ★")

        if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.widget_retro_date, "CHECK CLOSED")
            views.setTextViewText(R.id.widget_retro_check, "NO ACCESS")
            bindItemRows(
                views, RETRO_ROW_IDS, R.id.widget_retro_empty, null, maxRows,
                prefs.durationFormat, rowTextSize, "TAP TO GRANT USAGE ACCESS",
            )
            views.setTextViewText(R.id.widget_retro_total, "—")
            views.setTextViewText(R.id.widget_retro_stamp, "CLOSED")
            views.setTextColor(R.id.widget_retro_stamp, RETRO_CRIMSON)
            views.setTextViewText(R.id.widget_retro_footer, "TIMECHECK DINER · EST. 2026")
        } else {
            views.setTextViewText(
                R.id.widget_retro_date,
                "DATE: ${ReceiptFormatters.displayDate(receipt.dateMillis).uppercase(Locale.getDefault())}",
            )
            views.setTextViewText(R.id.widget_retro_check, "CHK ${receipt.checkNumber}")
            bindItemRows(
                views, RETRO_ROW_IDS, R.id.widget_retro_empty, receipt.items, maxRows,
                prefs.durationFormat, rowTextSize, "NO ORDERS LOGGED YET",
            )

            val isOver = receipt.totalTimeMs > prefs.dailyBudgetMinutes * 60_000L
            views.setTextViewText(
                R.id.widget_retro_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.widget_retro_total, if (isOver) RETRO_CRIMSON else RETRO_INK)

            views.setTextViewText(
                R.id.widget_retro_stamp,
                when {
                    receipt.items.isEmpty() -> "NO ORDERS"
                    isOver -> "OVER TAB"
                    else -> "PAID IN FULL"
                },
            )
            views.setTextColor(R.id.widget_retro_stamp, if (isOver) RETRO_CRIMSON else RETRO_SAGE)

            val pct = comparison?.percentDiff
            views.setTextViewText(
                R.id.widget_retro_footer,
                if (comparison?.hasBaseline == true && pct != null) {
                    when {
                        pct > 0 -> "▲ +$pct% VS LAST ${comparison.lastWeekDayName} · CALL AGAIN"
                        pct < 0 -> "▼ ${abs(pct)}% LESS VS LAST ${comparison.lastWeekDayName}"
                        else -> "SAME AS LAST ${comparison.lastWeekDayName} · CALL AGAIN"
                    }
                } else {
                    "PKP: ${receipt.pickupCount} · THANK YOU · CALL AGAIN"
                },
            )
        }

        views.setOnClickPendingIntent(R.id.widget_retro_root, openAppPendingIntent(context, 405))
        views.setOnClickPendingIntent(R.id.widget_retro_refresh, refreshPendingIntent(context, 406))
        return views
    }

    private fun buildStyledViews(
        context: Context,
        look: StyledWidgetLook,
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val spec = look.spec
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val comparison = snapshot.comparison
        val views = RemoteViews(context.packageName, spec.variant.layoutRes)

        val minW = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160)
        val maxRows = when {
            minH < 105 -> 0
            minH < 135 -> 2
            minH < 175 -> 3
            minH < 220 -> 4
            minH < 265 -> 5
            else -> 6
        }
        val rowTextSize = when {
            spec.variant == StyledLayoutVariant.GLASS && minW >= 280 && minH >= 240 -> 13f
            spec.variant == StyledLayoutVariant.GLASS -> 12f
            minW >= 280 && minH >= 260 -> 12f
            else -> 11f
        }
        val totalTextSize = when {
            minW < 190 || minH < 115 -> 20f
            minW >= 260 && minH >= 220 -> if (spec.variant == StyledLayoutVariant.GLASS) 34f else 30f
            spec.variant == StyledLayoutVariant.GLASS -> 30f
            spec.variant == StyledLayoutVariant.HUD -> 28f
            else -> 22f
        }

        views.setInt(R.id.ws_root, "setBackgroundResource", spec.bgRes)
        views.setInt(R.id.ws_badge, "setBackgroundResource", spec.badgeBgRes)
        views.setInt(R.id.ws_divider, "setBackgroundColor", spec.divider)
        if (spec.variant == StyledLayoutVariant.EDITORIAL) {
            views.setInt(R.id.ws_divider_2, "setBackgroundColor", spec.divider)
        }
        views.setInt(R.id.ws_refresh, "setColorFilter", spec.iconTint)

        views.setTextViewText(R.id.ws_header, spec.headerLabel)
        views.setTextColor(R.id.ws_header, spec.ink)
        views.setTextColor(R.id.ws_meta, spec.muted)
        views.setTextColor(R.id.ws_badge, spec.badgeText)
        views.setTextColor(R.id.ws_empty, spec.muted)
        views.setTextColor(R.id.ws_footer, spec.muted)
        views.setTextViewTextSize(R.id.ws_total, TypedValue.COMPLEX_UNIT_SP, totalTextSize)

        views.setViewVisibility(R.id.ws_badge, if (minW < 175) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.ws_delta, if (minW < 175 || minH < 100) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.ws_footer, if (minH < 130) View.GONE else View.VISIBLE)

        val timeColor = if (spec.variant == StyledLayoutVariant.HUD) spec.accent else spec.ink

        if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.ws_meta, "ACCESS REQUIRED")
            views.setTextViewText(R.id.ws_badge, "LOCKED")
            views.setTextViewText(R.id.ws_total, "—")
            views.setTextColor(R.id.ws_total, spec.ink)
            views.setTextViewText(R.id.ws_delta, "")
            views.setTextViewText(R.id.ws_footer, "TAP TO GRANT USAGE ACCESS")
            bindItemRows(
                views, STYLED_ROW_IDS, R.id.ws_empty, null, maxRows,
                prefs.durationFormat, rowTextSize, "TAP TO GRANT ACCESS", spec.ink, timeColor,
            )
        } else {
            val dateText = ReceiptFormatters.displayDate(receipt.dateMillis).uppercase(Locale.getDefault())
            val isOver = receipt.totalTimeMs > prefs.dailyBudgetMinutes * 60_000L

            views.setTextViewText(
                R.id.ws_meta,
                when (spec.variant) {
                    StyledLayoutVariant.HUD -> "CHK ${receipt.checkNumber}"
                    StyledLayoutVariant.EDITORIAL -> "$dateText · CHK ${receipt.checkNumber}"
                    StyledLayoutVariant.GLASS -> "$dateText · ${receipt.pickupCount} pickups"
                },
            )
            views.setTextViewText(
                R.id.ws_badge,
                when {
                    receipt.items.isEmpty() -> spec.badgeEmpty
                    isOver -> spec.badgeOver
                    else -> spec.badgeUnder
                },
            )
            views.setTextViewText(
                R.id.ws_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.ws_total, if (isOver) spec.alert else spec.ink)

            val pct = comparison?.percentDiff
            if (comparison?.hasBaseline == true && pct != null) {
                views.setTextViewText(
                    R.id.ws_delta,
                    when {
                        pct > 0 -> "▲ +$pct%"
                        pct < 0 -> "▼ ${abs(pct)}%"
                        else -> "= 0%"
                    },
                )
                views.setTextColor(
                    R.id.ws_delta,
                    when {
                        pct > 0 -> spec.alert
                        pct < 0 -> spec.accent
                        else -> spec.muted
                    },
                )
            } else {
                views.setTextViewText(R.id.ws_delta, "${receipt.items.size} apps")
                views.setTextColor(R.id.ws_delta, spec.muted)
            }

            val capLabel = ReceiptFormatters.formatDuration(prefs.dailyBudgetMinutes * 60_000L, prefs.durationFormat, false)
            views.setTextViewText(
                R.id.ws_footer,
                when (spec.variant) {
                    StyledLayoutVariant.HUD -> "PKP ${receipt.pickupCount} · CAP $capLabel · ${receipt.items.size} APPS"
                    StyledLayoutVariant.EDITORIAL -> "DAILY CAP $capLabel · ${receipt.pickupCount} PICKUPS"
                    StyledLayoutVariant.GLASS -> "Daily cap $capLabel · ${receipt.items.size} apps today"
                },
            )

            bindItemRows(
                views, STYLED_ROW_IDS, R.id.ws_empty, receipt.items, maxRows,
                prefs.durationFormat, rowTextSize, spec.emptyRowsText, spec.ink, timeColor,
            )
        }

        val reqBase = 500 + look.ordinal * 2
        views.setOnClickPendingIntent(R.id.ws_root, openAppPendingIntent(context, reqBase))
        views.setOnClickPendingIntent(R.id.ws_refresh, refreshPendingIntent(context, reqBase + 1))
        return views
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun refreshPendingIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, TimeCheckReceiptWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGETS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
