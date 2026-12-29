package com.tobigoatai.ui.music
import de.du.tobigoatai.lc
import de.du.tobigoatai.fg
import de.du.tobigoatai.inv

import de.du.tobigoatai.tr
import de.du.tobigoatai.AppLang
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(viewModel: MusicViewModel = viewModel(), searchOnly: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
if (searchOnly) { ModernSearchTab(state, viewModel); return }
    var tab by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Suche", "Bibliothek", "Playlists").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }

        when (tab) {
            0 -> ModernSearchTab(state, viewModel)
            1 -> LibraryTab(state, viewModel)
            2 -> PlaylistsTab(state, viewModel)
        }
    }
}

@Composable
fun SearchTab(state: MusicUiState, viewModel: MusicViewModel) {
    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                label = { Text(tr("Song oder Künstler suchen")) },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            IconButton(onClick = viewModel::search) {
                Icon(Icons.Default.Search, contentDescription = tr("Suchen"))
            }
        }

        Spacer(Modifier.height(8.dp))

        FilterChip(
            selected = state.onlyDownloadable,
            onClick = viewModel::toggleOnlyDownloadable,
            label = { Text(tr("Nur herunterladbare Songs")) }
        )

        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val noneSelected = !state.videoOnly && !state.musicOnly
            FilterChip(
                selected = noneSelected,
                onClick = { viewModel.setSearchFilter("all") },
                label = { Text(tr("Alle")) }
            )
            FilterChip(
                selected = state.musicOnly,
                onClick = { viewModel.setSearchFilter("songs") },
                label = { Text(tr("Songs")) }
            )
            FilterChip(
                selected = state.videoOnly,
                onClick = { viewModel.setSearchFilter("videos") },
                label = { Text(tr("Videos")) }
            )
        }

        Spacer(Modifier.height(8.dp))

        if (state.isSearching) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        LazyColumn(modifier = Modifier.fillMaxSize().weight(1f)) {
            items(state.results) { song ->
                val isCurrent = state.currentPlayingId == song.id

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.play(song) }.padding(vertical = 8.dp)
                ) {
                    AsyncImage(
                        model = song.thumbnail,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp).padding(end = 8.dp)
                    )

                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.bodyLarge)
                        Text(song.artist, style = MaterialTheme.typography.bodySmall)
                        Text(song.source, style = MaterialTheme.typography.labelSmall)
                    }

                    IconButton(
                        onClick = { viewModel.download(song) },
                        enabled = true
                    ) {
                        if (state.isDownloadingId == song.id) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                if (song.id in state.downloadedIds) {
                                    Icons.Default.Check
                                } else {
                                    Icons.Default.Download
                                },
                                contentDescription = "Download"
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.toggleLike(song) }) {
                        Icon(
                            if (song.id in state.likedSongs.map { it.id }) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like"
                        )
                    }

                    IconButton(onClick = {
                        if (isCurrent) viewModel.togglePlayPause() else viewModel.play(song)
                    }) {
                        Icon(
                            if (isCurrent && state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play"
                        )
                    }
                }
            }
        }

        if (state.currentPlayingId != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = state.positionMs.toFloat(),
                    onValueChange = {
                        viewModel.seekToFraction(it / state.durationMs.toFloat().coerceAtLeast(1f))
                    },
                    valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatTime(state.positionMs))
                    Text(formatTime(state.durationMs))
                }
            }
        }

        if (state.queue.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
            ) {
                Button(onClick = viewModel::playPrevious) { Text("◀") }
                Button(onClick = viewModel::togglePlayPause) {
                    Text(if (state.isPlaying) "⏸" else "▶")
                }
                Button(onClick = viewModel::playNext) { Text("▶▶") }
                Button(onClick = viewModel::toggleShuffle) {
                    Text(if (state.shuffle) "🔀 AN" else "🔀 AUS")
                }
            }
        }
    }
}

@Composable
fun LibraryTab(state: MusicUiState, viewModel: MusicViewModel) {
    var selectedLibraryTab by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f)
            ) {
                LibraryTabButton(
                    label = tr("Gelikte Songs"),
                    selected = selectedLibraryTab == 0,
                    onClick = { selectedLibraryTab = 0 }
                )
            }

            Box(
                modifier = Modifier.weight(1f)
            ) {
                LibraryTabButton(
                    label = tr("Heruntergeladene Songs"),
                    selected = selectedLibraryTab == 1,
                    onClick = { selectedLibraryTab = 1 }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val songs = if (selectedLibraryTab == 0) {
                state.likedSongs
            } else {
                state.downloadedSongs
            }

            if (songs.isEmpty()) {
                item {
                    Text(
                        text = if (selectedLibraryTab == 0) {
                            "Noch keine gelikten Songs."
                        } else {
                            "Noch keine heruntergeladenen Songs."
                        },
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            items(songs) { song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    VinylCover(
                        model = song.thumbnail,
                        modifier = Modifier.padding(end = 8.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = song.title,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )

                        Text(
                            text = song.artist,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                            fontSize = 12.sp
                        )
                    }

                    IconButton(
                        onClick = {
                            if (selectedLibraryTab == 0) {
                                viewModel.playSaved(song)
                            } else {
                                viewModel.playDownloaded(song)
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Play",
                            tint = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)
                else androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f)
            )
            .border(
                width = 1.dp,
                color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                else androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onBackground else androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@Composable
fun PlaylistsTab(state: MusicUiState, viewModel: MusicViewModel) {
    var newPlaylist by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<String?>(null) }
    val names = state.playlists.keys.toList()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = newPlaylist,
                onValueChange = { newPlaylist = it },
                placeholder = { Text(tr("Neue Playlist")) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            Spacer(Modifier.width(8.dp))

            Button(
                onClick = {
                    if (newPlaylist.isNotBlank()) {
                        viewModel.createPlaylist(newPlaylist.trim())
                        newPlaylist = ""
                    }
                },
                enabled = newPlaylist.isNotBlank(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.height(56.dp)
            ) {
                Icon(androidx.compose.material.icons.Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(tr("Erstellen"))
            }
        }

        Spacer(Modifier.height(16.dp))

        if (names.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    tr("Noch keine Playlists.\nErstelle oben deine erste."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(names) { name ->
                    val count = state.playlists[name]?.size ?: 0
                    androidx.compose.material3.Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { de.du.tobigoatai.PlaylistViewerState.open(name, state.playlists[name] ?: emptyList()) },
                        shape = MaterialTheme.shapes.medium,
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        ) {
                            val thumbs = (state.playlists[name] ?: emptyList()).takeLast(4)
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumbs.isEmpty()) {
                                    Icon(
                                        androidx.compose.material.icons.Icons.Default.PlayArrow,
                                        contentDescription = null
                                    )
                                } else {
                                    Column {
                                        val rows = thumbs.chunked(2)
                                        rows.forEach { rowItems ->
                                            Row {
                                                rowItems.forEach { sg ->
                                                    AsyncImage(
                                                        model = sg.thumbnail,
                                                        contentDescription = null,
                                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                                if (rowItems.size < 2) Spacer(Modifier.size(28.dp))
                                            }
                                        }
                                        if (rows.size < 2) {
                                            Row {
                                                Spacer(Modifier.size(28.dp))
                                                Spacer(Modifier.size(28.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1
                                )
                                Text(
                                    if (count == 1) "1 Song" else "$count Songs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            androidx.compose.material3.IconButton(onClick = { toDelete = name }) {
                                Icon(
                                    androidx.compose.material.icons.Icons.Default.Delete,
                                    contentDescription = tr("Playlist löschen")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val pending = toDelete
    if (pending != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr("Playlist löschen?")) },
            text = { Text(if (AppLang.code == "en") "\"$pending\" will be deleted." else "\"$pending\" wird gelöscht.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.deletePlaylist(pending)
                    toDelete = null
                }) { Text(tr("Löschen")) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { toDelete = null }) { Text(tr("Abbrechen")) }
            }
        )
    }
}

fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return "%d:%02d".format(minutes, seconds)
}


@Composable
fun VinylCover(
    model: Any?,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 44.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(lc(0xFF141414)),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize(0.74f)
                .clip(androidx.compose.foundation.shape.CircleShape)
        )
        Box(
            modifier = Modifier
                .size(size * 0.12f)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(lc(0xFF2A2A2A))
        )
    }
}
