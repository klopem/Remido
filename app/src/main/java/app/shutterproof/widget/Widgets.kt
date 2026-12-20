package app.shutterproof.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll

object Widgets {
    /** Redraws every placed widget. Each reads fresh data when it recomposes. */
    suspend fun updateAll(context: Context) {
        StatusWidget().updateAll(context)
        ButtonWidget().updateAll(context)
    }

    fun canRequestPin(context: Context): Boolean =
        AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /** Asks the launcher to place the status widget. */
    fun requestPinStatusWidget(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(context, StatusWidgetReceiver::class.java), null, null)
        }
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}

class ButtonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ButtonWidget()
}
