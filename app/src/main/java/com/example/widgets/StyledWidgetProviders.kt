package com.example.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

open class StyledTimeCheckWidgetProvider(
    private val look: StyledWidgetLook,
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        runWidgetAsync {
            for (id in appWidgetIds) {
                ReceiptWidgetUpdater.updateSingleStyledWidget(context, look, id)
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        runWidgetAsync {
            ReceiptWidgetUpdater.updateSingleStyledWidget(context, look, appWidgetId, newOptions)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetViewModeStore.remove(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ReceiptWidgetUpdater.ACTION_REFRESH_WIDGETS) {
            runWidgetAsync { ReceiptWidgetUpdater.updateAllWidgets(context) }
        }
    }
}

open class SquareTimeCheckWidgetProvider(
    private val look: SquareWidgetLook,
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        runWidgetAsync {
            for (id in appWidgetIds) {
                ReceiptWidgetUpdater.updateSingleSquareWidget(context, look, id)
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        runWidgetAsync {
            ReceiptWidgetUpdater.updateSingleSquareWidget(context, look, appWidgetId, newOptions)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetViewModeStore.remove(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ReceiptWidgetUpdater.ACTION_REFRESH_WIDGETS) {
            runWidgetAsync { ReceiptWidgetUpdater.updateAllWidgets(context) }
        }
    }
}

class TimeCheckGlassWidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.GLASS)
class TimeCheckM3WidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.M3)
class TimeCheckGamingWidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.GAMING)
class TimeCheckCyberWidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.CYBER)
class TimeCheckTerminalWidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.TERMINAL)
class TimeCheckNewspaperWidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.NEWSPAPER)
class TimeCheckBlueprintWidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.BLUEPRINT)
class TimeCheckPastelWidgetProvider : StyledTimeCheckWidgetProvider(StyledWidgetLook.PASTEL)

class TimeCheckSquareGlassWidgetProvider : SquareTimeCheckWidgetProvider(SquareWidgetLook.GLASS)
class TimeCheckSquareM3WidgetProvider : SquareTimeCheckWidgetProvider(SquareWidgetLook.M3)
class TimeCheckSquareGamingWidgetProvider : SquareTimeCheckWidgetProvider(SquareWidgetLook.GAMING)
class TimeCheckSquareRetroWidgetProvider : SquareTimeCheckWidgetProvider(SquareWidgetLook.RETRO)
