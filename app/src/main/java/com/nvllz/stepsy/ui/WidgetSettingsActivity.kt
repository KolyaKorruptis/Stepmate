package com.nvllz.stepsy.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nvllz.stepsy.R
import com.nvllz.stepsy.ui.components.PrimaryButton
import com.nvllz.stepsy.ui.components.SegmentedSelector
import com.nvllz.stepsy.ui.components.SettingDivider
import com.nvllz.stepsy.ui.components.SettingGroup
import com.nvllz.stepsy.ui.components.SettingRow
import com.nvllz.stepsy.ui.components.SwitchSetting
import com.nvllz.stepsy.ui.theme.StepsyTheme
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.Util
import com.nvllz.stepsy.util.WidgetStyle
import com.nvllz.stepsy.util.WidgetStyle.TextColor

/**
 * A widget's settings (background and text colour), opened from the home screen by long-pressing
 * the widget. The wallpaper shows behind a live preview, so the choice can be judged in place.
 */
class WidgetSettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        Util.applyTheme(AppPreferences.theme)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
        if (info == null || info.provider.packageName != packageName) {
            finish()
            return
        }
        // Keep the widget even when this screen is left without a change.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        val ring = info.provider.className == WidgetRingProvider::class.java.name

        setContent {
            val uiMode = when (AppPreferences.theme) {
                "light" -> Configuration.UI_MODE_NIGHT_NO
                "dark" -> Configuration.UI_MODE_NIGHT_YES
                else -> null
            }
            StepsyTheme(uiModeOverride = uiMode, drawBackground = false) {
                WidgetSettingsScreen(id, ring, onDone = { finish() })
            }
        }
    }
}

@Composable
private fun WidgetSettingsScreen(appWidgetId: Int, ring: Boolean, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var style by remember { mutableStateOf(WidgetStyle.get(ctx, appWidgetId)) }

    fun change(new: WidgetStyle.Style) {
        style = new
        WidgetStyle.set(ctx, appWidgetId, new)
        val steps = AppPreferences.steps
        if (ring) WidgetRingProvider.updateWidget(ctx, appWidgetId, steps)
        else WidgetCompactProvider.updateWidget(ctx, appWidgetId, steps)
    }

    Column(Modifier.fillMaxSize()) {
        // The widget over the wallpaper, drawn from the same views the home screen gets.
        Box(Modifier.weight(1f).fillMaxWidth().statusBarsPadding(), contentAlignment = Alignment.Center) {
            val side = 150.dp
            key(style) {
                AndroidView(
                    factory = { context ->
                        FrameLayout(context).apply {
                            val steps = AppPreferences.steps
                            val views = if (ring) WidgetRingProvider.buildViews(context, appWidgetId, steps, side.value)
                            else WidgetCompactProvider.buildViews(context, appWidgetId, steps, side.value)
                            // Inflated as the launcher would: an AppCompat context swaps in views RemoteViews can't drive.
                            addView(views.apply(context.applicationContext, this))
                        }
                    },
                    modifier = Modifier.size(side),
                )
            }
        }

        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(if (ring) R.string.widget_ring else R.string.widget_steps),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp),
            )

            SettingGroup {
                SwitchSetting(
                    title = stringResource(R.string.widget_transparent),
                    checked = style.transparent,
                    onCheckedChange = { change(style.copy(transparent = it)) },
                )
                SettingDivider()
                SettingRow(title = stringResource(R.string.widget_text_color), onClick = null, trailing = {})
                SegmentedSelector(
                    options = listOf(
                        TextColor.AUTO to stringResource(R.string.widget_text_auto),
                        TextColor.WHITE to stringResource(R.string.widget_text_white),
                        TextColor.BLACK to stringResource(R.string.widget_text_black),
                    ),
                    selected = style.text,
                    onSelect = { change(style.copy(text = it)) },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
            }

            PrimaryButton(stringResource(R.string.done), onDone, Modifier.fillMaxWidth())
        }
    }
}
