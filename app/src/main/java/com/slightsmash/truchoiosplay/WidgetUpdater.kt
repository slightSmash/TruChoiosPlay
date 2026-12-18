package com.slightsmash.truchoiosplay

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.slightsmash.truchoiosplay.R

/** Builds what the widget shows and wires its buttons. Nothing here touches C++. */
object WidgetUpdater {
    const val ACTION_PLAY_PAUSE = "com.slightsmash.truchoiosplay.widget.PLAY_PAUSE"
    const val ACTION_NEXT = "com.slightsmash.truchoiosplay.widget.NEXT"
    const val ACTION_PREVIOUS = "com.slightsmash.truchoiosplay.widget.PREVIOUS"

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    /** Refresh every widget on the home screen (call after the song / play state changed). */
    fun updateAll(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app)
        val ids = manager.getAppWidgetIds(ComponentName(app, MusicWidgetProvider::class.java))
        if (ids.isNotEmpty()) update(app, manager, ids)
    }

    fun updateOne(context: Context, widgetId: Int) {
        val app = context.applicationContext
        update(app, AppWidgetManager.getInstance(app), intArrayOf(widgetId))
    }

    fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) manager.updateAppWidget(id, build(context, id))
    }

    private fun build(context: Context, widgetId: Int): RemoteViews {
        val state = WidgetPrefs.state(context)
        val settings = WidgetPrefs.settings(context, widgetId)
        val views = RemoteViews(context.packageName, R.layout.widget_player)

        // ----- content -----
        views.setTextViewText(
            R.id.widget_title,
            state.title.ifEmpty { context.getString(R.string.widget_nothing_playing) }
        )
        views.setTextViewText(R.id.widget_playlist, state.playlist)
        views.setViewVisibility(R.id.widget_playlist, if (state.playlist.isEmpty()) View.GONE else View.VISIBLE)
        views.setImageViewResource(
            R.id.widget_play,
            if (state.playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )

        // ----- settings: background opacity + button style -----
        views.setInt(R.id.widget_bg, "setImageAlpha", settings.opacityPercent * 255 / 100)
        val buttonBackground = when (settings.buttonStyle) {
            ButtonStyle.ROUND -> R.drawable.widget_btn_round
            ButtonStyle.SQUARE -> R.drawable.widget_btn_square
            ButtonStyle.PLAIN -> 0                       // 0 = no background
        }
        for (button in intArrayOf(R.id.widget_prev, R.id.widget_play, R.id.widget_next)) {
            views.setInt(button, "setBackgroundResource", buttonBackground)
        }

        // ----- clicks -----
        views.setOnClickPendingIntent(R.id.widget_prev, actionIntent(context, ACTION_PREVIOUS, 1))
        views.setOnClickPendingIntent(R.id.widget_play, actionIntent(context, ACTION_PLAY_PAUSE, 2))
        views.setOnClickPendingIntent(R.id.widget_next, actionIntent(context, ACTION_NEXT, 3))

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            FLAGS
        )
        views.setOnClickPendingIntent(R.id.widget_info, openApp)
        views.setOnClickPendingIntent(R.id.widget_bg, openApp)

        val openSettings = PendingIntent.getActivity(
            context, widgetId,
            Intent(context, WidgetSettingsActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .setData(Uri.parse("truchoiosplay://widget/$widgetId"))   // unique per widget
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            FLAGS
        )
        views.setOnClickPendingIntent(R.id.widget_settings, openSettings)

        return views
    }

    private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, WidgetActionReceiver::class.java).setAction(action),
            FLAGS
        )
}
