package com.nvllz.stepsy.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

enum class ToastKind { SUCCESS, ERROR, INFO }

data class ToastMessage(
    val text: String,
    val kind: ToastKind,
    val id: Long,
    val durationMs: Long,
)

@Stable
class ToastState {
    companion object {
        const val DURATION_SHORT = 2_500L
        const val DURATION_LONG = 3_500L
    }

    var current by mutableStateOf<ToastMessage?>(null)
        private set

    var bottomOffset by mutableStateOf(0.dp)

    fun show(
        text: String,
        kind: ToastKind = ToastKind.INFO,
        durationMs: Long = DURATION_SHORT,
    ) {
        current = ToastMessage(text, kind, System.nanoTime(), durationMs)
    }

    fun dismiss() {
        current = null
    }
}

val LocalToast = staticCompositionLocalOf<ToastState> { error("ToastState not provided") }

@Composable
fun rememberToastState() = remember { ToastState() }

@Composable
fun ToastHost(state: ToastState, modifier: Modifier = Modifier) {
    val message = state.current
    var lastMessage by remember { mutableStateOf(message) }
    if (message != null) lastMessage = message

    LaunchedEffect(message?.id) {
        if (message != null) {
            delay(message.durationMs)
            if (state.current?.id == message.id) state.dismiss()
        }
    }

    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(tween(250)) { it } + fadeIn(tween(250)),
        exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
        modifier = modifier.padding(bottom = state.bottomOffset),
    ) {
        AnimatedContent(
            targetState = lastMessage,
            transitionSpec = {
                ((slideInVertically(tween(250)) { it } + fadeIn(tween(250))) togetherWith fadeOut(tween(200)))
                    .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            contentAlignment = Alignment.BottomCenter,
            label = "toastContent",
        ) { pill ->
            pill?.let { ToastPill(it, onClick = state::dismiss) }
        }
    }
}

@Composable
private fun ToastPill(message: ToastMessage, onClick: () -> Unit, maxWidth: Dp = 560.dp) {
    Snackbar(
        Modifier
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .widthIn(max = maxWidth)
            .clickable(onClick = onClick)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(message.text)
    }
}
