package com.tobigoatai.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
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
    var recordAngle by remember(currentSong.id) { mutableStateOf(0f) }

    LaunchedEffect(currentSong.id, state.isPlaying) {
        if (state.isPlaying) {
            var previousFrame = withFrameNanos { it }
            while (true) {
                val frame = withFrameNanos { it }
                val seconds = (frame - previousFrame) / 1_000_000_000f
                recordAngle = (recordAngle + seconds * 30f) % 360f
                previousFrame = frame
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable { onOpenMusic() }
        ) {
            IconButton(onClick = viewModel::togglePlayPause) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause
                    else Icons.Filled.PlayArrow,
                    contentDescription = "Play oder Pause"
                )
            }

            IconButton(onClick = viewModel::playPrevious) {
                Icon(
                    Icons.Filled.SkipPrevious,
                    contentDescription = "Zurück"
                )
            }

            IconButton(onClick = viewModel::playNext) {
                Icon(
                    Icons.Filled.SkipNext,
                    contentDescription = "Nächster Song"
                )
            }

            IconButton(onClick = viewModel::toggleShuffle) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (state.shuffle) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            IconButton(onClick = { viewModel.toggleLike(currentSong) }) {
                val isLiked = state.likedSongs.any {
                    it.id == currentSong.id
                }
                Icon(
                    if (isLiked) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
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
                    Icons.Filled.Add,
                    contentDescription = "Zur Playlist hinzufügen"
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onOpenMusic() }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer { rotationZ = recordAngle }
                        .clip(CircleShape)
                        .background(Color(0xFF171717))
                        .border(1.dp, Color.DarkGray, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .border(1.dp, Color(0xFF454545), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .border(1.dp, Color(0xFF454545), CircleShape)
                    )
                    AsyncImage(
                        model = currentSong.thumbnail,
                        contentDescription = "Cover des laufenden Songs",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(25.dp)
                            .clip(CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .border(1.dp, Color.LightGray, CircleShape)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = currentSong.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentSong.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Slider(
                value = state.positionMs.toFloat().coerceIn(
                    0f,
                    state.durationMs.toFloat().coerceAtLeast(1f)
                ),
                onValueChange = {
                    viewModel.seekToFraction(
                        it / state.durationMs.toFloat().coerceAtLeast(1f)
                    )
                },
                valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f),
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary.copy(
                        alpha = 0.8f
                    ),
                    activeTrackColor = MaterialTheme.colorScheme.primary.copy(
                        alpha = 0.22f
                    ),
                    inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(
                        alpha = 0.06f
                    )
                )
            )
        }
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = { Text("Zur Playlist hinzufügen") },
            text = {
                Column {
                    if (state.playlists.isEmpty()) {
                        Text("Noch keine Playlists vorhanden.")
                    }
                    state.playlists.forEach { (playlistName, songs) ->
                        val alreadyAdded = songs.any {
                            it.id == currentSong.id
                        }
                        TextButton(
                            onClick = {
                                if (!alreadyAdded) {
                                    viewModel.addToPlaylist(
                                        playlistName,
                                        currentSong
                                    )
                                }
                                showPlaylistPicker = false
                            }
                        ) {
                            Text(playlistName)
                            Icon(
                                if (alreadyAdded) Icons.Filled.Check
                                else Icons.Filled.Add,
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
