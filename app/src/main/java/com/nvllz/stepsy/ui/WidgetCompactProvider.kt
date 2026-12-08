package com.nvllz.stepsy.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.nvllz.stepsy.R
import com.nvllz.stepsy.util.AppPreferences
import java.text.NumberFormat

/**
 * The "Steps" widget: today's step count, nothing else. Colours come from the layout
 * (light/dark and the phone's Material You colours); the text sizes itself to the widget.
 */
class WidgetCompactProvider : AppWidgetProvider() {

    companion object {
        fun updateWidget(context: Context, appWidgetId: Int, steps: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_compact)
            views.setTextViewText(R.id.widget_compact_steps, NumberFormat.getIntegerInstance().format(steps))
            views.setOnClickPendingIntent(R.id.widget_compact_container, openAppIntent(context, appWidgetId))
            AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, views)
        }

        internal fun openAppIntent(context: Context, requestCode: Int): PendingIntent =
            PendingIntent.getActivity(
                context, requestCode, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val steps = AppPreferences.steps
        appWidgetIds.forEach { updateWidget(context, it, steps) }
    }
}
