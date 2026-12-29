package com.tobigoatai.ui.music

import androidx.compose.material3.Switch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import de.du.tobigoatai.tr
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

object MiniPlayerState {
    var hidden by mutableStateOf(false)
    var lastSongId: String? = null
}

@Composable
fun MiniMusicPlayerBody(
    viewModel: MusicViewModel,
    onOpenMusic: () -> Unit,
    onOpenSongSearch: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val currentSong = state.queue.getOrNull(state.queueIndex) ?: return

    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    val lyricsEnabled = androidx.compose.ui.platform.LocalContext.current
        .getSharedPreferences("settings_prefs", 0).getBoolean("lyrics_enabled", true)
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF171717))
    ) {
        AsyncImage(
            model = currentSong.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = 1.4f
                    scaleY = 1.4f
                }
                .blur(48.dp)
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.60f))
        )

        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                            contentDescription = tr("Play oder Pause"),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    IconButton(
                        onClick = viewModel::playPrevious,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Filled.SkipPrevious,
                            contentDescription = tr("Zurück"),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = viewModel::playNext,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Filled.SkipNext,
                            contentDescription = tr("Nächster Song"),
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
                                Color(0xFFB6F28B)
                            } else {
                                Color.White.copy(alpha = 0.8f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.toggleLike(currentSong) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        val isLiked = state.likedSongs.any {
                            it.id == currentSong.id
                        }
                        Icon(
                            if (isLiked) Icons.Filled.Favorite
                            else Icons.Filled.FavoriteBorder,
                            contentDescription = tr("Song liken"),
                            tint = if (isLiked) {
                                Color(0xFFFF7D99)
                            } else {
                                Color.White.copy(alpha = 0.8f)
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
                            contentDescription = tr("Zur Playlist hinzufügen"),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { showQueue = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            QueueIcons.List,
                            contentDescription = tr("Warteschlange"),
                            tint = if (state.sleepTimerEndsAt != null || state.sleepAfterSong) {
                                Color(0xFFB6F28B)
                            } else {
                                Color.White.copy(alpha = 0.8f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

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
                                    .border(
                                        1.dp,
                                        Color(0xFF454545),
                                        CircleShape
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .border(
                                        1.dp,
                                        Color(0xFF454545),
                                        CircleShape
                                    )
                            )
                            AsyncImage(
                                model = currentSong.thumbnail,
                                contentDescription = tr("Cover des laufenden Songs"),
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
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = 6.dp
                        )
                ) {
                    Text(
                        text = currentSong.title,
                        modifier = Modifier.clickable(enabled = lyricsEnabled) { showLyrics = true },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = currentSong.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    var isSeeking by remember { mutableStateOf(false) }
                    var seekValue by remember { mutableFloatStateOf(0f) }
                    val dur = state.durationMs.toFloat().coerceAtLeast(1f)
                    Slider(
                        value = if (isSeeking) seekValue
                        else state.positionMs.toFloat().coerceIn(0f, dur),
                        onValueChange = {
                            isSeeking = true
                            seekValue = it
                        },
                        onValueChangeFinished = {
                            viewModel.seekToFraction(seekValue / dur)
                            isSeeking = false
                        },
                        valueRange = 0f..dur,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White.copy(alpha = 0.9f),
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        )
                    )
                }
            }
        }
    }

    if (showLyrics) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showLyrics = false }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF171717))
            ) {
                Column {
                    Text(
                        text = currentSong.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)
                    )
                    Text(
                        text = currentSong.artist,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        LyricsPanel(
                            title = currentSong.title,
                            artist = currentSong.artist,
                            positionMs = state.positionMs,
                            durationMs = state.durationMs
                        )
                    }
                }
            }
        }
    }

    if (showQueue) {
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = (state.queueIndex - 2).coerceAtLeast(0)
        )
        val nowMs by produceState(System.currentTimeMillis()) {
            while (true) {
                value = System.currentTimeMillis()
                kotlinx.coroutines.delay(1000)
            }
        }
        val ends = state.sleepTimerEndsAt
        val timerLabel = when {
            state.sleepAfterSong -> "Sleep-Timer: nach diesem Song"
            ends != null -> "Sleep-Timer: noch " + (((ends - nowMs).coerceAtLeast(0L) / 60000L) + 1L) + " Min."
            else -> "Sleep-Timer aus"
        }
        AlertDialog(
            onDismissRequest = { showQueue = false },
            title = { Text(tr("Warteschlange")) },
            text = {
                Column {
                    Text(tr("Tempo: ") + state.playbackSpeed.toString().removeSuffix(".0") + "x", fontSize = 13.sp)
                    Row {
                        listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { spd ->
                            TextButton(
                                onClick = { viewModel.setPlaybackSpeed(spd) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text(
                                    spd.toString().removeSuffix(".0") + "x",
                                    fontWeight = if (state.playbackSpeed == spd) FontWeight.Bold else FontWeight.Normal,
                                    color = if (state.playbackSpeed == spd) Color(0xFF4CAF50) else LocalContentColor.current
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Stille überspringen"), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = state.skipSilence, onCheckedChange = { viewModel.setSkipSilence(it) })
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(timerLabel, fontSize = 13.sp)
                    Row {
                        listOf(15, 30, 45, 60).forEach { min ->
                            TextButton(
                                onClick = { viewModel.setSleepTimer(min) },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) { Text(tr("$min Min")) }
                        }
                    }
                    Row {
                        TextButton(
                            onClick = { viewModel.setSleepTimer(null, true) },
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) { Text(tr("Song-Ende")) }
                        if (state.sleepTimerEndsAt != null || state.sleepAfterSong) {
                            TextButton(
                                onClick = { viewModel.setSleepTimer(null) },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) { Text(tr("Timer aus")) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(state = listState, modifier = Modifier.heightIn(max = 220.dp)) {
                        itemsIndexed(state.queue) { i, s ->
                            val isCur = i == state.queueIndex
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.playQueueIndex(i) }
                                    .padding(vertical = 4.dp)
                            ) {
                                AsyncImage(
                                    model = s.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        s.title,
                                        fontSize = 14.sp,
                                        fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCur) Color(0xFF4CAF50) else LocalContentColor.current,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        s.artist,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isCur) {
                                    IconButton(
                                        onClick = { viewModel.removeFromQueue(i) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Entfernen",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueue = false }) { Text(tr("Schließen")) }
            }
        )
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = { Text(tr("Zur Playlist hinzufügen")) },
            text = {
                Column {
                    if (state.playlists.isEmpty()) {
                        Text(tr("Noch keine Playlists vorhanden."))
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
                    Text(tr("Schließen"))
                }
            }
        )
    }
}


@Composable
fun MiniMusicPlayer(
    viewModel: MusicViewModel,
    onOpenMusic: () -> Unit,
    onOpenSongSearch: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    if (state.queue.getOrNull(state.queueIndex) == null) return

    val scope = rememberCoroutineScope()
    val progress = remember {
        Animatable(if (MiniPlayerState.hidden) 1f else 0f)
    }
    val density = LocalDensity.current
    val rangePx = with(density) { 56.dp.toPx() }
    val handleHeightPx = with(density) { 14.dp.toPx() }

    fun settle() {
        val target = if (progress.value > 0.5f) 1f else 0f
        MiniPlayerState.hidden = target == 1f
        scope.launch { progress.animateTo(target, tween(220)) }
    }

    val dragModifier = {
        Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onVerticalDrag = { change, amount ->
                    change.consume()
                    scope.launch {
                        progress.snapTo(
                            (progress.value + amount / rangePx).coerceIn(0f, 1f)
                        )
                    }
                },
                onDragEnd = { settle() },
                onDragCancel = { settle() }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val full = placeable.height.toFloat()
                val h = (full + (handleHeightPx - full) * progress.value).roundToInt()
                layout(placeable.width, h) { placeable.place(0, 0) }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = 1f - progress.value }
                .then(dragModifier())
        ) {
            MiniMusicPlayerBody(viewModel, onOpenMusic, onOpenSongSearch)
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.5f)
                .height(14.dp)
                .then(dragModifier())
                .clickable {
                    val target = if (progress.value > 0.5f) 0f else 1f
                    MiniPlayerState.hidden = target == 1f
                    scope.launch { progress.animateTo(target, tween(220)) }
                }
        ) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.45f))
            )
        }
    }
}
