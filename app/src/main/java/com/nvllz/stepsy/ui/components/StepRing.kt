package com.nvllz.stepsy.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private val TrackColor = Color(0x40808080)

/** The track over a bare wallpaper, where the usual one all but disappears. */
val StrongTrackColor = Color(0x80808080)

/**
 * Goal progress ring: grey track, and an arc that runs through the step colour scale from red up to
 * the current count. One lap is the daily goal; beyond it, the next lap draws over the previous one.
 */
@Composable
fun StepRing(steps: Int, goal: Int, strokeWidth: Dp, modifier: Modifier = Modifier) {
    val effectiveGoal = if (goal > 0) goal else StepColors.FALLBACK_GOAL
    val progress by animateFloatAsState(steps / effectiveGoal.toFloat(), tween(350), label = "ring")
    Canvas(modifier.fillMaxSize()) { drawStepRing(progress, strokeWidth.toPx()) }
}

/** The goal ring as a bitmap, for the "Goal ring" widget. [progress] is steps / goal. */
fun stepRingBitmap(sizePx: Int, strokePx: Float, progress: Float, track: Color = TrackColor): Bitmap {
    val image = ImageBitmap(sizePx, sizePx)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(sizePx.toFloat(), sizePx.toFloat())) {
        drawStepRing(progress, strokePx, track)
    }
    return image.asAndroidBitmap()
}

/** Draws the ring centred in the draw area. [progress] is steps / goal and may exceed 1. */
fun DrawScope.drawStepRing(progress: Float, stroke: Float, track: Color = TrackColor) {
    val radius = (size.minDimension - stroke) / 2
    drawCircle(track, radius, style = Stroke(stroke))
    if (progress <= 0f) return

    val laps = floor(progress).toInt()
    val tip = progress - laps
    // Angle 0 is at the top after rotating; arcs run clockwise.
    rotate(-90f) {
        if (laps == 0) {
            lap(0, tip, radius, stroke)
            cap(0f, StepColors.Red, radius, stroke)
        } else {
            previousLap(laps - 1, tip, radius, stroke)
            if (tip > 0f) lap(laps, tip, radius, stroke)
        }
        cap(tip * 360f, StepColors.blendedForRatio(progress), radius, stroke)
    }
}

/** Part [fraction] of lap [index] (lap 0 covers 0–100 % of the goal, lap 1 100–200 %, …), with flat ends. */
private fun DrawScope.lap(index: Int, fraction: Float, radius: Float, stroke: Float) {
    val brush = Brush.sweepGradient(*StepColors.blendedStops(index.toFloat(), index + 1f), center = center)
    drawArc(
        brush, 0f, fraction * 360f, useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius), size = Size(radius * 2, radius * 2),
        style = Stroke(stroke),
    )
}

/**
 * The full lap [index] underneath the current one. Only the part ahead of the tip ([tip], a fraction of
 * the lap) shows, and it fades in from the tip over [TIP_FADE] so the tip stands out.
 */
private fun DrawScope.previousLap(index: Int, tip: Float, radius: Float, stroke: Float) {
    val samples = 96
    val stops = Array(samples + 1) { i ->
        val at = i / samples.toFloat()
        val alpha = ((at - tip) / TIP_FADE).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        at to StepColors.blendedForRatio(index + at).copy(alpha = alpha)
    }
    drawArc(
        Brush.sweepGradient(*stops, center = center), tip * 360f, (1f - tip) * 360f, useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius), size = Size(radius * 2, radius * 2),
        style = Stroke(stroke),
    )
}

/** Share of a lap over which the previous lap fades in ahead of the tip. */
private const val TIP_FADE = 0.15f

/** Round end of the arc, drawn separately so the gradient's wrap-around never shows in it. */
private fun DrawScope.cap(angle: Float, color: Color, radius: Float, stroke: Float) {
    val rad = Math.toRadians(angle.toDouble())
    drawCircle(color, stroke / 2, Offset(center.x + radius * cos(rad).toFloat(), center.y + radius * sin(rad).toFloat()))
}
