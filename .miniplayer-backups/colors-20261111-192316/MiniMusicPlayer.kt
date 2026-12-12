package com.tobigoatai.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp)
                .clickable { onOpenMusic() }
        ) {
            IconButton(
                onClick = viewModel::togglePlayPause,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause
                    else Icons.Filled.PlayArrow,
                    contentDescription = "Play oder Pause",
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = viewModel::playPrevious,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Filled.SkipPrevious,
                    contentDescription = "Zurück",
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = viewModel::playNext,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Filled.SkipNext,
                    contentDescription = "Nächster Song",
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = viewModel::toggleShuffle,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (state.shuffle) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = { viewModel.toggleLike(currentSong) },
                modifier = Modifier.size(36.dp)
            ) {
                val isLiked = state.likedSongs.any { it.id == currentSong.id }
                Icon(
                    if (isLiked) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = "Song liken",
                    tint = if (isLiked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = { showPlaylistPicker = true },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "Zur Playlist hinzufügen",
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clickable { onOpenMusic() }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .graphicsLayer { rotationZ = recordAngle }
                        .clip(CircleShape)
                        .background(Color(0xFF171717))
                        .border(1.dp, Color.DarkGray, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .border(1.dp, Color(0xFF454545), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(1.dp, Color(0xFF454545), CircleShape)
                    )
                    AsyncImage(
                        model = currentSong.thumbnail,
                        contentDescription = "Cover des laufenden Songs",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .border(1.dp, Color.LightGray, CircleShape)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
        ) {
            Text(
                text = currentSong.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = currentSong.artist,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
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
                        val alreadyAdded = songs.any { it.id == currentSong.id }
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
