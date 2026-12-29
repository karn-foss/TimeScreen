package com.example.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

class TimeCheckReceiptWidgetProvider : AppWidgetProvider() {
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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ReceiptWidgetUpdater.ACTION_REFRESH_WIDGETS -> {
                runWidgetAsync { ReceiptWidgetUpdater.updateAllWidgets(context) }
            }
            ReceiptWidgetUpdater.ACTION_CYCLE_WIDGET_MODE -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    runWidgetAsync { ReceiptWidgetUpdater.cycleWidgetMode(context, appWidgetId) }
                }
            }
        }
    }
}
