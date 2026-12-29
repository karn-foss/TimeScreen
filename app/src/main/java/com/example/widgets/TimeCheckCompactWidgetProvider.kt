package com.example.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

class TimeCheckCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        runWidgetAsync { ReceiptWidgetUpdater.updateAllWidgets(context) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        runWidgetAsync { ReceiptWidgetUpdater.updateSingleWidget(context, appWidgetId, newOptions) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetViewModeStore.remove(context, appWidgetIds)
    }
}
