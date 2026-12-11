package com.nvllz.stepsy.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import com.nvllz.stepsy.R
import com.nvllz.stepsy.ui.components.StepColors
import com.nvllz.stepsy.ui.components.StrongTrackColor
import com.nvllz.stepsy.ui.components.stepRingBitmap
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.WidgetStyle
import java.text.NumberFormat

/**
 * The "Goal ring" widget: today's steps inside the same goal ring as on the home screen
 * (colour gradient up to the current count, further laps above 100 %).
 */
class WidgetRingProvider : AppWidgetProvider() {

    companion object {
        private const val PADDING_DP = 20f
        private const val FALLBACK_SIDE_DP = 100f

        fun updateWidget(context: Context, appWidgetId: Int, steps: Int) {
            val manager = AppWidgetManager.getInstance(context)
            val side = squareSideDp(manager.getAppWidgetOptions(appWidgetId))
            manager.updateAppWidget(appWidgetId, buildViews(context, appWidgetId, steps, side))
        }

        /** The widget as a [side] dp square. */
        fun buildViews(context: Context, appWidgetId: Int, steps: Int, side: Float): RemoteViews {
            val diameter = side - PADDING_DP
            val goal = AppPreferences.dailyGoalTarget
            val views = RemoteViews(context.packageName, R.layout.widget_ring)

            squareBox(views, R.id.widget_ring_box, side)
            views.setTextViewText(R.id.widget_ring_steps, NumberFormat.getIntegerInstance().format(steps))
            views.setTextViewTextSize(R.id.widget_ring_steps, TypedValue.COMPLEX_UNIT_DIP, diameter * 0.2f)
            val style = WidgetStyle.get(context, appWidgetId)
            WidgetStyle.apply(style, views, R.id.widget_ring_box, R.id.widget_ring_steps)

            val effectiveGoal = if (goal > 0) goal else StepColors.FALLBACK_GOAL
            views.setImageViewBitmap(
                R.id.widget_ring_image,
                ringBitmap(context, diameter, steps / effectiveGoal.toFloat(), strongTrack = style.transparent),
            )
            views.setOnClickPendingIntent(
                R.id.widget_ring_container, WidgetCompactProvider.openAppIntent(context, appWidgetId),
            )
            return views
        }

        /** Sizes [box] to a [side] dp square, centred in the widget however many cells it spans. */
        internal fun squareBox(views: RemoteViews, box: Int, side: Float) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setViewLayoutWidth(box, side, TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutHeight(box, side, TypedValue.COMPLEX_UNIT_DIP)
            }
        }

        /** The widget's shorter side in portrait (its width there is the minimum, its height the maximum). */
        internal fun squareSideDp(options: Bundle?): Float {
            val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
            val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
            if (width <= 0 || height <= 0) return FALLBACK_SIDE_DP
            return minOf(width, height).toFloat().coerceAtLeast(PADDING_DP + 30f)
        }

        private fun ringBitmap(context: Context, diameterDp: Float, progress: Float, strongTrack: Boolean): Bitmap {
            val size = (diameterDp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
            return if (strongTrack) stepRingBitmap(size, size * 0.09f, progress, StrongTrackColor)
            else stepRingBitmap(size, size * 0.09f, progress)
        }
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
