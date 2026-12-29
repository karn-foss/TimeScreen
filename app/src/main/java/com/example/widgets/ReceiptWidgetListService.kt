package com.example.widgets

import android.content.Context
import android.content.Intent
import android.os.Binder
import android.util.TypedValue
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.data.AppUsageLineItem
import com.example.data.DurationFormat
import com.example.data.LedgerDaySummary
import com.example.data.PreferencesRepository
import com.example.data.ReceiptFormatters
import com.example.data.UsageHistoryRepository
import com.example.data.UsageStatsRepository
import com.example.data.db.TimeCheckDatabase
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class ReceiptWidgetListService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        ReceiptWidgetListFactory(applicationContext, intent)

    companion object {
        const val EXTRA_NAME_COLOR = "extra_name_color"
        const val EXTRA_TIME_COLOR = "extra_time_color"
        const val EXTRA_ALERT_COLOR = "extra_alert_color"
        const val EXTRA_ACCENT_COLOR = "extra_accent_color"
        const val EXTRA_FONT_VARIANT = "extra_font_variant"
        const val EXTRA_TEXT_SIZE_SP = "extra_text_size_sp"
        const val EXTRA_DURATION_FORMAT = "extra_duration_format"
        const val EXTRA_COMPACT_LABELS = "extra_compact_labels"
        const val EXTRA_VIEW_MODE = "extra_view_mode"

        const val FONT_SANS = 0
        const val FONT_MONO = 1
        const val FONT_SERIF = 2
    }
}

private data class WidgetRowItem(
    val id: Long,
    val label: String,
    val value: String,
    val isAlert: Boolean = false,
    val isAccent: Boolean = false,
)

private class ReceiptWidgetListFactory(
    private val context: Context,
    intent: Intent,
) : RemoteViewsService.RemoteViewsFactory {

    private val nameColor = intent.getIntExtra(ReceiptWidgetListService.EXTRA_NAME_COLOR, 0xFF1E1B17.toInt())
    private val timeColor = intent.getIntExtra(ReceiptWidgetListService.EXTRA_TIME_COLOR, nameColor)
    private val alertColor = intent.getIntExtra(ReceiptWidgetListService.EXTRA_ALERT_COLOR, 0xFFB92E24.toInt())
    private val accentColor = intent.getIntExtra(ReceiptWidgetListService.EXTRA_ACCENT_COLOR, timeColor)
    private val fontVariant = intent.getIntExtra(ReceiptWidgetListService.EXTRA_FONT_VARIANT, ReceiptWidgetListService.FONT_MONO)
    private val textSizeSp = intent.getFloatExtra(ReceiptWidgetListService.EXTRA_TEXT_SIZE_SP, 11f)
    private val compactLabels = intent.getBooleanExtra(ReceiptWidgetListService.EXTRA_COMPACT_LABELS, false)
    private val viewMode = WidgetViewMode.fromId(intent.getStringExtra(ReceiptWidgetListService.EXTRA_VIEW_MODE))
    private var durationFormat = DurationFormat.fromId(intent.getStringExtra(ReceiptWidgetListService.EXTRA_DURATION_FORMAT))

    private var rows: List<WidgetRowItem> = emptyList()

    private val rowLayoutRes: Int = when (fontVariant) {
        ReceiptWidgetListService.FONT_SANS -> R.layout.widget_list_row_sans
        ReceiptWidgetListService.FONT_SERIF -> R.layout.widget_list_row_serif
        else -> R.layout.widget_list_row_mono
    }

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val token = Binder.clearCallingIdentity()
        try {
            val loaded = runBlocking(Dispatchers.IO) {
                val prefs = PreferencesRepository(context).getCurrentPreferences()
                val usageRepo = UsageStatsRepository(context)
                if (!usageRepo.hasUsageAccess()) {
                    null
                } else {
                    val receipt = usageRepo.loadDailyReceipt(0, prefs)
                    val format = prefs.durationFormat
                    val locale = Locale.getDefault()
                    val builtRows = when (viewMode) {
                        WidgetViewMode.TOP_APPS -> buildTopAppRows(receipt.items, prefs.perAppLimits, format, locale)
                        WidgetViewMode.BUDGET_REMAINING -> buildBudgetRows(receipt, prefs.dailyBudgetMinutes, prefs.perAppLimits, format, locale)
                        WidgetViewMode.YESTERDAY_VS_TODAY -> {
                            val historyRepo = UsageHistoryRepository(TimeCheckDatabase.getInstance(context).dailyUsageDao())
                            val ydayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(-1))
                            val yday = historyRepo.getByDateKey(ydayKey)?.let { entity ->
                                LedgerDaySummary(
                                    dateKey = entity.dateKey,
                                    dateMillis = entity.dateMillis,
                                    checkNumber = entity.checkNumber,
                                    totalTimeMs = entity.totalTimeMs,
                                    itemCount = entity.itemCount,
                                    pickupCount = entity.pickupCount,
                                    topAppName = entity.topAppName,
                                )
                            } ?: usageRepo.loadDaySummary(-1, prefs)
                            buildComparisonRows(receipt, yday, format, locale)
                        }
                    }
                    format to builtRows
                }
            }
            if (loaded != null) {
                durationFormat = loaded.first
                rows = loaded.second
            } else {
                rows = emptyList()
            }
        } catch (_: Exception) {
            rows = emptyList()
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    private fun buildTopAppRows(
        items: List<AppUsageLineItem>,
        perAppLimits: Map<String, Int>,
        format: DurationFormat,
        locale: Locale,
    ): List<WidgetRowItem> = items.map { item ->
        val limitMins = perAppLimits[item.packageName]
        val isOverLimit = limitMins != null && item.totalTimeMs > limitMins * 60_000L
        val baseLabel = if (compactLabels) {
            item.appName
        } else {
            "${item.openCount}x ${item.appName.uppercase(locale)}"
        }
        WidgetRowItem(
            id = item.packageName.hashCode().toLong(),
            label = if (isOverLimit) "! $baseLabel" else baseLabel,
            value = ReceiptFormatters.formatDuration(item.totalTimeMs, format),
            isAlert = isOverLimit,
        )
    }

    private fun buildBudgetRows(
        receipt: com.example.data.DailyReceipt,
        dailyBudgetMinutes: Int,
        perAppLimits: Map<String, Int>,
        format: DurationFormat,
        locale: Locale,
    ): List<WidgetRowItem> {
        val capMs = (dailyBudgetMinutes * 60_000L).coerceAtLeast(60_000L)
        val remainingMs = capMs - receipt.totalTimeMs
        val isOver = remainingMs < 0L
        val pct = ((receipt.totalTimeMs * 100L) / capMs).toInt()
        val list = mutableListOf(
            WidgetRowItem(
                id = 1001L,
                label = if (compactLabels) "Daily Cap" else "DAILY CAP",
                value = ReceiptFormatters.formatDuration(capMs, format, false),
            ),
            WidgetRowItem(
                id = 1002L,
                label = if (compactLabels) "Used" else "USED TODAY",
                value = ReceiptFormatters.formatDuration(receipt.totalTimeMs, format, false),
                isAlert = isOver,
            ),
            WidgetRowItem(
                id = 1003L,
                label = when {
                    isOver && compactLabels -> "Over Cap"
                    isOver -> "OVER TAB"
                    compactLabels -> "Remaining"
                    else -> "LEFT ON TAB"
                },
                value = ReceiptFormatters.formatDuration(abs(remainingMs), format, false),
                isAlert = isOver,
                isAccent = !isOver,
            ),
            WidgetRowItem(
                id = 1004L,
                label = if (compactLabels) "% Used" else "CAP USED",
                value = "$pct%",
                isAlert = isOver,
                isAccent = !isOver,
            ),
            WidgetRowItem(
                id = 1005L,
                label = if (compactLabels) "Pickups" else "PICKUPS",
                value = "${receipt.pickupCount}",
            ),
        )
        if (receipt.items.isNotEmpty()) {
            val avgPerApp = receipt.totalTimeMs / receipt.items.size
            list.add(
                WidgetRowItem(
                    id = 1006L,
                    label = if (compactLabels) "Avg / App" else "AVG / APP",
                    value = ReceiptFormatters.formatDuration(avgPerApp, format, false),
                )
            )
        }
        val cappedItems = receipt.items.filter { perAppLimits.containsKey(it.packageName) }
        for (item in cappedItems) {
            val limitMs = (perAppLimits[item.packageName] ?: continue) * 60_000L
            val diff = limitMs - item.totalTimeMs
            val appOver = diff < 0L
            val shortName = if (compactLabels) item.appName.take(10) else item.appName.uppercase(locale).take(12)
            list.add(
                WidgetRowItem(
                    id = 2000L + item.packageName.hashCode().toLong(),
                    label = if (appOver) "! $shortName" else shortName,
                    value = if (appOver) "+${ReceiptFormatters.formatDuration(-diff, format, false)}"
                    else "${ReceiptFormatters.formatDuration(diff, format, false)} left",
                    isAlert = appOver,
                    isAccent = !appOver,
                )
            )
        }
        return list
    }

    private fun buildComparisonRows(
        receipt: com.example.data.DailyReceipt,
        yesterday: LedgerDaySummary?,
        format: DurationFormat,
        locale: Locale,
    ): List<WidgetRowItem> {
        val ydayMs = yesterday?.totalTimeMs ?: 0L
        val diffMs = receipt.totalTimeMs - ydayMs
        val hasYday = ydayMs > 0L
        val pctLabel = if (hasYday) {
            val pct = ((diffMs * 100.0) / ydayMs).toInt()
            when {
                pct > 0 -> "+$pct%"
                pct < 0 -> "$pct%"
                else -> "0%"
            }
        } else {
            "—"
        }
        val todayTop = receipt.items.maxByOrNull { it.totalTimeMs }?.appName
        val ydayTop = yesterday?.topAppName
        val list = mutableListOf(
            WidgetRowItem(
                id = 3001L,
                label = if (compactLabels) "Today" else "TODAY",
                value = ReceiptFormatters.formatDuration(receipt.totalTimeMs, format, false),
            ),
            WidgetRowItem(
                id = 3002L,
                label = if (compactLabels) "Yesterday" else "YESTERDAY",
                value = if (hasYday) ReceiptFormatters.formatDuration(ydayMs, format, false) else "—",
            ),
            WidgetRowItem(
                id = 3003L,
                label = if (compactLabels) "Diff" else "CHANGE",
                value = when {
                    !hasYday -> "NEW"
                    diffMs > 0L -> "+${ReceiptFormatters.formatDuration(diffMs, format, false)}"
                    diffMs < 0L -> "-${ReceiptFormatters.formatDuration(-diffMs, format, false)}"
                    else -> "SAME"
                },
                isAlert = hasYday && diffMs > 0L,
                isAccent = hasYday && diffMs < 0L,
            ),
            WidgetRowItem(
                id = 3004L,
                label = if (compactLabels) "% Change" else "VS YDAY %",
                value = pctLabel,
                isAlert = hasYday && diffMs > 0L,
                isAccent = hasYday && diffMs < 0L,
            ),
            WidgetRowItem(
                id = 3005L,
                label = if (compactLabels) "Pickups" else "PICKUPS TODAY",
                value = "${receipt.pickupCount}",
            ),
        )
        if (yesterday != null) {
            list.add(
                WidgetRowItem(
                    id = 3006L,
                    label = if (compactLabels) "Yday Pkp" else "PICKUPS YDAY",
                    value = "${yesterday.pickupCount}",
                )
            )
        }
        if (!todayTop.isNullOrBlank()) {
            list.add(
                WidgetRowItem(
                    id = 3007L,
                    label = if (compactLabels) "Top Now" else "TOP TODAY",
                    value = if (compactLabels) todayTop.take(9) else todayTop.uppercase(locale).take(12),
                )
            )
        }
        if (!ydayTop.isNullOrBlank()) {
            list.add(
                WidgetRowItem(
                    id = 3008L,
                    label = if (compactLabels) "Top Yday" else "TOP YDAY",
                    value = if (compactLabels) ydayTop.take(9) else ydayTop.uppercase(locale).take(12),
                )
            )
        }
        return list
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews? {
        val row = rows.getOrNull(position) ?: return null
        val views = RemoteViews(context.packageName, rowLayoutRes)
        val labelColor = when {
            row.isAlert -> alertColor
            else -> nameColor
        }
        val valueColor = when {
            row.isAlert -> alertColor
            row.isAccent -> accentColor
            else -> timeColor
        }
        views.setTextViewText(R.id.wrow_name, row.label)
        views.setTextViewText(R.id.wrow_time, row.value)
        views.setTextColor(R.id.wrow_name, labelColor)
        views.setTextColor(R.id.wrow_time, valueColor)
        views.setTextViewTextSize(R.id.wrow_name, TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        views.setTextViewTextSize(R.id.wrow_time, TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        views.setOnClickFillInIntent(R.id.wrow_root, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        rows.getOrNull(position)?.id ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
