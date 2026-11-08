package com.tobigoatai.ui.music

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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(viewModel: MusicViewModel = viewModel(), searchOnly: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
if (searchOnly) { SearchTab(state, viewModel); return }
    var tab by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Suche", "Bibliothek", "Playlists").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }

        when (tab) {
            0 -> SearchTab(state, viewModel)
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
                label = { Text("Song oder Künstler suchen") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            IconButton(onClick = viewModel::search) {
                Icon(Icons.Default.Search, contentDescription = "Suchen")
            }
        }

        Spacer(Modifier.height(8.dp))

        FilterChip(
            selected = state.onlyDownloadable,
            onClick = viewModel::toggleOnlyDownloadable,
            label = { Text("Nur herunterladbare Songs") }
        )

        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.videoOnly,
                onClick = viewModel::toggleVideoOnly,
                label = { Text("Videos") }
            )
            FilterChip(
                selected = state.musicOnly,
                onClick = viewModel::toggleMusicOnly,
                label = { Text("Musik") }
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
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Gelikte Songs", style = MaterialTheme.typography.titleMedium)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(state.likedSongs) { song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    AsyncImage(
                        model = song.thumbnail,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp).padding(end = 8.dp)
                    )

                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.bodyLarge)
                        Text(song.artist, style = MaterialTheme.typography.bodySmall)
                    }

                    IconButton(onClick = { viewModel.playSaved(song) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Text("Heruntergeladene Songs", style = MaterialTheme.typography.titleMedium)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(state.downloadedSongs) { song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    AsyncImage(
                        model = song.thumbnail,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp).padding(end = 8.dp)
                    )

                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.bodyLarge)
                        Text(song.artist, style = MaterialTheme.typography.bodySmall)
                    }

                    IconButton(onClick = { viewModel.playDownloaded(song) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistsTab(state: MusicUiState, viewModel: MusicViewModel) {
    var newPlaylist by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = newPlaylist,
                onValueChange = { newPlaylist = it },
                label = { Text("Neue Playlist") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )

            Button(onClick = {
                viewModel.createPlaylist(newPlaylist)
                newPlaylist = ""
            }) {
                Text("Erstellen")
            }
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.playlists.keys.toList()) { name ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${state.playlists[name]?.size ?: 0} Songs",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(onClick = { viewModel.deletePlaylist(name) }) {
                        Text("Löschen")
                    }
                }
            }
        }
    }
}

fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return "%d:%02d".format(minutes, seconds)
}
