package com.slightsmash.truchoiosplay

/**
 * Kotlin -> C++ : one `external fun` per hook in core/MusicApp.h.
 * Each one must match a function named Java_com_slightsmash_truchoiosplay_NativeBridge_<name>
 * in truchoiosplay.cpp. Don't call these directly from UI code: use NativeEvents
 * (it runs them on a background thread so C++ can never freeze the UI).
 */
object NativeBridge {
    init {
        System.loadLibrary("truchoiosplay")   // must match project(...) in CMakeLists.txt
    }

    external fun initialize(playlistsDir: String, host: HostCallbacks)

    external fun onAppStarted()

    external fun onSongPicked(songPath: String, source: String)
    external fun onFolderOpened(folderPath: String)
    external fun onPlaylistOpened(playlistFilePath: String)

    external fun onPlayPressed(currentSongPath: String)
    external fun onPausePressed(currentSongPath: String)
    external fun onNextPressed(currentSongPath: String)
    external fun onPreviousPressed(currentSongPath: String)
    external fun onSeekChanged(songPath: String, positionMs: Long, durationMs: Long)

    external fun onSongStarted(songPath: String)
    external fun onSongFinished(songPath: String)
    external fun onQueueEnded()
    external fun onPlaybackError(songPath: String, message: String)

    external fun onPlaylistCreated(playlistFilePath: String)
    external fun onPlaylistRenamed(playlistFilePath: String, newTitle: String)
    external fun onPlaylistDeleted(playlistFilePath: String)
    external fun onSongAddedToPlaylist(playlistFilePath: String, songPath: String)
    external fun onSongRemovedFromPlaylist(playlistFilePath: String, songPath: String)
}
