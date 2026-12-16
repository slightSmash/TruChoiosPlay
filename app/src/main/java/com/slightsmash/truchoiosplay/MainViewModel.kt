package com.slightsmash.truchoiosplay

import android.app.Application
import android.content.ComponentName
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Glue between the UI, the player (Media3) and C++.
 *  - every user action / player change is reported to C++ through NativeEvents
 *  - C++ can order things (play, pause, ...) through [host]
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    /** Folder shared with C++: playlist files (*.xspf) live here. */
    val playlistsDir: File = File(app.filesDir, "playlists").apply { mkdirs() }
    val storageRoot: File = Environment.getExternalStorageDirectory()

    // ---------------- state shown by the UI ----------------
    var playlists by mutableStateOf<List<PlaylistInfo>>(emptyList()); private set
    var openPlaylistPath by mutableStateOf<String?>(null); private set
    var currentDir by mutableStateOf(storageRoot); private set
    var entries by mutableStateOf<List<BrowserEntry>>(emptyList()); private set

    var hasMedia by mutableStateOf(false); private set
    var nowTitle by mutableStateOf(""); private set
    var nowArtist by mutableStateOf(""); private set
    var playing by mutableStateOf(false); private set
    var positionMs by mutableStateOf(0L); private set
    var durationMs by mutableStateOf(0L); private set
    var message by mutableStateOf<String?>(null); private set

    val openPlaylist: PlaylistInfo?
        get() = playlists.firstOrNull { it.file.path == openPlaylistPath }
    val canBrowseUp: Boolean
        get() = currentDir.path != storageRoot.path && currentDir.parentFile != null

    // ---------------- player connection ----------------
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var currentPath: String? = null
    private var cleared = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val previous = currentPath
            currentPath = mediaItem?.mediaId
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && previous != null) {
                NativeEvents.songFinished(previous)
            }
            currentPath?.let { NativeEvents.songStarted(it) }
            syncNowPlaying()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                currentPath?.let { NativeEvents.songFinished(it) }
                NativeEvents.queueEnded()
            }
            syncNowPlaying()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                if (playWhenReady) NativeEvents.playPressed(currentPath ?: "")
                else NativeEvents.pausePressed(currentPath ?: "")
            }
            syncNowPlaying()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) { syncNowPlaying() }
        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) { syncNowPlaying() }

        override fun onPlayerError(error: PlaybackException) {
            NativeEvents.playbackError(currentPath ?: "", error.message ?: "playback error")
            message = "Can't play this file"
        }
    }

    // ---------------- C++ -> Kotlin commands ----------------
    private val host = object : HostCallbacks {
        override fun playSong(path: String, label: String) { onMain { playPaths(listOf(path), 0, label) } }
        override fun playQueue(paths: Array<String>, startIndex: Int, label: String) {
            onMain { playPaths(paths.toList(), startIndex, label) }
        }
        override fun pause() { onMain { controller?.pause() } }
        override fun resume() { onMain { controller?.play() } }
        override fun skipToNext() { onMain { controller?.seekToNextMediaItem() } }
        override fun skipToPrevious() { onMain { controller?.seekToPreviousMediaItem() } }
        override fun seekTo(positionMs: Long) { onMain { controller?.seekTo(positionMs) } }
        override fun showMessage(text: String) { onMain { message = text } }
        override fun notifyPlaylistsChanged() { onMain { reloadPlaylists() } }
    }

    private fun onMain(block: () -> Unit) {
        mainHandler.post { if (!cleared) block() }
    }

    init {
        NativeEvents.start(playlistsDir.absolutePath, host)
        connectPlayer()
        reloadPlaylists()
        startPositionUpdates()
    }

    private fun connectPlayer() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                controller = future.get().also { it.addListener(playerListener) }
                syncNowPlaying()
            } catch (e: Exception) {
                message = "Couldn't start the player"
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private fun syncNowPlaying() {
        val c = controller ?: return
        val path = currentPath
        hasMedia = c.mediaItemCount > 0 && path != null
        val md = c.mediaMetadata
        nowTitle = md.title?.toString() ?: path?.let { File(it).nameWithoutExtension } ?: ""
        nowArtist = md.artist?.toString() ?: ""
        playing = c.isPlaying
    }

    private fun startPositionUpdates() {
        viewModelScope.launch {
            while (true) {
                delay(500)
                val c = controller
                if (c != null && c.mediaItemCount > 0) {
                    positionMs = c.currentPosition.coerceAtLeast(0L)
                    val d = c.duration
                    durationMs = if (d == C.TIME_UNSET) 0L else d.coerceAtLeast(0L)
                }
            }
        }
    }

    // ---------------- playback ----------------
    private fun playPaths(paths: List<String>, startIndex: Int, queueLabel: String = "") {
        if (paths.isEmpty()) return
        val c = controller
        if (c == null) {
            message = "Player is still starting, try again"
            return
        }
        // The widget shows where this queue comes from ("Playlist: ..." / "Folder: ...").
        WidgetPrefs.savePlaylistLabel(getApplication<Application>(), queueLabel)
        c.setMediaItems(paths.map { pathToMediaItem(it) }, startIndex.coerceIn(0, paths.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun togglePlay() {                      // events come from playerListener
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() {
        NativeEvents.nextPressed(currentPath ?: "")
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        NativeEvents.previousPressed(currentPath ?: "")
        controller?.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        this.positionMs = positionMs
        NativeEvents.seekChanged(currentPath ?: "", positionMs, durationMs)
    }

    // ---------------- file browsing ----------------
    fun openStorage() = browseTo(currentDir)

    fun browseTo(dir: File) {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { FileBrowser.list(dir) }
            currentDir = dir
            entries = list
            NativeEvents.folderOpened(dir.path)
        }
    }

    fun browseUp() {
        if (canBrowseUp) currentDir.parentFile?.let { browseTo(it) }
    }

    fun playFromFolder(file: File) {
        val files = entries.filter { !it.isDir }.map { it.file.path }
        if (files.isEmpty()) return
        val index = files.indexOf(file.path).coerceAtLeast(0)
        NativeEvents.songPicked(files[index], currentDir.path)
        val folderName = if (currentDir.path == storageRoot.path) "Internal storage" else currentDir.name
        playPaths(files, index, "Folder: $folderName")
    }

    fun playCurrentFolder() {
        val first = entries.firstOrNull { !it.isDir } ?: run {
            message = "No audio files in this folder"
            return
        }
        playFromFolder(first.file)
    }

    // ---------------- multi-select in the Files tab ----------------
    /** Songs ticked by the user (in the order they were picked). Empty = not selecting. */
    var selected by mutableStateOf<List<String>>(emptyList()); private set

    fun toggleSelected(path: String) {
        selected = if (path in selected) selected - path else selected + path
    }

    fun selectAllInFolder() {
        val all = entries.filter { !it.isDir }.map { it.file.path }
        selected = selected + all.filter { it !in selected }
    }

    fun clearSelection() { selected = emptyList() }

    /** Adds every selected song to [info] with ONE file write. */
    fun addSelectedToPlaylist(info: PlaylistInfo) {
        val picks = selected
        if (picks.isEmpty()) return
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                val fresh = XspfPlaylists.read(info.file) ?: return@withContext null
                val newOnes = picks.filter { it !in fresh.tracks }
                if (newOnes.isNotEmpty() &&
                    !XspfPlaylists.write(info.file, fresh.title, fresh.tracks + newOnes)
                ) return@withContext null
                newOnes
            }
            if (added == null) {
                message = "Couldn't add songs to ${info.title}"
            } else {
                val skipped = picks.size - added.size
                message = "Added ${added.size} song(s) to ${info.title}" +
                    if (skipped > 0) " ($skipped already there)" else ""
                added.forEach { NativeEvents.songAddedToPlaylist(info.file.path, it) }
                clearSelection()
            }
            reloadPlaylistsNow()
        }
    }

    /** Creates a new playlist that already contains the selected songs. */
    fun createPlaylistWithSelected(title: String) {
        val picks = selected
        viewModelScope.launch {
            val t = title.trim()
            if (t.isEmpty()) {
                message = "Playlist name can't be empty"
                return@launch
            }
            val file = withContext(Dispatchers.IO) {
                val f = XspfPlaylists.create(playlistsDir, t) ?: return@withContext null
                if (picks.isNotEmpty() && !XspfPlaylists.write(f, t, picks)) {
                    f.delete()
                    null
                } else f
            }
            if (file == null) {
                message = "Couldn't create the playlist"
            } else {
                NativeEvents.playlistCreated(file.path)
                picks.forEach { NativeEvents.songAddedToPlaylist(file.path, it) }
                message = "Created \"$t\" with ${picks.size} song(s)"
                clearSelection()
            }
            reloadPlaylistsNow()
        }
    }

    // ---------------- playlists (XSPF files in the shared folder) ----------------
    fun reloadPlaylists() {
        viewModelScope.launch { reloadPlaylistsNow() }
    }

    private suspend fun reloadPlaylistsNow() {
        playlists = withContext(Dispatchers.IO) { XspfPlaylists.list(playlistsDir) }
    }

    fun createPlaylist(title: String) {
        viewModelScope.launch {
            val t = title.trim()
            if (t.isEmpty()) {
                message = "Playlist name can't be empty"
                return@launch
            }
            val file = withContext(Dispatchers.IO) { XspfPlaylists.create(playlistsDir, t) }
            if (file == null) message = "Couldn't create the playlist"
            else NativeEvents.playlistCreated(file.path)
            reloadPlaylistsNow()
        }
    }

    fun openPlaylist(info: PlaylistInfo) {
        openPlaylistPath = info.file.path
        NativeEvents.playlistOpened(info.file.path)
    }

    fun closePlaylist() { openPlaylistPath = null }

    fun deletePlaylist(info: PlaylistInfo) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { info.file.delete() }
            if (ok) {
                if (openPlaylistPath == info.file.path) closePlaylist()
                NativeEvents.playlistDeleted(info.file.path)
            } else {
                message = "Couldn't delete the playlist"
            }
            reloadPlaylistsNow()
        }
    }

    fun renamePlaylist(info: PlaylistInfo, newTitle: String) {
        viewModelScope.launch {
            val t = newTitle.trim()
            if (t.isEmpty()) {
                message = "Playlist name can't be empty"
                return@launch
            }
            val ok = withContext(Dispatchers.IO) {
                val fresh = XspfPlaylists.read(info.file) ?: return@withContext false
                XspfPlaylists.write(info.file, t, fresh.tracks)
            }
            if (ok) NativeEvents.playlistRenamed(info.file.path, t) else message = "Couldn't rename"
            reloadPlaylistsNow()
        }
    }

    fun addToPlaylist(info: PlaylistInfo, songPath: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val fresh = XspfPlaylists.read(info.file) ?: return@withContext false
                if (songPath in fresh.tracks) return@withContext false
                XspfPlaylists.write(info.file, fresh.title, fresh.tracks + songPath)
            }
            message = if (ok) "Added to ${info.title}" else "Already in ${info.title} (or couldn't add)"
            if (ok) NativeEvents.songAddedToPlaylist(info.file.path, songPath)
            reloadPlaylistsNow()
        }
    }

    fun removeFromPlaylist(info: PlaylistInfo, songPath: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val fresh = XspfPlaylists.read(info.file) ?: return@withContext false
                if (songPath !in fresh.tracks) return@withContext false
                XspfPlaylists.write(info.file, fresh.title, fresh.tracks - songPath)
            }
            if (ok) NativeEvents.songRemovedFromPlaylist(info.file.path, songPath)
            reloadPlaylistsNow()
        }
    }

    fun moveInPlaylist(info: PlaylistInfo, from: Int, to: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val fresh = XspfPlaylists.read(info.file) ?: return@withContext
                if (from !in fresh.tracks.indices || to !in fresh.tracks.indices) return@withContext
                val list = fresh.tracks.toMutableList()
                list.add(to, list.removeAt(from))
                XspfPlaylists.write(info.file, fresh.title, list)
            }
            reloadPlaylistsNow()
        }
    }

    fun playPlaylist(info: PlaylistInfo, startPath: String? = null) {
        viewModelScope.launch {
            val paths = withContext(Dispatchers.IO) {
                (XspfPlaylists.read(info.file)?.tracks ?: info.tracks).filter { File(it).exists() }
            }
            if (paths.isEmpty()) {
                message = "No playable files in this playlist"
                return@launch
            }
            val index = if (startPath == null) 0 else paths.indexOf(startPath).coerceAtLeast(0)
            NativeEvents.songPicked(paths[index], info.file.path)
            playPaths(paths, index, "Playlist: ${info.title}")
        }
    }

    fun clearMessage() { message = null }

    override fun onCleared() {
        cleared = true
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onCleared()
    }
}
