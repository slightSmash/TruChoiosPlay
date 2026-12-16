package com.slightsmash.truchoiosplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.slightsmash.truchoiosplay.MainViewModel
import com.slightsmash.truchoiosplay.PlaylistInfo
import java.io.File

// Section 0 = Playlists, section 1 = Files
@Composable
fun MainScreen(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }
    // C++ may have edited playlist files: reload whenever the Playlists tab is shown.
    LaunchedEffect(tab) { if (tab == 0) vm.reloadPlaylists() }

    BackHandler(enabled = tab == 0 && vm.openPlaylistPath != null) { vm.closePlaylist() }
    BackHandler(enabled = tab == 1 && vm.canBrowseUp) { vm.browseUp() }
    BackHandler(enabled = tab == 1 && vm.selected.isNotEmpty()) { vm.clearSelection() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                if (vm.hasMedia) PlayerBar(vm)
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0 },
                        icon = { Text("☰") }, label = { Text("Playlists") }
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1 },
                        icon = { Text("📁") }, label = { Text("Files") }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (tab == 0) PlaylistsSection(vm) else FilesSection(vm)
        }
    }
}

// ============================ Player bar ============================

@Composable
private fun PlayerBar(vm: MainViewModel) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val max = vm.durationMs.coerceAtLeast(1L).toFloat()
    val shown = (dragging ?: vm.positionMs.toFloat()).coerceIn(0f, max)

    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                vm.nowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall
            )
            if (vm.nowArtist.isNotEmpty()) {
                Text(
                    vm.nowArtist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(shown.toLong()), style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = shown,
                    onValueChange = { dragging = it },
                    onValueChangeFinished = {
                        dragging?.let { vm.seekTo(it.toLong()) }
                        dragging = null
                    },
                    valueRange = 0f..max,
                    enabled = vm.durationMs > 0,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text(formatTime(vm.durationMs), style = MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = { vm.previous() }) { Text("⏮") }
                TextButton(onClick = { vm.togglePlay() }) { Text(if (vm.playing) "⏸" else "▶") }
                TextButton(onClick = { vm.next() }) { Text("⏭") }
            }
        }
    }
}

// ============================ 1) Playlists ============================

@Composable
private fun PlaylistsSection(vm: MainViewModel) {
    val open = vm.openPlaylist
    if (open == null) PlaylistList(vm) else PlaylistDetail(vm, open)
}

@Composable
private fun PlaylistList(vm: MainViewModel) {
    var showCreate by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Button(onClick = { showCreate = true }, modifier = Modifier.padding(16.dp)) {
            Text("+ New playlist")
        }
        if (vm.playlists.isEmpty()) {
            CenterText("No playlists yet.")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(vm.playlists, key = { it.file.path }) { info ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.openPlaylist(info) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(info.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${info.tracks.size} songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        NameDialog(
            title = "New playlist", initial = "", confirmLabel = "Create",
            onConfirm = { vm.createPlaylist(it) },
            onDismiss = { showCreate = false }
        )
    }
}

@Composable
private fun PlaylistDetail(vm: MainViewModel, info: PlaylistInfo) {
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { vm.closePlaylist() }) { Text("←") }
            Text(
                info.title, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = { vm.playPlaylist(info) }) { Text("Play") }
            OutlinedButton(onClick = { showRename = true }) { Text("Rename") }
            OutlinedButton(onClick = { showDelete = true }) { Text("Delete") }
        }

        if (info.tracks.isEmpty()) {
            CenterText("Empty playlist. Add songs from the Files tab.")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(info.tracks, key = { i, path -> "$i-$path" }) { index, path ->
                    val file = File(path)
                    val exists = remember(path) { file.exists() }
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = exists) { vm.playPlaylist(info, path) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(file.nameWithoutExtension, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (exists) file.parent ?: "" else "File not found",
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { vm.moveInPlaylist(info, index, index - 1) },
                            enabled = index > 0
                        ) { Text("▲") }
                        TextButton(
                            onClick = { vm.moveInPlaylist(info, index, index + 1) },
                            enabled = index < info.tracks.lastIndex
                        ) { Text("▼") }
                        TextButton(onClick = { vm.removeFromPlaylist(info, path) }) { Text("✕") }
                    }
                }
            }
        }
    }

    if (showRename) {
        NameDialog(
            title = "Rename playlist", initial = info.title, confirmLabel = "Rename",
            onConfirm = { vm.renamePlaylist(info, it) },
            onDismiss = { showRename = false }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete \"${info.title}\"?") },
            text = { Text("This deletes the playlist file, not the songs.") },
            confirmButton = {
                TextButton(onClick = { vm.deletePlaylist(info); showDelete = false }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } }
        )
    }
}

// ============================ 2) File browsing ============================

@Composable
private fun FilesSection(vm: MainViewModel) {
    var addTarget by remember { mutableStateOf<String?>(null) }   // ONE song to add
    var showChooser by remember { mutableStateOf(false) }         // playlist chooser for the selection
    var showNewPlaylist by remember { mutableStateOf(false) }
    val selecting = vm.selected.isNotEmpty()

    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            // ---- selection bar ----
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { vm.clearSelection() }) { Text("✕") }
                Text("${vm.selected.size} selected", modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.selectAllInFolder() }) { Text("Select all") }
                Button(onClick = { showChooser = true }) { Text("Add to playlist") }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { vm.browseUp() }, enabled = vm.canBrowseUp) { Text("↑ Up") }
                Text(
                    vm.currentDir.path,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.playCurrentFolder() }) { Text("▶ Play folder") }
            }
            Text(
                "Tip: long-press a song to select several",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (vm.entries.isEmpty()) {
            CenterText("No folders or audio files here.")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(vm.entries, key = { it.file.path }) { entry ->
                    if (entry.isDir) {
                        FileRow(
                            title = "📁 ${entry.file.name}",
                            onClick = { vm.browseTo(entry.file) }      // you can browse while selecting
                        )
                    } else {
                        val path = entry.file.path
                        FileRow(
                            title = entry.file.nameWithoutExtension,
                            selected = if (selecting) path in vm.selected else null,
                            onClick = {
                                if (selecting) vm.toggleSelected(path) else vm.playFromFolder(entry.file)
                            },
                            onLongClick = { if (!selecting) vm.toggleSelected(path) }
                        ) {
                            if (!selecting) {
                                TextButton(onClick = { addTarget = path }) { Text("+ Playlist") }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- add ONE song ----
    addTarget?.let { songPath ->
        AlertDialog(
            onDismissRequest = { addTarget = null },
            title = { Text("Add to playlist") },
            text = {
                if (vm.playlists.isEmpty()) {
                    Text("No playlists yet. Create one in the Playlists tab.")
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        vm.playlists.forEach { info ->
                            TextButton(onClick = {
                                vm.addToPlaylist(info, songPath)
                                addTarget = null
                            }) { Text(info.title) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addTarget = null }) { Text("Close") } }
        )
    }

    // ---- add the whole SELECTION ----
    if (showChooser) {
        AlertDialog(
            onDismissRequest = { showChooser = false },
            title = { Text("Add ${vm.selected.size} songs to...") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { showChooser = false; showNewPlaylist = true }) {
                        Text("+ New playlist")
                    }
                    vm.playlists.forEach { info ->
                        TextButton(onClick = {
                            vm.addSelectedToPlaylist(info)
                            showChooser = false
                        }) { Text(info.title) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChooser = false }) { Text("Close") } }
        )
    }
    if (showNewPlaylist) {
        NameDialog(
            title = "New playlist", initial = "", confirmLabel = "Create",
            onConfirm = { vm.createPlaylistWithSelected(it) },
            onDismiss = { showNewPlaylist = false }
        )
    }
}

// ============================ shared pieces ============================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    title: String,
    onClick: () -> Unit,
    selected: Boolean? = null,                 // null = no checkbox (not selecting)
    onLongClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected != null) {
            Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
        }
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                singleLine = true, label = { Text("Name") }
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text); onDismiss() }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CenterText(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
