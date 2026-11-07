package com.tobigoatai.ui.music

import androidx.compose.foundation.layout.*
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
fun MusicScreen(viewModel: MusicViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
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
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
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
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    AsyncImage(
                        model = song.thumbnail,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp).padding(end = 8.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            song.artists.joinToString(", ") { it.name },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(onClick = { viewModel.toggleLike(song) }) {
                        Icon(
                            if (song.id in state.likedIds) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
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
                    IconButton(onClick = { viewModel.download(song) }) {
                        Icon(Icons.Default.Download, contentDescription = "Download")
                    }
                }
            }
        }

        if (state.queue.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = viewModel::playPrevious) { Text("◀") }
                Button(onClick = viewModel::togglePlayPause) {
                    Text(if (state.isPlaying) "⏸" else "▶")
                }
                Button(onClick = viewModel::playNext) { Text("▶▶") }
            }
        }
    }
}

@Composable
fun LibraryTab(state: MusicUiState, viewModel: MusicViewModel) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Gelikte Songs", style = MaterialTheme.typography.titleMedium)
        LazyColumn(modifier = Modifier.fillMaxSize().weight(1f)) {
            items(state.likedIds.toList()) { id ->
                Text("• $id", modifier = Modifier.padding(vertical = 4.dp))
            }
        }
        Text("Downloads landen in: Musik/TobiGOATai/", style = MaterialTheme.typography.bodySmall)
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
                        Text("${state.playlists[name]?.size ?: 0} Songs", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { viewModel.deletePlaylist(name) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Löschen")
                    }
                }
            }
        }
    }
}
