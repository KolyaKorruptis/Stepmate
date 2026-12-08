package com.nvllz.stepsy.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit

/** A small label above a value or a heading. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null, fontSize: TextUnit = TextUnit.Unspecified) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, fontSize = fontSize,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier, textAlign = textAlign,
    )
}
