package com.example.widgets

import android.content.Context

/**
 * Interactive display modes that users can cycle through on any TimeCheck widget by tapping
 * its status/mode badge pill.
 */
enum class WidgetViewMode(
    val id: String,
    val badgeLabel: String,
    val headerSuffix: String,
) {
    TOP_APPS("top_apps", "APPS", "TOP APPS"),
    BUDGET_REMAINING("budget_remaining", "BUDGET", "BUDGET LEFT"),
    YESTERDAY_VS_TODAY("yesterday_vs_today", "VS YDAY", "YDAY VS TODAY");

    fun next(): WidgetViewMode = when (this) {
        TOP_APPS -> BUDGET_REMAINING
        BUDGET_REMAINING -> YESTERDAY_VS_TODAY
        YESTERDAY_VS_TODAY -> TOP_APPS
    }

    companion object {
        fun fromId(id: String?): WidgetViewMode =
            entries.firstOrNull { it.id == id } ?: TOP_APPS
    }
}

/**
 * Lightweight SharedPreferences store mapping each appWidgetId to its active WidgetViewMode.
 * Chosen over DataStore so RemoteViewsFactory can read it synchronously on binder threads.
 */
object WidgetViewModeStore {

    private const val PREFS_NAME = "timecheck_widget_modes"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getMode(context: Context, appWidgetId: Int): WidgetViewMode {
        val raw = prefs(context).getString("mode_$appWidgetId", null)
        return WidgetViewMode.fromId(raw)
    }

    fun cycleMode(context: Context, appWidgetId: Int): WidgetViewMode {
        val next = getMode(context, appWidgetId).next()
        prefs(context).edit().putString("mode_$appWidgetId", next.id).apply()
        return next
    }

    fun remove(context: Context, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        prefs(context).edit().apply {
            for (id in appWidgetIds) remove("mode_$id")
        }.apply()
    }
}
