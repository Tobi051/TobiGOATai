package com.tobigoatai.ui.music

import de.du.tobigoatai.tr
import de.du.tobigoatai.lc
import de.du.tobigoatai.fg
import de.du.tobigoatai.inv

import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.ui.platform.LocalContext
import de.du.tobigoatai.LikedVideosStore
import de.du.tobigoatai.VideoItem

private val Ink: androidx.compose.ui.graphics.Color get() = lc(0xFFF8FAFC)
private val Paper: androidx.compose.ui.graphics.Color get() = lc(0xFF050507)
private val Ash: androidx.compose.ui.graphics.Color get() = lc(0xFF7C8296)
private val Line: androidx.compose.ui.graphics.Color get() = lc(0x12FFFFFF)
private val Card: androidx.compose.ui.graphics.Color get() = lc(0xFF0F1117)
private val CardHover: androidx.compose.ui.graphics.Color get() = lc(0xFF161922)
private val Accent: androidx.compose.ui.graphics.Color get() = lc(0xFF14B8A6)
private val TealSoft: androidx.compose.ui.graphics.Color get() = lc(0x2414B8A6)
private val BlueSoft: androidx.compose.ui.graphics.Color get() = lc(0x243B82F6)
private val BlueText: androidx.compose.ui.graphics.Color get() = lc(0xFF60A5FA)

@Composable
fun ModernSearchTab(state: MusicUiState, viewModel: MusicViewModel) {
    val kb = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    remember { LikedVideosStore.init(context); true }
    LaunchedEffect(Unit) { viewModel.loadRecommendations() }
    Column(Modifier.fillMaxSize().background(Paper)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Header(state) }
            item { SearchField(state, viewModel, kb) }
            item { FilterRow(state, viewModel) }

            when {
                state.isSearching && state.results.isEmpty() -> items(6) { SkeletonRow() }
                state.error != null -> item { MessageCard("Suche fehlgeschlagen", state.error, "Erneut", { viewModel.search() }) }
                state.results.isEmpty() && state.query.isNotBlank() -> item { MessageCard("Nichts gefunden", "Versuch es mit einem anderen Begriff.", null, null) }
                state.results.isEmpty() && !state.hideSuggestions -> {
                    item { QuickSearches(viewModel) }
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Für dich"), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.weight(1f))
                            Text(tr("Basierend auf deiner Musik"), color = Ash, fontSize = 11.5.sp)
                        }
                    }
                    if (state.isLoadingRecommendations && state.recommendations.isEmpty()) {
                        items(4) { SkeletonRow() }
                    } else if (state.recommendations.isEmpty()) {
                        item { MessageCard("Noch keine Empfehlungen", "Like ein paar Songs oder Videos, dann füllt sich dieser Bereich.", "Neu laden", { viewModel.loadRecommendations() }) }
                    } else {
                        items(state.recommendations, key = { "rec_${it.id}" }) { song ->
                            SongCard(song, state, viewModel)
                        }
                    }
                }
                state.results.isEmpty() && state.hideSuggestions -> item { }
                else -> {
                    item {
                        Text(
                            tr("${state.results.size} Treffer"),
                            color = Ash, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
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
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("Suche"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Ink, letterSpacing = (-0.6).sp)
            Text(tr("Songs und Videos"), fontSize = 13.sp, color = Ash)
        }
        val hasResults = state.results.isNotEmpty()
        Box(
            Modifier.height(34.dp).clip(RoundedCornerShape(50))
                .background(if (hasResults) TealSoft else Card)
                .border(1.dp, if (hasResults) lc(0x5914B8A6) else Line, RoundedCornerShape(50))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(tr("${state.results.size}"), color = if (hasResults) lc(0xFF2DD4BF) else Ash, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SearchField(state: MusicUiState, viewModel: MusicViewModel, kb: androidx.compose.ui.platform.SoftwareKeyboardController?) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) lc(0xFF13161F) else Card)
            .border(1.dp, if (focused) lc(0x8C14B8A6) else Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = Ash, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = state.query,
            onValueChange = { viewModel.onQueryChange(it) },
            singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.search(); kb?.hide() }),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
        )
        Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(50)).background(lc(0x14FFFFFF))
                .clickable { viewModel.clearSearch() },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Close, "Alles löschen", tint = Ash, modifier = Modifier.size(13.dp)) }
    }
}

@Composable
private fun FilterRow(state: MusicUiState, viewModel: MusicViewModel) {
    val all = !state.videoOnly && !state.musicOnly
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Alle", all, Modifier.weight(1f)) { viewModel.setAllFilter() }
        Pill("Songs", state.musicOnly, Modifier.weight(1f)) { viewModel.toggleMusicOnly() }
        Pill("Videos", state.videoOnly, Modifier.weight(1f)) { viewModel.toggleVideoOnly() }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Accent else Card, label = "pill")
    val fg by animateColorAsState(if (selected) lc(0xFF041311) else Ash, label = "pillfg")
    Box(
        modifier.clip(RoundedCornerShape(50)).background(bg)
            .border(1.dp, if (selected) Color.Transparent else Line, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SongCard(song: SearchResult, state: MusicUiState, viewModel: MusicViewModel) {
    val isVideo = song.source.equals("YouTube", ignoreCase = true) || song.source.equals("Dailymotion", ignoreCase = true)
    val playing = state.currentPlayingId == song.id && state.isPlaying
    var pressed by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, label = "press")
    Row(
        Modifier.fillMaxWidth().graphicsScale(scale)
            .clip(RoundedCornerShape(16.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = {
                    pressed = true
                    if (playing) viewModel.togglePlayPause() else viewModel.play(song)
                },
                onLongClick = { menuOpen = true }
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(tr("Als Nächstes spielen")) },
                onClick = {
                    menuOpen = false
                    if (state.queue.isEmpty()) viewModel.play(song) else viewModel.addToQueueNext(song)
                }
            )
            DropdownMenuItem(
                text = { Text(tr("Ans Ende der Warteschlange")) },
                onClick = {
                    menuOpen = false
                    if (state.queue.isEmpty()) viewModel.play(song) else viewModel.addToQueueEnd(song)
                }
            )
        }
        if (isVideo) {
            Box(
                Modifier.width(98.dp).height(58.dp)
                    .clip(RoundedCornerShape(11.dp)).background(lc(0xFF141720))
            ) {
                AsyncImage(
                    model = song.thumbnail, contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
                Box(
                    Modifier.align(Alignment.Center).width(34.dp).height(23.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(lc(0xE00A0A0C))
                        .border(1.5.dp, Color.White, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
            }
        } else {
            Box(Modifier.size(58.dp).clip(RoundedCornerShape(11.dp)).background(lc(0xFF181B24))) {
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
            Text(song.title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(song.artist, color = Ash, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (isVideo) {
                    Badge(if (song.source == "YouTube") "YouTube" else song.source, lc(0x17FFFFFF), lc(0xFFE2E8F0))
                } else {
                    Badge(song.source, TealSoft, lc(0xFF2DD4BF))
                }
                if (song.id in state.downloadedIds) {
                    Badge("Offline", BlueSoft, BlueText)
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        LikeButton(song, state, viewModel)
        Spacer(Modifier.width(6.dp))
        if (song.isDownloadable || song.downloadUrl != null || song.source == "YouTube Music" || song.source == "YouTube") {
            val done = song.id in state.downloadedIds
            val busy = state.isDownloadingId == song.id
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(9.dp))
                    .background(if (done) fg() else lc(0x0AFFFFFF))
                    .border(1.dp, if (done) fg() else Line, RoundedCornerShape(9.dp))
                    .clickable(enabled = !done && !busy) { viewModel.download(song) },
                contentAlignment = Alignment.Center
            ) {
                when {
                    busy -> CircularProgress()
                    done -> Icon(Icons.Rounded.Check, "Geladen", tint = inv(), modifier = Modifier.size(17.dp))
                    else -> Icon(DownloadIcons.Download, "Download", tint = Ink, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String, bg: Color, fg: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(5.dp)).background(bg).padding(horizontal = 7.dp, vertical = 2.dp)
    ) { Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Equalizer() {
    val t = rememberInfiniteTransition(label = "eq")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { i ->
            val h by t.animateFloat(
                initialValue = 6f, targetValue = 15f,
                animationSpec = infiniteRepeatable(
                    tween(320 + i * 90, easing = LinearEasing), RepeatMode.Reverse
                ), label = "bar$i"
            )
            Box(Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(fg()))
        }
    }
}

@Composable
private fun CircularProgress() {
    val t = rememberInfiniteTransition(label = "spin")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "rot")
    Box(
        Modifier.size(15.dp).graphicsRotate(a)
            .border(2.dp, Accent, RoundedCornerShape(50))
    )
}

@Composable
private fun SkeletonRow() {
    val t = rememberInfiniteTransition(label = "shimmer")
    val alpha by t.animateFloat(0.35f, 0.85f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(16.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(11.dp)).background(Line.copy(alpha = alpha)))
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
        QuickCat("Lofi", "Lofi", lc(0xFFA855F7), lc(0x24A855F7), "\uD83C\uDFA7"),
        QuickCat("Deutschrap", "Deutschrap", Accent, lc(0x2414B8A6), "\uD83C\uDF99\uFE0F"),
        QuickCat("Charts", "Charts", lc(0xFF3B82F6), lc(0x243B82F6), "\uD83D\uDCC8"),
        QuickCat("Jazz", "Jazz", lc(0xFFF59E0B), lc(0x24F59E0B), "\uD83C\uDFB7"),
        QuickCat("Workout", "Workout", lc(0xFFF43F5E), lc(0x24F43F5E), "\uD83C\uDFCB\uFE0F"),
        QuickCat("Chill", "Chill", lc(0xFF10B981), lc(0x2410B981), "\u2615"),
        QuickCat("Piano", "Piano", lc(0xFF8B5CF6), lc(0x248B5CF6), "\uD83C\uDFB9"),
        QuickCat("80er", "80er", lc(0xFFEC4899), lc(0x24EC4899), "\uD83D\uDCBF")
    )
    Column {
        Text(tr("SCHNELL SUCHEN"), color = Ash, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, modifier = Modifier.padding(vertical = 6.dp))
        cats.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                pair.forEach { c -> QuickCard(c, Modifier.weight(1f), viewModel) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(9.dp))
        }
    }
}

@Composable
private fun QuickCard(c: QuickCat, modifier: Modifier, viewModel: MusicViewModel) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable { viewModel.onQueryChange(c.query); viewModel.search() }
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(c.bg), contentAlignment = Alignment.Center) {
            Text(c.icon, fontSize = 15.sp)
        }
        Spacer(Modifier.width(11.dp))
        Text(c.label, color = lc(0xFFE2E8F0), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun MessageCard(title: String, body: String?, action: String?, onClick: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card)
            .border(1.dp, Line, RoundedCornerShape(16.dp)).padding(20.dp)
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
            ) { Text(action, color = lc(0xFF041311), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}


@Composable
private fun LikeButton(song: SearchResult, state: MusicUiState, viewModel: MusicViewModel) {
    val isVideo = song.source.equals("YouTube", ignoreCase = true) || song.source.equals("Dailymotion", ignoreCase = true)
    val videoId = song.youtubeVideoId?.takeIf { it.isNotBlank() } ?: song.id.removePrefix("youtube_").removePrefix("dailymotion_")
    val versionTick = LikedVideosStore.likedVideosVersion.value
    val liked = if (isVideo) LikedVideosStore.isLiked(videoId)
    else state.likedSongs.any { it.id == song.id }
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(9.dp))
            .background(if (liked) lc(0x24F43F5E) else lc(0x0AFFFFFF))
            .border(1.dp, if (liked) lc(0x66F43F5E) else Line, RoundedCornerShape(9.dp))
            .clickable {
                if (isVideo) {
                    LikedVideosStore.toggle(VideoItem(videoId, song.artist, "", ""))
                } else {
                    viewModel.toggleLike(song)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (liked) "Like entfernen" else "Liksen",
            tint = if (liked) lc(0xFFF43F5E) else Ash,
            modifier = Modifier.size(17.dp)
        )
    }
}

private fun Modifier.graphicsScale(scale: Float): Modifier = this.scale(scale)

private fun Modifier.graphicsRotate(deg: Float): Modifier = this.rotate(deg)
