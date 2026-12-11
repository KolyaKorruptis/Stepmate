package com.nvllz.stepsy.util

import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews

/** Per-widget look, set from the widget's settings: background on or off, and the text colour. */
object WidgetStyle {

    enum class TextColor(val key: String, val argb: Int?) {
        /** The layout's own colour, which follows light/dark and Material You. */
        AUTO("auto", null),
        WHITE("white", Color.WHITE),
        BLACK("black", Color.BLACK),
    }

    data class Style(val transparent: Boolean = false, val text: TextColor = TextColor.AUTO)

    private fun prefs(context: Context) = context.getSharedPreferences("widget_style", Context.MODE_PRIVATE)

    fun get(context: Context, appWidgetId: Int): Style {
        val p = prefs(context)
        val text = p.getString("text_$appWidgetId", null)
        return Style(
            transparent = p.getBoolean("transparent_$appWidgetId", false),
            text = TextColor.entries.firstOrNull { it.key == text } ?: TextColor.AUTO,
        )
    }

    fun set(context: Context, appWidgetId: Int, style: Style) {
        prefs(context).edit()
            .putBoolean("transparent_$appWidgetId", style.transparent)
            .putString("text_$appWidgetId", style.text.key)
            .apply()
    }

    fun remove(context: Context, appWidgetIds: IntArray) {
        val editor = prefs(context).edit()
        appWidgetIds.forEach { editor.remove("transparent_$it").remove("text_$it") }
        editor.apply()
    }

    /** Applies [style] to freshly inflated [views]: [background] is the view carrying the card, [texts] the labels. */
    fun apply(style: Style, views: RemoteViews, background: Int, vararg texts: Int) {
        if (style.transparent) views.setInt(background, "setBackgroundColor", Color.TRANSPARENT)
        style.text.argb?.let { color -> texts.forEach { views.setTextColor(it, color) } }
    }
}
