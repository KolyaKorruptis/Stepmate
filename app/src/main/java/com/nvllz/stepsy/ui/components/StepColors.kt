package com.nvllz.stepsy.ui.components

import androidx.compose.ui.graphics.Color

/**
 * One flat colour per step count, from red (few steps) to blue (far beyond the goal).
 * Bands are fractions of the daily goal; without a goal, 10,000 steps stands in for it.
 * Green means the goal is reached.
 */
object StepColors {
    val Red = Color(0xFFE53935)
    val Orange = Color(0xFFFB8C00)
    val Yellow = Color(0xFFFDD835)
    val Green = Color(0xFF43A047)
    val Blue = Color(0xFF1E88E5)

    private const val FALLBACK_GOAL = 10_000

    fun forRatio(ratio: Float): Color = when {
        ratio < 1f / 3f -> Red
        ratio < 2f / 3f -> Orange
        ratio < 1f -> Yellow
        ratio < 1.5f -> Green
        else -> Blue
    }

    fun forSteps(steps: Int, goal: Int): Color =
        forRatio(steps.toFloat() / (if (goal > 0) goal else FALLBACK_GOAL))
}
