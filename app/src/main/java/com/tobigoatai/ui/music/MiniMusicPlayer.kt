package com.tobigoatai.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun MiniMusicPlayer(
    viewModel: MusicViewModel,
    onOpenMusic: () -> Unit,
    onOpenSongSearch: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val currentSong = state.queue.getOrNull(state.queueIndex) ?: return
    var showPlaylistPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable { onOpenMusic() }
                .padding(horizontal = 4.dp)
        ) {
            IconButton(onClick = viewModel::togglePlayPause) {
                Icon(
                    imageVector = if (state.isPlaying) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    contentDescription = "Play oder Pause"
                )
            }

            IconButton(onClick = viewModel::playPrevious) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = "Zurück"
                )
            }

            IconButton(onClick = viewModel::playNext) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = "Vorspulen"
                )
            }

            IconButton(onClick = viewModel::toggleShuffle) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (state.shuffle) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp, end = 8.dp)
            ) {
                Text(
                    text = currentSong.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = currentSong.artist,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = { viewModel.toggleLike(currentSong) }) {
                val isLiked = state.likedSongs.any { it.id == currentSong.id }

                Icon(
                    imageVector = if (isLiked) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Filled.FavoriteBorder
                    },
                    contentDescription = "Song liken",
                    tint = if (isLiked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            IconButton(onClick = { showPlaylistPicker = true }) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Zur Playlist hinzufügen"
                )
            }

            IconButton(onClick = onOpenSongSearch) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Songs suchen"
                )
            }
        }

        Slider(
            value = state.positionMs.toFloat(),
            onValueChange = {
                viewModel.seekToFraction(
                    it / state.durationMs.toFloat().coerceAtLeast(1f)
                )
            },
            valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            colors = SliderDefaults.colors(
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = {
                Text("Zur Playlist hinzufügen")
            },
            text = {
                Column {
                    if (state.playlists.isEmpty()) {
                        Text("Noch keine Playlists vorhanden.")
                    }

                    state.playlists.forEach { (playlistName, songs) ->
                        val alreadyAdded = songs.any { it.id == currentSong.id }

                        TextButton(
                            onClick = {
                                if (!alreadyAdded) {
                                    viewModel.addToPlaylist(playlistName, currentSong)
                                }

                                showPlaylistPicker = false
                            }
                        ) {
                            Text(playlistName)

                            Icon(
                                imageVector = if (alreadyAdded) {
                                    Icons.Filled.Check
                                } else {
                                    Icons.Filled.Add
                                },
                                contentDescription = if (alreadyAdded) {
                                    "Bereits hinzugefügt"
                                } else {
                                    "Hinzufügen"
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text("Schließen")
                }
            }
        )
    }
}
