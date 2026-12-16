package com.slightsmash.truchoiosplay

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/**
 * Handles the widget's play/pause, next and previous buttons by sending the command
 * to the player service (works even when the app screen is closed).
 * If nothing is loaded in the player these buttons do nothing: open the app and pick a song.
 */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pending = goAsync()
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()

        future.addListener({
            try {
                val controller = future.get()
                when (action) {
                    WidgetUpdater.ACTION_PLAY_PAUSE ->
                        if (controller.isPlaying) controller.pause() else controller.play()
                    WidgetUpdater.ACTION_NEXT -> controller.seekToNextMediaItem()
                    WidgetUpdater.ACTION_PREVIOUS -> controller.seekToPreviousMediaItem()
                }
            } catch (e: Exception) {
                Log.e("MusicWidget", "Widget command failed", e)
            }
            // Give the command a moment to reach the service before disconnecting.
            Handler(Looper.getMainLooper()).postDelayed({
                MediaController.releaseFuture(future)
                pending.finish()
            }, 500)
        }, ContextCompat.getMainExecutor(app))
    }
}
