package com.tobigoatai.ui.music

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import coil.compose.AsyncImage

private val Ink = Color(0xFFF2F2F2)
private val Paper = Color(0xFF000000)
private val Ash = Color(0xFF8F8F8F)
private val Line = Color(0xFF2A2A2A)
private val Card = Color(0xFF000000)

@Composable
fun ModernSearchTab(state: MusicUiState, viewModel: MusicViewModel) {
    val kb = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxSize().background(Paper)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Header(state) }
            item { SearchField(state, viewModel, kb) }
            item { FilterRow(state, viewModel) }

            when {
                state.isSearching && state.results.isEmpty() -> items(6) { SkeletonRow() }
                state.error != null -> item { MessageCard("Suche fehlgeschlagen", state.error, "Erneut", { viewModel.search() }) }
                state.results.isEmpty() && state.query.isNotBlank() -> item { MessageCard("Nichts gefunden", "Versuch es mit einem anderen Begriff.", null, null) }
                state.results.isEmpty() -> item { QuickSearches(viewModel) }
                else -> {
                    item {
                        Text(
                            "${state.results.size} Treffer",
                            color = Ash, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(state.results, key = { it.id }) { song ->
                        SongCard(song, state, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(state: MusicUiState) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Suche", fontSize = 36.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-1).sp)
            Text("Songs und Videos", fontSize = 14.sp, color = Ash)
        }
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text("${state.results.size}", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SearchField(state: MusicUiState, viewModel: MusicViewModel, kb: androidx.compose.ui.platform.SoftwareKeyboardController?) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .border(if (focused) 1.5.dp else 1.dp, if (focused) Ink else Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = Ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = state.query,
            onValueChange = { viewModel.onQueryChange(it) },
            singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.search(); kb?.hide() }),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
        )
        if (state.query.isNotBlank()) {
            Icon(
                Icons.Rounded.Close, "Löschen", tint = Ash,
                modifier = Modifier.size(20.dp).clickable { viewModel.onQueryChange(""); viewModel.search() }
            )
        }
    }
}

@Composable
private fun FilterRow(state: MusicUiState, viewModel: MusicViewModel) {
    val all = !state.videoOnly && !state.musicOnly && !state.onlyDownloadable
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Alle", all, Modifier.weight(1f)) {
            if (state.videoOnly) viewModel.toggleVideoOnly()
            if (state.musicOnly) viewModel.toggleMusicOnly()
            if (state.onlyDownloadable) viewModel.toggleOnlyDownloadable()
        }
        Pill("Songs", state.musicOnly, Modifier.weight(1f)) { viewModel.toggleMusicOnly() }
        Pill("Videos", state.videoOnly, Modifier.weight(1f)) { viewModel.toggleVideoOnly() }
        Pill("Download", state.onlyDownloadable, Modifier.weight(1f)) { viewModel.toggleOnlyDownloadable() }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Color.White else Card, label = "pill")
    val fg by animateColorAsState(if (selected) Color.Black else Ink, label = "pillfg")
    Box(
        modifier.clip(RoundedCornerShape(50)).background(bg)
            .border(1.dp, if (selected) Color.White else Line, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun SongCard(song: SearchResult, state: MusicUiState, viewModel: MusicViewModel) {
    val playing = state.currentPlayingId == song.id && state.isPlaying
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, label = "press")
    Row(
        Modifier.fillMaxWidth().graphicsScale(scale)
            .clip(RoundedCornerShape(18.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .clickable {
                pressed = true
                if (playing) viewModel.togglePlayPause() else viewModel.play(song)
            }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(14.dp)).background(Line)) {
            AsyncImage(
                model = song.thumbnail, contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (playing) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Equalizer()
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(song.artist, color = Ash, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(50)).background(Paper).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text(song.source, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (playing) {
            Icon(Icons.Rounded.PlayArrow, "Pause", tint = Ink, modifier = Modifier.size(22.dp))
        }
        if (song.isDownloadable || song.downloadUrl != null) {
            val done = song.id in state.downloadedIds
            val busy = state.isDownloadingId == song.id
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(50))
                    .background(if (done) Color.White else Card)
                    .clickable(enabled = !done && !busy) { viewModel.download(song) },
                contentAlignment = Alignment.Center
            ) {
                when {
                    busy -> CircularProgress()
                    done -> Icon(Icons.Rounded.Check, "Geladen", tint = Color.Black, modifier = Modifier.size(18.dp))
                    else -> Icon(Icons.Rounded.KeyboardArrowDown, "Download", tint = Ink, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun Equalizer() {
    val t = rememberInfiniteTransition(label = "eq")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { i ->
            val h by t.animateFloat(
                initialValue = 6f, targetValue = 16f,
                animationSpec = infiniteRepeatable(
                    tween(320 + i * 90, easing = LinearEasing), RepeatMode.Reverse
                ), label = "bar$i"
            )
            Box(Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(Card))
        }
    }
}

@Composable
private fun CircularProgress() {
    val t = rememberInfiniteTransition(label = "spin")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "rot")
    Box(
        Modifier.size(16.dp).graphicsRotate(a)
            .border(2.dp, Ink, RoundedCornerShape(50))
    )
}

@Composable
private fun SkeletonRow() {
    val t = rememberInfiniteTransition(label = "shimmer")
    val alpha by t.animateFloat(0.35f, 0.85f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(18.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(14.dp)).background(Line.copy(alpha = alpha)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(0.7f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(Line.copy(alpha = alpha)))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(0.4f).height(10.dp).clip(RoundedCornerShape(4.dp)).background(Line.copy(alpha = alpha)))
        }
    }
}

@Composable
private fun QuickSearches(viewModel: MusicViewModel) {
    val row1 = listOf("Lofi", "Deutschrap", "Charts", "Jazz")
    val row2 = listOf("Workout", "Chill", "Piano", "80er")
    Column {
        Text("Schnell suchen", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row1.forEach { term -> QuickChip(term, Modifier.weight(1f), viewModel) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row2.forEach { term -> QuickChip(term, Modifier.weight(1f), viewModel) }
        }
    }
}

@Composable
private fun QuickChip(term: String, modifier: Modifier, viewModel: MusicViewModel) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable { viewModel.onQueryChange(term); viewModel.search() }
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) { Text(term, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

@Composable
private fun MessageCard(title: String, body: String?, action: String?, onClick: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(18.dp)).padding(20.dp)
    ) {
        Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (body != null) {
            Spacer(Modifier.height(4.dp))
            Text(body, color = Ash, fontSize = 13.sp)
        }
        if (action != null && onClick != null) {
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White).clickable { onClick() }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) { Text(action, color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

private fun Modifier.graphicsScale(scale: Float): Modifier = this.scale(scale)

private fun Modifier.graphicsRotate(deg: Float): Modifier = this.rotate(deg)
