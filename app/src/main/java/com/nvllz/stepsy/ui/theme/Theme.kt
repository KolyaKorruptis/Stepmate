package com.nvllz.stepsy.ui.theme

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Material 3 theme: Material You colours from the wallpaper on Android 12+, the M3 baseline
 * scheme on older phones, and the default M3 typography in the system font.
 */
@Composable
fun StepsyTheme(
    uiModeOverride: Int? = null,
    drawBackground: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val uiMode = uiModeOverride ?: (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK)
    val dark = uiMode == Configuration.UI_MODE_NIGHT_YES
    val scheme: ColorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    run {
        val view = LocalView.current
        if (drawBackground) {
            DisposableEffect(dark) {
                (view.context as? Activity)?.window?.let { window ->
                    val controller = WindowInsetsControllerCompat(window, view)
                    controller.isAppearanceLightStatusBars = !dark
                    controller.isAppearanceLightNavigationBars = !dark
                }
                onDispose { }
            }
        }
        MaterialTheme(colorScheme = scheme) {
            if (drawBackground) {
                Surface(color = scheme.surface, contentColor = scheme.onSurface, content = content)
            } else {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
            }
        }
    }
}
