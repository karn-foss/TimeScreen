package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.example.MainActivity
import com.example.R
import com.example.data.AppThemeMode
import com.example.data.DailyReceipt
import com.example.data.DurationFormat
import com.example.data.PreferencesRepository
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.UsageHistoryRepository
import com.example.data.UsageStatsRepository
import com.example.data.WeekOverWeekComparison
import com.example.data.db.TimeCheckDatabase
import com.example.notifications.AppLimitNotifier
import com.example.ui.theme.DynamicPaletteEngine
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

    private const val RETRO_CREAM = 0xFFFFF6DF.toInt()
    private const val RETRO_INK = 0xFF362214.toInt()
    private const val RETRO_MUTED = 0xFF6E4E34.toInt()
    private const val RETRO_FOOTER = 0xFF9A7B60.toInt()
    private const val RETRO_CRIMSON = 0xFFB92E24.toInt()
    private const val RETRO_SAGE = 0xFF256347.toInt()

    private const val RETRO_DARK_INK = 0xFFF5E8CE.toInt()
    private const val RETRO_DARK_MUTED = 0xFFCDB492.toInt()
    private const val RETRO_DARK_RULE = 0xFFB38B63.toInt()
    private const val RETRO_DARK_CRIMSON = 0xFFFF867A.toInt()
    private const val RETRO_DARK_SAGE = 0xFF7AD3A4.toInt()

    private val SQUARE_PROGRESS_IDS = intArrayOf(
        R.id.ws2_prog_glass,
        R.id.ws2_prog_m3,
        R.id.ws2_prog_neon,
        R.id.ws2_prog_retro,
    )

    private data class WidgetSnapshot(
        val prefs: ReceiptPreferences,
        val isDark: Boolean,
        val hasAccess: Boolean,
        val receipt: DailyReceipt?,
        val comparison: WeekOverWeekComparison?,
    )

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val prefs = PreferencesRepository(context).getCurrentPreferences()
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = AppThemeMode.resolveIsDark(prefs.appThemeMode, systemDark)
        val usageRepo = UsageStatsRepository(context)
        val hasAccess = usageRepo.hasUsageAccess()
        val receipt = if (hasAccess) usageRepo.loadDailyReceipt(0, prefs) else null
        if (receipt != null) {
            AppLimitNotifier.checkAndNotify(context, receipt, prefs)
        }
        val comparison = receipt?.let {
            val historyRepo = UsageHistoryRepository(TimeCheckDatabase.getInstance(context).dailyUsageDao())
            val lastWeekCal = ReceiptFormatters.startOfDay(-7)
            val lastWeekMs = historyRepo.getByDateKey(ReceiptFormatters.dateKey(lastWeekCal))?.totalTimeMs
                ?: usageRepo.loadDaySummary(-7, prefs)?.totalTimeMs
                ?: 0L
            WeekOverWeekComparison.compute(it.totalTimeMs, lastWeekMs, lastWeekCal.timeInMillis)
        }
        return WidgetSnapshot(prefs, isDark, hasAccess, receipt, comparison)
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
        val squareTargets = SquareWidgetLook.entries.mapNotNull { look ->
            manager.getAppWidgetIds(ComponentName(context, look.providerClassName))
                .takeIf { it.isNotEmpty() }
                ?.let { look to it }
        }
        if (compactIds.isEmpty() && billIds.isEmpty() && retroIds.isEmpty() &&
            styledTargets.isEmpty() && squareTargets.isEmpty()
        ) {
            return@withContext
        }

        val snapshot = loadSnapshot(context)
        for (id in compactIds) {
            manager.updateAppWidget(id, buildCompactViews(context, snapshot, manager.getAppWidgetOptions(id)))
        }
        for (id in billIds) {
            manager.updateAppWidget(id, buildBillViews(context, id, snapshot, manager.getAppWidgetOptions(id)))
            manager.notifyAppWidgetViewDataChanged(id, R.id.widget_bill_list)
        }
        for (id in retroIds) {
            manager.updateAppWidget(id, buildRetroViews(context, id, snapshot, manager.getAppWidgetOptions(id)))
            manager.notifyAppWidgetViewDataChanged(id, R.id.widget_retro_list)
        }
        for ((look, ids) in styledTargets) {
            for (id in ids) {
                manager.updateAppWidget(id, buildStyledViews(context, id, look, snapshot, manager.getAppWidgetOptions(id)))
                manager.notifyAppWidgetViewDataChanged(id, R.id.ws_list)
            }
        }
        for ((look, ids) in squareTargets) {
            for (id in ids) {
                manager.updateAppWidget(id, buildSquareViews(context, id, look, snapshot, manager.getAppWidgetOptions(id)))
                manager.notifyAppWidgetViewDataChanged(id, R.id.ws2_list)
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

        when (info.provider.className) {
            TimeCheckCompactWidgetProvider::class.java.name -> {
                manager.updateAppWidget(appWidgetId, buildCompactViews(context, snapshot, options))
            }
            TimeCheckReceiptWidgetProvider::class.java.name -> {
                manager.updateAppWidget(appWidgetId, buildBillViews(context, appWidgetId, snapshot, options))
                manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_bill_list)
            }
            TimeCheckRetroWidgetProvider::class.java.name -> {
                manager.updateAppWidget(appWidgetId, buildRetroViews(context, appWidgetId, snapshot, options))
                manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_retro_list)
            }
            else -> {
                StyledWidgetLook.byProviderClass(info.provider.className)?.let { look ->
                    manager.updateAppWidget(appWidgetId, buildStyledViews(context, appWidgetId, look, snapshot, options))
                    manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.ws_list)
                    return@withContext
                }
                SquareWidgetLook.byProviderClass(info.provider.className)?.let { look ->
                    manager.updateAppWidget(appWidgetId, buildSquareViews(context, appWidgetId, look, snapshot, options))
                    manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.ws2_list)
                }
            }
        }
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
        manager.updateAppWidget(appWidgetId, buildStyledViews(context, appWidgetId, look, snapshot, options))
        manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.ws_list)
    }

    suspend fun updateSingleSquareWidget(
        context: Context,
        look: SquareWidgetLook,
        appWidgetId: Int,
        newOptions: Bundle? = null,
    ) = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        val options = newOptions ?: manager.getAppWidgetOptions(appWidgetId)
        val snapshot = loadSnapshot(context)
        manager.updateAppWidget(appWidgetId, buildSquareViews(context, appWidgetId, look, snapshot, options))
        manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.ws2_list)
    }

    private fun Bundle?.dp(key: String, fallback: Int): Int =
        this?.getInt(key, 0)?.takeIf { it > 0 } ?: fallback

    private fun bindScrollableList(
        context: Context,
        views: RemoteViews,
        appWidgetId: Int,
        listViewId: Int,
        emptyViewId: Int,
        nameColor: Int,
        timeColor: Int,
        alertColor: Int,
        fontVariant: Int,
        textSizeSp: Float,
        durationFormat: DurationFormat,
        emptyText: String,
        showList: Boolean,
        compactLabels: Boolean,
        pendingRequestCode: Int,
    ) {
        if (!showList) {
            views.setViewVisibility(listViewId, View.GONE)
            views.setViewVisibility(emptyViewId, View.GONE)
            return
        }
        views.setViewVisibility(listViewId, View.VISIBLE)
        views.setTextViewText(emptyViewId, emptyText)
        views.setEmptyView(listViewId, emptyViewId)

        val adapterIntent = Intent(context, ReceiptWidgetListService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(ReceiptWidgetListService.EXTRA_NAME_COLOR, nameColor)
            putExtra(ReceiptWidgetListService.EXTRA_TIME_COLOR, timeColor)
            putExtra(ReceiptWidgetListService.EXTRA_ALERT_COLOR, alertColor)
            putExtra(ReceiptWidgetListService.EXTRA_FONT_VARIANT, fontVariant)
            putExtra(ReceiptWidgetListService.EXTRA_TEXT_SIZE_SP, textSizeSp)
            putExtra(ReceiptWidgetListService.EXTRA_DURATION_FORMAT, durationFormat.id)
            putExtra(ReceiptWidgetListService.EXTRA_COMPACT_LABELS, compactLabels)
            // Encode extras into Uri so Android creates a fresh factory whenever theme/style changes.
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        views.setRemoteAdapter(listViewId, adapterIntent)
        views.setPendingIntentTemplate(listViewId, openAppTemplateIntent(context, pendingRequestCode))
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
        val palette = DynamicPaletteEngine.resolveReceiptPalette(context, prefs.receiptThemeStyle, snapshot.isDark)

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
        appWidgetId: Int,
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val comparison = snapshot.comparison
        val views = RemoteViews(context.packageName, R.layout.widget_receipt_bill)
        val palette = DynamicPaletteEngine.resolveReceiptPalette(context, prefs.receiptThemeStyle, snapshot.isDark)

        val minW = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        val showList = minH >= 105
        val rowTextSize = if (minW >= 280 && minH >= 240) 12f else 11f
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

        val emptyText = if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.widget_bill_subtitle, "ACCESS REQUIRED")
            views.setTextViewText(R.id.widget_bill_total, "—")
            views.setTextColor(R.id.widget_bill_total, ink)
            views.setTextViewText(R.id.widget_bill_comparison, "")
            "TAP TO GRANT USAGE ACCESS"
        } else {
            views.setTextViewText(
                R.id.widget_bill_subtitle,
                "CHK ${receipt.checkNumber} · ${ReceiptFormatters.displayDate(receipt.dateMillis).uppercase(Locale.getDefault())}",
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
            "NO ORDERS YET TODAY"
        }

        bindScrollableList(
            context = context,
            views = views,
            appWidgetId = appWidgetId,
            listViewId = R.id.widget_bill_list,
            emptyViewId = R.id.widget_bill_empty,
            nameColor = ink,
            timeColor = ink,
            alertColor = crimson,
            fontVariant = ReceiptWidgetListService.FONT_MONO,
            textSizeSp = rowTextSize,
            durationFormat = prefs.durationFormat,
            emptyText = emptyText,
            showList = showList,
            compactLabels = false,
            pendingRequestCode = 403,
        )

        views.setOnClickPendingIntent(R.id.widget_bill_root, openAppPendingIntent(context, 403))
        views.setOnClickPendingIntent(R.id.widget_bill_refresh, refreshPendingIntent(context, 404))
        return views
    }

    private fun buildRetroViews(
        context: Context,
        appWidgetId: Int,
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val comparison = snapshot.comparison
        val isDark = snapshot.isDark
        val views = RemoteViews(context.packageName, R.layout.widget_retro_receipt)

        val minW = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        val showList = minH >= 105
        val rowTextSize = if (minW >= 280 && minH >= 240) 12f else 11f
        val totalTextSize = when {
            minW < 200 || minH < 120 -> 16f
            minH >= 250 && minW >= 260 -> 24f
            else -> 20f
        }
        views.setTextViewTextSize(R.id.widget_retro_total, TypedValue.COMPLEX_UNIT_SP, totalTextSize)
        views.setViewVisibility(R.id.widget_retro_footer, if (minH < 130) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_retro_stamp, if (minW < 180) View.GONE else View.VISIBLE)

        val ink = if (isDark) RETRO_DARK_INK else RETRO_INK
        val muted = if (isDark) RETRO_DARK_MUTED else RETRO_MUTED
        val rule = if (isDark) RETRO_DARK_RULE else RETRO_INK
        val crimson = if (isDark) RETRO_DARK_CRIMSON else RETRO_CRIMSON
        val sage = if (isDark) RETRO_DARK_SAGE else RETRO_SAGE

        views.setInt(
            R.id.widget_retro_root,
            "setBackgroundResource",
            if (isDark) R.drawable.bg_widget_retro_outer_dark else R.drawable.bg_widget_retro_outer,
        )
        views.setInt(
            R.id.widget_retro_banner,
            "setBackgroundResource",
            if (isDark) R.drawable.bg_widget_retro_banner_dark else R.drawable.bg_widget_retro_banner,
        )
        views.setInt(R.id.widget_retro_rule_top_1, "setBackgroundColor", rule)
        views.setInt(R.id.widget_retro_rule_top_2, "setBackgroundColor", rule)
        views.setInt(R.id.widget_retro_rule_bot_1, "setBackgroundColor", rule)
        views.setInt(R.id.widget_retro_rule_bot_2, "setBackgroundColor", rule)
        views.setTextColor(R.id.widget_retro_date, muted)
        views.setTextColor(R.id.widget_retro_check, crimson)
        views.setTextColor(R.id.widget_retro_col_item, muted)
        views.setTextColor(R.id.widget_retro_col_time, muted)
        views.setTextColor(R.id.widget_retro_total_label, muted)
        views.setTextColor(R.id.widget_retro_empty, muted)
        views.setTextColor(R.id.widget_retro_footer, if (isDark) muted else RETRO_FOOTER)

        views.setInt(R.id.widget_retro_refresh, "setColorFilter", RETRO_CREAM)
        views.setTextViewText(R.id.widget_retro_title, "★ ${prefs.headerTitle.take(18).uppercase(Locale.US)} ★")

        val emptyText = if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.widget_retro_date, "CHECK CLOSED")
            views.setTextViewText(R.id.widget_retro_check, "NO ACCESS")
            views.setTextViewText(R.id.widget_retro_total, "—")
            views.setTextColor(R.id.widget_retro_total, ink)
            views.setTextViewText(R.id.widget_retro_stamp, "CLOSED")
            views.setTextColor(R.id.widget_retro_stamp, crimson)
            views.setTextViewText(R.id.widget_retro_footer, "TIMECHECK DINER · EST. 2026")
            "TAP TO GRANT USAGE ACCESS"
        } else {
            views.setTextViewText(
                R.id.widget_retro_date,
                "DATE: ${ReceiptFormatters.displayDate(receipt.dateMillis).uppercase(Locale.getDefault())}",
            )
            views.setTextViewText(R.id.widget_retro_check, "CHK ${receipt.checkNumber}")

            val isOver = receipt.totalTimeMs > prefs.dailyBudgetMinutes * 60_000L
            views.setTextViewText(
                R.id.widget_retro_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.widget_retro_total, if (isOver) crimson else ink)

            views.setTextViewText(
                R.id.widget_retro_stamp,
                when {
                    receipt.items.isEmpty() -> "NO ORDERS"
                    isOver -> "OVER TAB"
                    else -> "PAID IN FULL"
                },
            )
            views.setTextColor(R.id.widget_retro_stamp, if (isOver) crimson else sage)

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
            "NO ORDERS LOGGED YET"
        }

        bindScrollableList(
            context = context,
            views = views,
            appWidgetId = appWidgetId,
            listViewId = R.id.widget_retro_list,
            emptyViewId = R.id.widget_retro_empty,
            nameColor = ink,
            timeColor = ink,
            alertColor = crimson,
            fontVariant = ReceiptWidgetListService.FONT_MONO,
            textSizeSp = rowTextSize,
            durationFormat = prefs.durationFormat,
            emptyText = emptyText,
            showList = showList,
            compactLabels = false,
            pendingRequestCode = 405,
        )

        views.setOnClickPendingIntent(R.id.widget_retro_root, openAppPendingIntent(context, 405))
        views.setOnClickPendingIntent(R.id.widget_retro_refresh, refreshPendingIntent(context, 406))
        return views
    }

    private fun buildStyledViews(
        context: Context,
        appWidgetId: Int,
        look: StyledWidgetLook,
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val spec = look.spec
        val baseP = spec.palette(snapshot.isDark)
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val comparison = snapshot.comparison
        val views = RemoteViews(context.packageName, spec.variant.layoutRes)

        val useDynamicM3 = look == StyledWidgetLook.M3 ||
            (prefs.receiptThemeStyle.isMaterialYou && (look == StyledWidgetLook.GLASS || look == StyledWidgetLook.PASTEL))
        val dynamic = if (useDynamicM3) {
            DynamicPaletteEngine.resolveM3WidgetColors(context, prefs.receiptThemeStyle, snapshot.isDark)
        } else null

        val ink = dynamic?.ink ?: baseP.ink
        val muted = dynamic?.muted ?: baseP.muted
        val accent = dynamic?.accent ?: baseP.accent
        val alert = dynamic?.alert ?: baseP.alert
        val badgeText = dynamic?.badgeText ?: baseP.badgeText
        val divider = dynamic?.divider ?: baseP.divider
        val iconTint = dynamic?.ink ?: baseP.iconTint

        val minW = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160)
        val showList = minH >= 105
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

        views.setInt(R.id.ws_root, "setBackgroundResource", baseP.bgRes)
        views.setInt(R.id.ws_badge, "setBackgroundResource", baseP.badgeBgRes)
        if (dynamic != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(R.id.ws_root, "setBackgroundTintList", ColorStateList.valueOf(dynamic.bg))
            views.setColorStateList(R.id.ws_badge, "setBackgroundTintList", ColorStateList.valueOf(dynamic.badgeBg))
        }
        views.setInt(R.id.ws_divider, "setBackgroundColor", divider)
        if (spec.variant == StyledLayoutVariant.EDITORIAL) {
            views.setInt(R.id.ws_divider_2, "setBackgroundColor", divider)
        }
        views.setInt(R.id.ws_refresh, "setColorFilter", iconTint)

        views.setTextViewText(R.id.ws_header, spec.headerLabel)
        views.setTextColor(R.id.ws_header, ink)
        views.setTextColor(R.id.ws_meta, muted)
        views.setTextColor(R.id.ws_badge, badgeText)
        views.setTextColor(R.id.ws_empty, muted)
        views.setTextColor(R.id.ws_footer, muted)
        views.setTextViewTextSize(R.id.ws_total, TypedValue.COMPLEX_UNIT_SP, totalTextSize)

        views.setViewVisibility(R.id.ws_badge, if (minW < 175) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.ws_delta, if (minW < 175 || minH < 100) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.ws_footer, if (minH < 130) View.GONE else View.VISIBLE)

        val timeColor = if (spec.variant == StyledLayoutVariant.HUD) accent else ink

        val emptyText = if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.ws_meta, "ACCESS REQUIRED")
            views.setTextViewText(R.id.ws_badge, "LOCKED")
            views.setTextViewText(R.id.ws_total, "—")
            views.setTextColor(R.id.ws_total, ink)
            views.setTextViewText(R.id.ws_delta, "")
            views.setTextViewText(R.id.ws_footer, "TAP TO GRANT USAGE ACCESS")
            "TAP TO GRANT ACCESS"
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
            views.setTextColor(R.id.ws_total, if (isOver) alert else ink)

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
                        pct > 0 -> alert
                        pct < 0 -> accent
                        else -> muted
                    },
                )
            } else {
                views.setTextViewText(R.id.ws_delta, "${receipt.items.size} apps")
                views.setTextColor(R.id.ws_delta, muted)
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
            spec.emptyRowsText
        }

        val reqBase = 500 + look.ordinal * 2
        bindScrollableList(
            context = context,
            views = views,
            appWidgetId = appWidgetId,
            listViewId = R.id.ws_list,
            emptyViewId = R.id.ws_empty,
            nameColor = ink,
            timeColor = timeColor,
            alertColor = alert,
            fontVariant = spec.variant.fontVariant,
            textSizeSp = rowTextSize,
            durationFormat = prefs.durationFormat,
            emptyText = emptyText,
            showList = showList,
            compactLabels = false,
            pendingRequestCode = reqBase,
        )

        views.setOnClickPendingIntent(R.id.ws_root, openAppPendingIntent(context, reqBase))
        views.setOnClickPendingIntent(R.id.ws_refresh, refreshPendingIntent(context, reqBase + 1))
        return views
    }

    private fun buildSquareViews(
        context: Context,
        appWidgetId: Int,
        look: SquareWidgetLook,
        snapshot: WidgetSnapshot,
        options: Bundle?,
    ): RemoteViews {
        val prefs = snapshot.prefs
        val receipt = snapshot.receipt
        val isDark = snapshot.isDark
        val views = RemoteViews(context.packageName, R.layout.widget_square_2x2)

        val bgRes: Int
        val badgeBgRes: Int
        val ink: Int
        val muted: Int
        val accent: Int
        val alert: Int
        val badgeText: Int
        val iconTint: Int

        val useDynamicSq = look == SquareWidgetLook.M3 ||
            (prefs.receiptThemeStyle.isMaterialYou && look == SquareWidgetLook.GLASS)
        val dynamic = if (useDynamicSq) {
            DynamicPaletteEngine.resolveM3WidgetColors(context, prefs.receiptThemeStyle, isDark)
        } else null

        val base = look.baseLook
        if (base != null) {
            val p = base.spec.palette(isDark)
            bgRes = p.bgRes
            badgeBgRes = p.badgeBgRes
            ink = dynamic?.ink ?: p.ink
            muted = dynamic?.muted ?: p.muted
            accent = dynamic?.accent ?: p.accent
            alert = dynamic?.alert ?: p.alert
            badgeText = dynamic?.badgeText ?: p.badgeText
            iconTint = dynamic?.ink ?: p.iconTint
        } else {
            bgRes = if (isDark) R.drawable.bg_widget_retro_outer_dark else R.drawable.bg_widget_retro_outer
            badgeBgRes = if (isDark) R.drawable.bg_widget_retro_banner_dark else R.drawable.bg_widget_retro_banner
            ink = if (isDark) RETRO_DARK_INK else RETRO_INK
            muted = if (isDark) RETRO_DARK_MUTED else RETRO_MUTED
            accent = if (isDark) RETRO_DARK_SAGE else RETRO_SAGE
            alert = if (isDark) RETRO_DARK_CRIMSON else RETRO_CRIMSON
            badgeText = RETRO_CREAM
            iconTint = if (isDark) RETRO_DARK_INK else RETRO_INK
        }

        val minH = options.dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
        val showList = minH >= 96

        views.setInt(R.id.ws2_root, "setBackgroundResource", bgRes)
        views.setInt(R.id.ws2_badge, "setBackgroundResource", badgeBgRes)
        if (dynamic != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(R.id.ws2_root, "setBackgroundTintList", ColorStateList.valueOf(dynamic.bg))
            views.setColorStateList(R.id.ws2_badge, "setBackgroundTintList", ColorStateList.valueOf(dynamic.badgeBg))
        }
        views.setInt(R.id.ws2_refresh, "setColorFilter", iconTint)
        views.setTextViewText(R.id.ws2_header, look.headerLabel)
        views.setTextColor(R.id.ws2_header, ink)
        views.setTextColor(R.id.ws2_badge, badgeText)
        views.setTextColor(R.id.ws2_empty, muted)

        val capMs = (prefs.dailyBudgetMinutes * 60_000L).coerceAtLeast(60_000L)
        val progressPct = if (receipt != null) {
            ((receipt.totalTimeMs * 100L) / capMs).toInt().coerceIn(0, 100)
        } else 0
        for (progId in SQUARE_PROGRESS_IDS) {
            if (progId == look.progressViewId) {
                views.setViewVisibility(progId, View.VISIBLE)
                views.setProgressBar(progId, 100, progressPct, false)
                if (dynamic != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val barColor = if (receipt != null && receipt.totalTimeMs > capMs) alert else accent
                    views.setColorStateList(progId, "setProgressTintList", ColorStateList.valueOf(barColor))
                    views.setColorStateList(progId, "setProgressBackgroundTintList", ColorStateList.valueOf(dynamic.progressTrack))
                }
            } else {
                views.setViewVisibility(progId, View.GONE)
            }
        }

        val emptyText = if (!snapshot.hasAccess || receipt == null) {
            views.setTextViewText(R.id.ws2_total, "—")
            views.setTextColor(R.id.ws2_total, ink)
            views.setTextViewText(R.id.ws2_badge, "OFF")
            "Grant access"
        } else {
            val isOver = receipt.totalTimeMs > capMs
            views.setTextViewText(
                R.id.ws2_total,
                ReceiptFormatters.formatDuration(receipt.totalTimeMs, prefs.durationFormat, false),
            )
            views.setTextColor(R.id.ws2_total, if (isOver) alert else ink)
            views.setTextViewText(R.id.ws2_badge, if (isOver) "OVER" else "$progressPct%")
            "No activity"
        }

        val timeColor = if (look == SquareWidgetLook.GAMING) accent else ink
        val reqBase = 600 + look.ordinal * 2
        bindScrollableList(
            context = context,
            views = views,
            appWidgetId = appWidgetId,
            listViewId = R.id.ws2_list,
            emptyViewId = R.id.ws2_empty,
            nameColor = ink,
            timeColor = timeColor,
            alertColor = alert,
            fontVariant = look.fontVariant,
            textSizeSp = 10f,
            durationFormat = prefs.durationFormat,
            emptyText = emptyText,
            showList = showList,
            compactLabels = true,
            pendingRequestCode = reqBase,
        )

        views.setOnClickPendingIntent(R.id.ws2_root, openAppPendingIntent(context, reqBase))
        views.setOnClickPendingIntent(R.id.ws2_refresh, refreshPendingIntent(context, reqBase + 1))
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

    private fun openAppTemplateIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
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
