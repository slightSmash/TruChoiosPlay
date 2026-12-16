package com.slightsmash.truchoiosplay

import android.content.Context

enum class ButtonStyle { ROUND, SQUARE, PLAIN }

/** Per-widget settings (each widget on the home screen has its own). */
data class WidgetSettings(
    val opacityPercent: Int = 85,                 // background opacity 0..100
    val buttonStyle: ButtonStyle = ButtonStyle.ROUND
)

/** What the widget displays (shared by all widgets). `playlist` is e.g. "Playlist: My Mix". */
data class WidgetState(val title: String, val playlist: String, val playing: Boolean)

object WidgetPrefs {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)

    fun settings(context: Context, widgetId: Int): WidgetSettings {
        val p = prefs(context)
        val style = runCatching {
            ButtonStyle.valueOf(p.getString("style_$widgetId", ButtonStyle.ROUND.name) ?: ButtonStyle.ROUND.name)
        }.getOrDefault(ButtonStyle.ROUND)
        return WidgetSettings(p.getInt("opacity_$widgetId", 85).coerceIn(0, 100), style)
    }

    fun saveSettings(context: Context, widgetId: Int, settings: WidgetSettings) {
        prefs(context).edit()
            .putInt("opacity_$widgetId", settings.opacityPercent.coerceIn(0, 100))
            .putString("style_$widgetId", settings.buttonStyle.name)
            .apply()
    }

    fun clear(context: Context, widgetIds: IntArray) {
        val e = prefs(context).edit()
        for (id in widgetIds) e.remove("opacity_$id").remove("style_$id")
        e.apply()
    }

    fun state(context: Context): WidgetState {
        val p = prefs(context)
        return WidgetState(
            p.getString("title", "") ?: "",
            p.getString("playlist", "") ?: "",
            p.getBoolean("playing", false)
        )
    }

    /** Current song + play state (the playlist label is kept). */
    fun saveState(context: Context, title: String, playing: Boolean) {
        prefs(context).edit()
            .putString("title", title)
            .putBoolean("playing", playing)
            .apply()
    }

    /** Which playlist / folder the current queue comes from ("" = unknown, line is hidden). */
    fun savePlaylistLabel(context: Context, label: String) {
        prefs(context).edit().putString("playlist", label).apply()
    }
}
