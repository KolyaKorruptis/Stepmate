package com.nvllz.stepsy.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.nvllz.stepsy.R
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.WidgetStyle
import java.text.NumberFormat

/**
 * The "Steps" widget: today's step count, nothing else. Colours come from the layout
 * (light/dark and the phone's Material You colours) unless the widget's settings change them;
 * the text sizes itself to a square card in the middle of the widget.
 */
class WidgetCompactProvider : AppWidgetProvider() {

    companion object {
        fun updateWidget(context: Context, appWidgetId: Int, steps: Int) {
            val manager = AppWidgetManager.getInstance(context)
            val side = WidgetRingProvider.squareSideDp(manager.getAppWidgetOptions(appWidgetId))
            manager.updateAppWidget(appWidgetId, buildViews(context, appWidgetId, steps, side))
        }

        /** The widget as a [side] dp square. */
        fun buildViews(context: Context, appWidgetId: Int, steps: Int, side: Float): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_compact)
            WidgetRingProvider.squareBox(views, R.id.widget_compact_box, side)
            views.setTextViewText(R.id.widget_compact_steps, NumberFormat.getIntegerInstance().format(steps))
            WidgetStyle.apply(
                WidgetStyle.get(context, appWidgetId), views,
                R.id.widget_compact_box, R.id.widget_compact_steps,
            )
            views.setOnClickPendingIntent(R.id.widget_compact_container, openAppIntent(context, appWidgetId))
            return views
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

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle?,
    ) {
        updateWidget(context, appWidgetId, AppPreferences.steps)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) = WidgetStyle.remove(context, appWidgetIds)
}
