package com.nvllz.stepsy.ui.components

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private val TrackColor = Color(0x40808080)

/** The track over a bare wallpaper, where the usual one all but disappears. */
val StrongTrackColor = Color(0x80808080)

/**
 * Goal progress ring: grey track, and an arc that runs through the step colour scale from red up to
 * the current count. One lap is the daily goal; beyond it, the next lap draws over the previous one.
 * With [pulse], a glow in the arc's colours ripples out from it, inwards and outwards, and fades
 * whenever the count goes up, so a live count visibly moves.
 */
@Composable
fun StepRing(steps: Int, goal: Int, strokeWidth: Dp, modifier: Modifier = Modifier, pulse: Boolean = false) {
    val effectiveGoal = if (goal > 0) goal else StepColors.FALLBACK_GOAL
    val progress by animateFloatAsState(steps / effectiveGoal.toFloat(), tween(350), label = "ring")
    // One ripple per step, each running 0 → 1. Steps come faster than a ripple lasts, so they overlap.
    val ripples = remember { mutableStateListOf<Animatable<Float, AnimationVector1D>>() }
    val scope = rememberCoroutineScope()
    var lastSteps by remember { mutableIntStateOf(steps) }
    var lastRipple by remember { mutableLongStateOf(0L) }
    LaunchedEffect(steps) {
        val grew = pulse && steps > lastSteps
        lastSteps = steps
        // The step counter sometimes delivers a backlog of updates within milliseconds; spacing ripples
        // at least half a ripple apart keeps it to two at once (real steps are >= 0.4 s apart).
        val now = SystemClock.uptimeMillis()
        if (grew && now - lastRipple >= RIPPLE_MS / 2) {
            lastRipple = now
            val ripple = Animatable(0f)
            ripples.add(ripple)
            scope.launch {
                try {
                    ripple.animateTo(1f, tween(RIPPLE_MS, easing = LinearEasing))
                } finally {
                    ripples.remove(ripple)
                }
            }
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val stroke = strokeWidth.toPx()
        if (ripples.isNotEmpty() && progress > 0f) {
            val colors = rippleStops(progress)
            for (ripple in ripples) {
                drawRipple(ripple.value, stroke, colors, inward = false)
                drawRipple(ripple.value, stroke, colors, inward = true)
            }
        }
        drawStepRing(progress, stroke)
    }
}

private const val RIPPLE_MS = 650

/** How far the ripple spreads from each edge of the ring, in ring widths. */
private const val RIPPLE_SPREAD = 1.75f

/**
 * One side of a ripple at stage [t] (0–1, linear in time): a glow in [colors] (see [rippleStops]) that
 * starts at the ring's inner or outer edge, runs [RIPPLE_SPREAD] ring widths away from it and fades out
 * on the way. The unfilled part of the ring casts none.
 */
private fun DrawScope.drawRipple(t: Float, stroke: Float, colors: Array<Pair<Float, Color>>, inward: Boolean) {
    val radius = (size.minDimension - stroke) / 2
    // The ring's edge the ripple starts from, and where it has got to.
    val edge = if (inward) radius - stroke / 2 else radius + stroke / 2
    // Spreads fast, then slows (ease out); fades evenly.
    val spread = 1f - (1f - t) * (1f - t)
    val band = stroke * RIPPLE_SPREAD * (0.15f + 0.85f * spread)
    val front = if (inward) edge - band else edge + band
    val reach = maxOf(edge, front) + 2f
    val shade = Color.Black.copy(alpha = RIPPLE_ALPHA * (1f - t))
    // The band in the arc's colours, then a radial mask (DstIn) that fades it away from the ring.
    drawContext.canvas.saveLayer(Rect(center, reach), Paint())
    rotate(-90f) {
        drawCircle(Brush.sweepGradient(*colors, center = center), (edge + front) / 2, style = Stroke(band))
    }
    val stops = if (inward) {
        arrayOf(0f to Color.Transparent, front / reach to Color.Transparent, edge / reach to shade, (edge + 1f) / reach to Color.Transparent, 1f to Color.Transparent)
    } else {
        arrayOf(0f to Color.Transparent, (edge - 1f) / reach to Color.Transparent, edge / reach to shade, front / reach to Color.Transparent, 1f to Color.Transparent)
    }
    // Reaches a little past the band, so the mask also clears the band's anti-aliased edges.
    drawCircle(Brush.radialGradient(*stops, center = center, radius = reach), reach, blendMode = BlendMode.DstIn)
    drawContext.canvas.restore()
}

/**
 * The colours around the ring for a ripple, clockwise from the top: what the arc shows there. Like the
 * arc's round ends, it runs out softly over [RIPPLE_END_FADE] of a lap past the tip (and, below the goal,
 * before the start); above the goal, the previous lap fades in ahead of the tip just as the ring draws it.
 */
private fun rippleStops(progress: Float): Array<Pair<Float, Color>> {
    val laps = floor(progress).toInt()
    val tip = progress - laps
    val tipColor = StepColors.blendedForRatio(progress)
    val samples = 360
    return Array(samples + 1) { i ->
        val at = i / samples.toFloat()
        if (at <= tip) return@Array at to StepColors.blendedForRatio(laps + at)
        val pastTip = smooth(1f - (at - tip) / RIPPLE_END_FADE)
        val (under, underAlpha) = when {
            laps > 0 -> StepColors.blendedForRatio(laps - 1 + at) to tipFade(at, tip)
            else -> StepColors.Red to smooth((at - (1f - RIPPLE_END_FADE)) / RIPPLE_END_FADE) // before the start
        }
        at to if (pastTip >= underAlpha) tipColor.copy(alpha = pastTip) else under.copy(alpha = underAlpha)
    }
}

/** Smoothstep of [x] clamped to 0–1. */
private fun smooth(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Share of a lap over which a ripple runs out past the arc's ends. */
private const val RIPPLE_END_FADE = 0.03f

/** Opacity of the glow at the ring's edge when a ripple starts. */
private const val RIPPLE_ALPHA = 0.4f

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
        val alpha = tipFade(at, tip)
        at to StepColors.blendedForRatio(index + at).copy(alpha = alpha)
    }
    drawArc(
        Brush.sweepGradient(*stops, center = center), tip * 360f, (1f - tip) * 360f, useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius), size = Size(radius * 2, radius * 2),
        style = Stroke(stroke),
    )
}

/** Opacity of the previous lap at [at] (a fraction of the lap), ahead of the current lap's [tip]. */
private fun tipFade(at: Float, tip: Float): Float = smooth((at - tip) / TIP_FADE)

/** Share of a lap over which the previous lap fades in ahead of the tip. */
private const val TIP_FADE = 0.15f

/** Round end of the arc, drawn separately so the gradient's wrap-around never shows in it. */
private fun DrawScope.cap(angle: Float, color: Color, radius: Float, stroke: Float) {
    val rad = Math.toRadians(angle.toDouble())
    drawCircle(color, stroke / 2, Offset(center.x + radius * cos(rad).toFloat(), center.y + radius * sin(rad).toFloat()))
}
