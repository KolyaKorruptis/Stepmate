package com.nvllz.stepsy.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.stepsy.R
import com.nvllz.stepsy.util.Util
import java.util.Calendar

@Composable
fun PauseStepCountingDialog(
    onDismiss: () -> Unit,
    onPauseForMinutes: (Int) -> Unit,
    onPauseIndefinitely: () -> Unit,
) {
    val ctx = LocalContext.current
    fun resumeAt(minutes: Int): String {
        val cal = Calendar.getInstance()
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE) + minutes
        return Util.timeLabel(ctx, minute)
    }

    StepsyDialog(
        title = stringResource(R.string.pause_step_counting),
        onDismiss = onDismiss,
        dismissText = stringResource(android.R.string.cancel),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // All four cards share one size: two equal columns, and a height that fits the tallest title
            // line (the ∞) and one subtitle line (each shrinks rather than wraps).
            val typography = MaterialTheme.typography
            val cardHeight = with(LocalDensity.current) {
                typography.titleLarge.lineHeight.toDp() + typography.bodySmall.lineHeight.toDp()
            } + SubtitleGap + CardPadding * 2
            val row = Modifier.fillMaxWidth().height(cardHeight)
            val gap = Arrangement.spacedBy(10.dp)
            Row(row, horizontalArrangement = gap) {
                PauseCard(stringResource(R.string.pause_30_minutes), resumeAt(30), Modifier.weight(1f).fillMaxHeight()) {
                    onPauseForMinutes(30)
                }
                PauseCard(stringResource(R.string.pause_1_hour), resumeAt(60), Modifier.weight(1f).fillMaxHeight()) {
                    onPauseForMinutes(60)
                }
            }
            Row(row, horizontalArrangement = gap) {
                PauseCard(stringResource(R.string.pause_3_hours), resumeAt(180), Modifier.weight(1f).fillMaxHeight()) {
                    onPauseForMinutes(180)
                }
                PauseCard(
                    "",
                    stringResource(R.string.pause_indefinitely),
                    Modifier.weight(1f).fillMaxHeight(),
                    hero = true,
                ) {
                    onPauseIndefinitely()
                }
            }
        }
    }
}

@Composable
private fun PauseCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    hero: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 8.dp, vertical = CardPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val style = if (hero) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall
        OneLine(if (hero) "∞" else title, style, MaterialTheme.colorScheme.onSurface)
        if (subtitle.isNotEmpty()) {
            OneLine(
                subtitle, MaterialTheme.typography.bodySmall, MaterialTheme.colorScheme.onSurfaceVariant,
                Modifier.padding(top = SubtitleGap),
            )
        }
    }
}

/** A centred single line that shrinks (down to 70 %) instead of wrapping, e.g. with a large font size. */
@Composable
private fun OneLine(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, modifier, color = color, style = style, textAlign = TextAlign.Center,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.7f, maxFontSize = style.fontSize, stepSize = 0.25.sp),
    )
}

private val CardPadding = 14.dp
private val SubtitleGap = 3.dp
