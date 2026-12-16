package com.slightsmash.truchoiosplay

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.io.File

data class BrowserEntry(val file: File, val isDir: Boolean)

object FileBrowser {
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "oga", "opus", "amr")

    fun isAudio(file: File): Boolean =
        file.isFile && file.extension.lowercase() in AUDIO_EXTENSIONS

    /** Folders first, then audio files; hidden entries and other file types are skipped. */
    fun list(dir: File): List<BrowserEntry> {
        val children = dir.listFiles() ?: return emptyList()
        return children
            .filter { !it.name.startsWith(".") && (it.isDirectory || isAudio(it)) }
            .map { BrowserEntry(it, it.isDirectory) }
            .sortedWith(compareBy<BrowserEntry>({ !it.isDir }, { it.file.name.lowercase() }))
    }
}

/** The media id of every queue item is the file path (so events carry plain paths). */
fun pathToMediaItem(path: String): MediaItem {
    val file = File(path)
    val uri = Uri.fromFile(file)
    return MediaItem.Builder()
        .setMediaId(path)
        .setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(file.nameWithoutExtension).build())
        .build()
}
