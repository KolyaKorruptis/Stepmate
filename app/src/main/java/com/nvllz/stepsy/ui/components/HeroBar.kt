package com.nvllz.stepsy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.nvllz.stepsy.ui.theme.StepsyTheme

private val HeroBarHeight = 20.dp

/** Goal progress bar: one flat colour, chosen by [StepColors] from the real (not animated) progress. */
@Composable
fun HeroBar(shown: State<Float>, progress: Float, modifier: Modifier = Modifier) {
    val track = StepsyTheme.colors.muted
    val fill by animateColorAsState(StepColors.forRatio(progress), tween(400), label = "heroColor")
    Canvas(modifier.fillMaxWidth().height(HeroBarHeight)) {
        val r = CornerRadius(size.height / 2f)
        drawRoundRect(track, cornerRadius = r)
        val f = shown.value.coerceIn(0f, 1f)
        if (f > 0f) {
            drawRoundRect(fill, size = Size(maxOf(size.width * f, size.height), size.height), cornerRadius = r)
        }
    }
}
