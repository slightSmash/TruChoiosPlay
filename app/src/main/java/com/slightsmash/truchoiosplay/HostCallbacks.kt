package com.slightsmash.truchoiosplay

/**
 * C++ -> Kotlin commands (the C++ side `Host` interface, core/Host.h).
 * C++ may call these from any thread; MainViewModel runs them on the main thread.
 * Method names/signatures are looked up by name from C++: don't rename them
 * without changing truchoiosplay.cpp.
 */
interface HostCallbacks {
    /** `label` = text for the widget's second line ("" = hidden). */
    fun playSong(path: String, label: String)
    fun playQueue(paths: Array<String>, startIndex: Int, label: String)
    fun pause()
    fun resume()
    fun skipToNext()
    fun skipToPrevious()
    fun seekTo(positionMs: Long)
    fun showMessage(text: String)
    fun notifyPlaylistsChanged()
}
