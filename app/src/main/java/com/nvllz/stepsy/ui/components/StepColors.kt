package com.nvllz.stepsy.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * One flat colour per step count, from red (few steps) to magenta (three times the goal).
 * Bands are fractions of the daily goal; without a goal, 5,000 steps stands in for it.
 * Below the goal: red, deep orange, orange, amber, yellow in steps of 20 %.
 * Green means the goal is reached; teal, turquoise and blue follow at 133 %, 167 % and 200 %,
 * purple at 250 % and magenta at 300 %.
 */
object StepColors {
    val Red = Color(0xFFE53935)
    val DeepOrange = Color(0xFFF4511E)
    val Orange = Color(0xFFFB8C00)
    val Amber = Color(0xFFFFB300)
    val Yellow = Color(0xFFFDD835)
    val Green = Color(0xFF43A047)
    val Teal = Color(0xFF00897B)
    val Turquoise = Color(0xFF00ACC1)
    val Blue = Color(0xFF1E88E5)
    val Purple = Color(0xFF7C3AED)
    val Magenta = Color(0xFFC026D3)

    const val FALLBACK_GOAL = 5_000

    /** Lower bound (fraction of the goal) of each colour band, in ascending order. */
    private val bands = listOf(
        0f to Red,
        0.2f to DeepOrange,
        0.4f to Orange,
        0.6f to Amber,
        0.8f to Yellow,
        1f to Green,
        4f / 3f to Teal,
        5f / 3f to Turquoise,
        2f to Blue,
        2.5f to Purple,
        3f to Magenta,
    )

    fun forRatio(ratio: Float): Color = bands.lastOrNull { ratio >= it.first }?.second ?: Red

    /** Smooth version of the scale for the goal ring: each band's colour sits at its lower bound. */
    fun blendedForRatio(ratio: Float): Color {
        val next = bands.indexOfFirst { it.first > ratio }
        if (next < 0) return bands.last().second
        if (next == 0) return bands.first().second
        val (a, ca) = bands[next - 1]
        val (b, cb) = bands[next]
        return lerp(ca, cb, (ratio - a) / (b - a))
    }

    /** Gradient stops (position within [from, to] mapped to 0..1) of the blended scale. */
    fun blendedStops(from: Float, to: Float): Array<Pair<Float, Color>> {
        val inner = bands.filter { it.first > from && it.first < to }
            .map { (it.first - from) / (to - from) to it.second }
        return (listOf(0f to blendedForRatio(from)) + inner + listOf(1f to blendedForRatio(to))).toTypedArray()
    }

    fun forSteps(steps: Int, goal: Int): Color =
        forRatio(steps.toFloat() / (if (goal > 0) goal else FALLBACK_GOAL))
}
