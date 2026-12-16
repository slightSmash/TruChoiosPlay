package com.slightsmash.truchoiosplay

import android.util.Log
import java.util.concurrent.Executors

/**
 * Every user/player event is forwarded to C++ from here, in order, on ONE background
 * thread. So slow C++ code never blocks the UI, and hooks never overlap.
 */
object NativeEvents {
    private val executor = Executors.newSingleThreadExecutor()

    private fun post(block: () -> Unit) {
        executor.execute {
            try {
                block()
            } catch (t: Throwable) {
                Log.e("NativeEvents", "C++ hook failed", t)
            }
        }
    }

    fun start(playlistsDir: String, host: HostCallbacks) = post {
        NativeBridge.initialize(playlistsDir, host)
        NativeBridge.onAppStarted()
    }

    fun songPicked(songPath: String, source: String) = post { NativeBridge.onSongPicked(songPath, source) }
    fun folderOpened(folderPath: String) = post { NativeBridge.onFolderOpened(folderPath) }
    fun playlistOpened(playlistFilePath: String) = post { NativeBridge.onPlaylistOpened(playlistFilePath) }

    fun playPressed(current: String) = post { NativeBridge.onPlayPressed(current) }
    fun pausePressed(current: String) = post { NativeBridge.onPausePressed(current) }
    fun nextPressed(current: String) = post { NativeBridge.onNextPressed(current) }
    fun previousPressed(current: String) = post { NativeBridge.onPreviousPressed(current) }
    fun seekChanged(song: String, positionMs: Long, durationMs: Long) =
        post { NativeBridge.onSeekChanged(song, positionMs, durationMs) }

    fun songStarted(songPath: String) = post { NativeBridge.onSongStarted(songPath) }
    fun songFinished(songPath: String) = post { NativeBridge.onSongFinished(songPath) }
    fun queueEnded() = post { NativeBridge.onQueueEnded() }
    fun playbackError(songPath: String, message: String) = post { NativeBridge.onPlaybackError(songPath, message) }

    fun playlistCreated(path: String) = post { NativeBridge.onPlaylistCreated(path) }
    fun playlistRenamed(path: String, newTitle: String) = post { NativeBridge.onPlaylistRenamed(path, newTitle) }
    fun playlistDeleted(path: String) = post { NativeBridge.onPlaylistDeleted(path) }
    fun songAddedToPlaylist(playlistPath: String, songPath: String) =
        post { NativeBridge.onSongAddedToPlaylist(playlistPath, songPath) }
    fun songRemovedFromPlaylist(playlistPath: String, songPath: String) =
        post { NativeBridge.onSongRemovedFromPlaylist(playlistPath, songPath) }
}
