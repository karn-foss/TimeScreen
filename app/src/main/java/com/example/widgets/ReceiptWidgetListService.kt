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
import com.example.data.PreferencesRepository
import com.example.data.ReceiptFormatters
import com.example.data.UsageStatsRepository
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class ReceiptWidgetListService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        ReceiptWidgetListFactory(applicationContext, intent)

    companion object {
        const val EXTRA_NAME_COLOR = "extra_name_color"
        const val EXTRA_TIME_COLOR = "extra_time_color"
        const val EXTRA_ALERT_COLOR = "extra_alert_color"
        const val EXTRA_FONT_VARIANT = "extra_font_variant"
        const val EXTRA_TEXT_SIZE_SP = "extra_text_size_sp"
        const val EXTRA_DURATION_FORMAT = "extra_duration_format"
        const val EXTRA_COMPACT_LABELS = "extra_compact_labels"

        const val FONT_SANS = 0
        const val FONT_MONO = 1
        const val FONT_SERIF = 2
    }
}

private class ReceiptWidgetListFactory(
    private val context: Context,
    intent: Intent,
) : RemoteViewsService.RemoteViewsFactory {

    private val nameColor = intent.getIntExtra(ReceiptWidgetListService.EXTRA_NAME_COLOR, 0xFF1E1B17.toInt())
    private val timeColor = intent.getIntExtra(ReceiptWidgetListService.EXTRA_TIME_COLOR, nameColor)
    private val alertColor = intent.getIntExtra(ReceiptWidgetListService.EXTRA_ALERT_COLOR, 0xFFB92E24.toInt())
    private val fontVariant = intent.getIntExtra(ReceiptWidgetListService.EXTRA_FONT_VARIANT, ReceiptWidgetListService.FONT_MONO)
    private val textSizeSp = intent.getFloatExtra(ReceiptWidgetListService.EXTRA_TEXT_SIZE_SP, 11f)
    private val compactLabels = intent.getBooleanExtra(ReceiptWidgetListService.EXTRA_COMPACT_LABELS, false)
    private var durationFormat = DurationFormat.fromId(intent.getStringExtra(ReceiptWidgetListService.EXTRA_DURATION_FORMAT))

    private var items: List<AppUsageLineItem> = emptyList()
    private var perAppLimits: Map<String, Int> = emptyMap()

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
                    Triple(prefs.durationFormat, prefs.perAppLimits, usageRepo.loadDailyReceipt(0, prefs).items)
                }
            }
            if (loaded != null) {
                durationFormat = loaded.first
                perAppLimits = loaded.second
                items = loaded.third
            } else {
                perAppLimits = emptyMap()
                items = emptyList()
            }
        } catch (_: Exception) {
            perAppLimits = emptyMap()
            items = emptyList()
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews? {
        val item = items.getOrNull(position) ?: return null
        val views = RemoteViews(context.packageName, rowLayoutRes)
        val locale = Locale.getDefault()
        val limitMins = perAppLimits[item.packageName]
        val isOverLimit = limitMins != null && item.totalTimeMs > limitMins * 60_000L
        val baseLabel = if (compactLabels) {
            item.appName
        } else {
            "${item.openCount}x ${item.appName.uppercase(locale)}"
        }
        val label = if (isOverLimit) "! $baseLabel" else baseLabel
        views.setTextViewText(R.id.wrow_name, label)
        views.setTextViewText(
            R.id.wrow_time,
            ReceiptFormatters.formatDuration(item.totalTimeMs, durationFormat),
        )
        views.setTextColor(R.id.wrow_name, if (isOverLimit) alertColor else nameColor)
        views.setTextColor(R.id.wrow_time, if (isOverLimit) alertColor else timeColor)
        views.setTextViewTextSize(R.id.wrow_name, TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        views.setTextViewTextSize(R.id.wrow_time, TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        views.setOnClickFillInIntent(R.id.wrow_root, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        items.getOrNull(position)?.packageName?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
