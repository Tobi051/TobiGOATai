package com.tobigoatai.ui.music

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import coil.compose.AsyncImage

private val Ink = Color(0xFFFFFFFF)
private val Paper = Color(0xFF090A0E)
private val Ash = Color(0xFF8C92A6)
private val Line = Color(0xFF222636)
private val Card = Color(0xFF14161F)
private val Accent = Color(0xFF14B8A6)
private val Teal = Color(0xFF14B8A6)
private val TealSoft = Color(0x2614B8A6)
private val BlueSoft = Color(0x293B82F6)
private val BlueText = Color(0xFF60A5FA)

@Composable
fun ModernSearchTab(state: MusicUiState, viewModel: MusicViewModel) {
    val kb = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxSize().background(Paper)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 120.dp),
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
            Text("Suche", fontSize = 31.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-0.5).sp)
            Text("Songs und Videos", fontSize = 13.sp, color = Ash)
        }
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text("${state.results.size}", color = Color(0xFF090A0E), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun SearchField(state: MusicUiState, viewModel: MusicViewModel, kb: androidx.compose.ui.platform.SoftwareKeyboardController?) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF12141C))
            .border(1.5.dp, if (focused) Accent else Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = Ash, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = state.query,
            onValueChange = { viewModel.onQueryChange(it) },
            singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.search(); kb?.hide() }),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
        )
        if (state.query.isNotBlank()) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(50)).background(Color(0xFF232738))
                    .clickable { viewModel.onQueryChange(""); viewModel.search() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Close, "Löschen", tint = Ash, modifier = Modifier.size(14.dp)) }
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
    val bg by animateColorAsState(if (selected) Accent else Card, label = "pill")
    val fg by animateColorAsState(if (selected) Color.White else Ash, label = "pillfg")
    Box(
        modifier.clip(RoundedCornerShape(50)).background(bg)
            .border(1.dp, if (selected) Color.Transparent else Line, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun SongCard(song: SearchResult, state: MusicUiState, viewModel: MusicViewModel) {
    val isVideo = song.source.equals("YouTube", ignoreCase = true)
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
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isVideo) {
            Box(
                Modifier.width(104.dp).height(64.dp)
                    .clip(RoundedCornerShape(13.dp)).background(Color(0xFF181B26))
            ) {
                AsyncImage(
                    model = song.thumbnail, contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
                Box(
                    Modifier.align(Alignment.Center).width(36.dp).height(25.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xE60E0E10))
                        .border(1.5.dp, Color.White, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
            }
        } else {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(13.dp)).background(Line)) {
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
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = Ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(song.artist, color = Ash, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isVideo) {
                    Badge("Video", Color(0x1CFFFFFF), Color(0xFFE5E7EB))
                } else {
                    Badge(song.source, TealSoft, Color(0xFF2DD4BF))
                }
                if (song.id in state.downloadedIds) {
                    Badge("Offline", BlueSoft, BlueText)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (song.isDownloadable || song.downloadUrl != null) {
            val done = song.id in state.downloadedIds
            val busy = state.isDownloadingId == song.id
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (done) Color.White else Color(0xFF1C1F2B))
                    .border(1.dp, if (done) Color.White else Color(0xFF292E40), RoundedCornerShape(10.dp))
                    .clickable(enabled = !done && !busy) { viewModel.download(song) },
                contentAlignment = Alignment.Center
            ) {
                when {
                    busy -> CircularProgress()
                    done -> Icon(Icons.Rounded.Check, "Geladen", tint = Color.Black, modifier = Modifier.size(18.dp))
                    else -> Icon(Icons.Rounded.KeyboardArrowDown, "Download", tint = Ash, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String, bg: Color, fg: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.5.dp)
    ) { Text(text, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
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
            Box(Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
        }
    }
}

@Composable
private fun CircularProgress() {
    val t = rememberInfiniteTransition(label = "spin")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "rot")
    Box(
        Modifier.size(16.dp).graphicsRotate(a)
            .border(2.dp, Accent, RoundedCornerShape(50))
    )
}

@Composable
private fun SkeletonRow() {
    val t = rememberInfiniteTransition(label = "shimmer")
    val alpha by t.animateFloat(0.35f, 0.85f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(18.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(13.dp)).background(Line.copy(alpha = alpha)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(0.7f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(Line.copy(alpha = alpha)))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(0.4f).height(10.dp).clip(RoundedCornerShape(4.dp)).background(Line.copy(alpha = alpha)))
        }
    }
}

private data class QuickCat(val label: String, val query: String, val color: Color, val bg: Color, val icon: String)

@Composable
private fun QuickSearches(viewModel: MusicViewModel) {
    val cats = listOf(
        QuickCat("Lofi", "Lofi", Color(0xFFA855F7), Color(0x29A855F7), "\uD83C\uDFA7"),
        QuickCat("Deutschrap", "Deutschrap", Teal, Color(0x2614B8A6), "\uD83C\uDF99\uFE0F"),
        QuickCat("Charts", "Alan Walker", Color(0xFF3B82F6), Color(0x293B82F6), "\uD83D\uDCC8"),
        QuickCat("Jazz", "Midnight", Color(0xFFF59E0B), Color(0x29F59E0B), "\uD83C\uDFB7"),
        QuickCat("Workout", "Live", Color(0xFFEF4444), Color(0x29EF4444), "\uD83C\uDFCB\uFE0F"),
        QuickCat("Chill", "Chill", Color(0xFF10B981), Color(0x2910B981), "\u2615"),
        QuickCat("Piano", "Alone", Color(0xFF6366F1), Color(0x296366F1), "\uD83C\uDFB9"),
        QuickCat("80er", "Mix", Color(0xFFEC4899), Color(0x29EC4899), "\uD83D\uDCBF")
    )
    Column {
        Text("Schnell suchen", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
        cats.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { c -> QuickCard(c, Modifier.weight(1f), viewModel) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun QuickCard(c: QuickCat, modifier: Modifier, viewModel: MusicViewModel) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .clickable { viewModel.onQueryChange(c.query); viewModel.search() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.bg), contentAlignment = Alignment.Center) {
            Text(c.icon, fontSize = 16.sp)
        }
        Spacer(Modifier.width(11.dp))
        Text(c.label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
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
                Modifier.clip(RoundedCornerShape(50)).background(Accent).clickable { onClick() }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) { Text(action, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

private fun Modifier.graphicsScale(scale: Float): Modifier = this.scale(scale)

private fun Modifier.graphicsRotate(deg: Float): Modifier = this.rotate(deg)
