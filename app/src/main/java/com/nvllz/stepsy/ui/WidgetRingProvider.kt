package com.nvllz.stepsy.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.nvllz.stepsy.R
import com.nvllz.stepsy.ui.components.StepColors
import com.nvllz.stepsy.util.AppPreferences
import java.text.NumberFormat

/**
 * The "Goal ring" widget: today's steps inside a ring that fills towards the daily goal,
 * coloured with the same step colour scale as the calendar and chart.
 */
class WidgetRingProvider : AppWidgetProvider() {

    companion object {
        private const val TRACK_COLOR = 0x40808080
        private const val PADDING_DP = 20f
        private const val FALLBACK_SIDE_DP = 100f

        fun updateWidget(context: Context, appWidgetId: Int, steps: Int) {
            val manager = AppWidgetManager.getInstance(context)
            val side = squareSideDp(manager.getAppWidgetOptions(appWidgetId))
            val diameter = side - PADDING_DP
            val goal = AppPreferences.dailyGoalTarget
            val views = RemoteViews(context.packageName, R.layout.widget_ring)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // A square box centred in the widget, however many cells it spans.
                views.setViewLayoutWidth(R.id.widget_ring_box, side, TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutHeight(R.id.widget_ring_box, side, TypedValue.COMPLEX_UNIT_DIP)
            }
            views.setTextViewText(R.id.widget_ring_steps, NumberFormat.getIntegerInstance().format(steps))
            views.setTextViewTextSize(R.id.widget_ring_steps, TypedValue.COMPLEX_UNIT_DIP, diameter * 0.2f)
            if (goal > 0) {
                val percent = NumberFormat.getPercentInstance().format(steps / goal.toDouble())
                views.setTextViewText(R.id.widget_ring_percent, percent)
                views.setTextViewTextSize(R.id.widget_ring_percent, TypedValue.COMPLEX_UNIT_DIP, diameter * 0.11f)
                views.setViewVisibility(R.id.widget_ring_percent, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_ring_percent, View.GONE)
            }

            val effectiveGoal = if (goal > 0) goal else StepColors.FALLBACK_GOAL
            views.setImageViewBitmap(
                R.id.widget_ring_image,
                ringBitmap(context, diameter, steps / effectiveGoal.toFloat(), StepColors.forSteps(steps, goal).toArgb()),
            )
            views.setOnClickPendingIntent(
                R.id.widget_ring_container, WidgetCompactProvider.openAppIntent(context, appWidgetId),
            )
            manager.updateAppWidget(appWidgetId, views)
        }

        /** The widget's shorter side in portrait (its width there is the minimum, its height the maximum). */
        private fun squareSideDp(options: Bundle?): Float {
            val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
            val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
            if (width <= 0 || height <= 0) return FALLBACK_SIDE_DP
            return minOf(width, height).toFloat().coerceAtLeast(PADDING_DP + 30f)
        }

        private fun ringBitmap(context: Context, diameterDp: Float, progress: Float, color: Int): Bitmap {
            val density = context.resources.displayMetrics.density
            val size = (diameterDp * density).toInt().coerceAtLeast(1)
            val stroke = size * 0.09f
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val rect = RectF(stroke / 2, stroke / 2, size - stroke / 2, size - stroke / 2)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
            }
            paint.color = TRACK_COLOR
            canvas.drawArc(rect, 0f, 360f, false, paint)
            val sweep = progress.coerceIn(0f, 1f) * 360f
            if (sweep > 0f) {
                paint.color = color
                canvas.drawArc(rect, -90f, sweep, false, paint)
            }
            return bitmap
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
}
