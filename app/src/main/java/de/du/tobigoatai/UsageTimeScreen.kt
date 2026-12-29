package de.du.tobigoatai

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ---- Farben (wie im Design) ----
private val Bg = Color(0xFF0B0B10)
private val CardBg = Color(0xFF16161D)
private val Line = Color(0xFF262633)
private val Chip = Color(0xFF22222C)
private val TextMain = Color(0xFFF4F4F8)
private val TextMuted = Color(0xFF9A9AA8)

private val Sky = Color(0xFF38BDF8)
private val Pink = Color(0xFFF472B6)
private val Green = Color(0xFF4ADE80)
private val Teal = Color(0xFF2DD4BF)
private val Amber = Color(0xFFFBBF24)
private val Rose = Color(0xFFFB7185)

enum class HistoryPeriod(val label: String) {
    Week("Woche"), Month("Monat"), All("Gesamt")
}

data class HistoryStats(val plays: Int, val songs: Int, val artists: Int)

data class UsageSong(
    val id: String,
    val title: String,
    val artist: String,
    val coverUrl: String?,
    val playCount: Int = 0,
    val playedAgo: String = ""
)

data class UsageArtist(val name: String, val playCount: Int)

data class UsageStats(
    val todayMinutes: Int,
    val weekMinutes: Int,
    val videosToday: Int,
    val longestSessionMinutes: Int,
    val musicTodayMinutes: Int,
    val musicWeekMinutes: Int,
    val listenedToday: List<UsageSong>,
    val history: Map<HistoryPeriod, HistoryStats>,
    val topSongs: List<UsageSong>,
    val topArtists: List<UsageArtist>,
    val recent: List<UsageSong>
)

class SongActions(
    val onClick: (UsageSong) -> Unit,
    val onNext: (UsageSong) -> Unit,
    val onEnd: (UsageSong) -> Unit
)

@Composable
fun UsageTimeScreen(
    stats: UsageStats,
    selectedPeriod: HistoryPeriod,
    onPeriodSelected: (HistoryPeriod) -> Unit,
    onSongClick: (UsageSong) -> Unit = {},
    onSongNext: (UsageSong) -> Unit = {},
    onSongEnd: (UsageSong) -> Unit = {},
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val animate = rememberAnimationsEnabled()
    val actions = SongActions(onSongClick, onSongNext, onSongEnd)
    val period = stats.history[selectedPeriod] ?: HistoryStats(0, 0, 0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Nutzungszeit",
            color = TextMain,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .padding(top = 16.dp, bottom = 2.dp)
                .staggeredEntrance(0, animate)
        )

        UsageCard(1, animate, "Heute in der App", Icons.Outlined.PhoneAndroid, Sky) {
            val minutes = rememberCountUp(stats.todayMinutes, animate)
            BigDuration(minutes)
            val share = if (stats.weekMinutes > 0)
                (stats.todayMinutes.toFloat() / stats.weekMinutes).coerceIn(0f, 1f) else 0f
            val bar = remember { Animatable(if (animate) 0f else share) }
            LaunchedEffect(share) {
                if (animate) { delay(350); bar.animateTo(share, tween(900, easing = FastOutSlowInEasing)) }
                else bar.snapTo(share)
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Line)) {
                Box(
                    Modifier
                        .fillMaxWidth(bar.value.coerceAtLeast(0.01f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Sky)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr("${(share * 100).roundToInt()} % deiner Woche · diese Woche ${formatDuration(stats.weekMinutes)}"),
                color = TextMuted, fontSize = 13.sp
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(rememberCountUp(stats.videosToday, animate).toString(), "Videos heute angesehen", Modifier.weight(1f))
                StatTile("${rememberCountUp(stats.longestSessionMinutes, animate)} Min", "Am Stück", Modifier.weight(1f))
            }
        }

        UsageCard(2, animate, "Musik", Icons.Outlined.MusicNote, Pink, hint = "zählt nicht zur App-Zeit") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(formatDuration(rememberCountUp(stats.musicTodayMinutes, animate)), "Heute gehört", Modifier.weight(1f))
                StatTile(formatDuration(rememberCountUp(stats.musicWeekMinutes, animate)), "Diese Woche gehört", Modifier.weight(1f))
            }
        }

        UsageCard(3, animate, "Heute gehört", Icons.Outlined.Schedule, Green) {
            if (stats.listenedToday.isEmpty()) {
                EmptyState("Noch keine Titel heute.", animate)
            } else {
                stats.listenedToday.forEachIndexed { i, song ->
                    SongRow(song, rank = null, trailing = song.playedAgo, animate = animate, actions = actions, index = 3 + i)
                }
            }
        }

        UsageCard(4, animate, "Hörverlauf", Icons.Outlined.BarChart, Teal) {
            PeriodSwitch(selectedPeriod, onPeriodSelected)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                BigStat(rememberCountUp(period.plays, animate, key = selectedPeriod), "Wiedergaben", Modifier.weight(1f))
                BigStat(rememberCountUp(period.songs, animate, key = selectedPeriod), "Songs", Modifier.weight(1f))
                BigStat(rememberCountUp(period.artists, animate, key = selectedPeriod), "Künstler", Modifier.weight(1f))
            }
        }

        UsageCard(5, animate, "Meistgespielte Songs", Icons.Outlined.EmojiEvents, Amber) {
            stats.topSongs.forEachIndexed { i, song ->
                SongRow(song, rank = i + 1, trailing = "${song.playCount}x", chip = true, animate = animate, actions = actions, index = 6 + i)
            }
        }

        UsageCard(6, animate, "Meistgespielte Künstler", Icons.Outlined.Person, Rose) {
            stats.topArtists.forEachIndexed { i, artist ->
                ArtistRow(artist, rank = i + 1, animate = animate, index = 7 + i)
            }
        }

        UsageCard(7, animate, "Zuletzt gehört", Icons.Outlined.History, Sky) {
            stats.recent.forEachIndexed { i, song ->
                SongRow(song, rank = null, trailing = song.playedAgo, animate = animate, actions = actions, index = 8 + i)
            }
        }
    }
}

@Composable
private fun UsageCard(
    index: Int,
    animate: Boolean,
    title: String,
    icon: ImageVector,
    tint: Color,
    hint: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(120), label = "press")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index, animate)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(20.dp))
            .background(CardBg)
            .border(BorderStroke(1.dp, Line), RoundedCornerShape(20.dp))
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = source, indication = null, onClick = onClick)
                else Modifier
            )
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(10.dp))
            Text(tr(title), color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (hint != null) Text(tr(hint), color = TextMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun BigDuration(minutes: Int) {
    val h = minutes / 60
    val m = minutes % 60
    Row(verticalAlignment = Alignment.Bottom) {
        if (h > 0) {
            Text("$h", color = TextMain, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
            Text(tr(" Std "), color = TextMuted, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
        }
        Text("$m", color = TextMain, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
        Text(tr(" Min"), color = TextMuted, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Bg)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(tr(value), color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(tr(label), color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun BigStat(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(tr("$value"), color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text(tr(label), color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun PeriodSwitch(selected: HistoryPeriod, onSelected: (HistoryPeriod) -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Bg)
            .padding(4.dp)
    ) {
        val segment: Dp = maxWidth / HistoryPeriod.values().size
        val offset by animateDpAsState(
            targetValue = segment * selected.ordinal,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            label = "pill"
        )
        Box(
            Modifier
                .offset(x = offset)
                .width(segment)
                .fillMaxHeight()
                .clip(RoundedCornerShape(11.dp))
                .background(TextMain)
        )
        Row(Modifier.fillMaxSize()) {
            HistoryPeriod.values().forEach { p ->
                val color by animateColorAsState(if (p == selected) Bg else TextMuted, tween(200), label = "tab")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelected(p) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(tr(p.label), color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRow(
    song: UsageSong,
    rank: Int?,
    trailing: String,
    animate: Boolean,
    actions: SongActions,
    index: Int,
    chip: Boolean = false
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index, animate, baseDelay = 80)
            .heightIn(min = 52.dp)
            .combinedClickable(
                onClick = { actions.onClick(song) },
                onLongClick = { menuOpen = true }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(tr("Als Nächstes spielen")) },
                onClick = { menuOpen = false; actions.onNext(song) }
            )
            DropdownMenuItem(
                text = { Text(tr("Ans Ende der Warteschlange")) },
                onClick = { menuOpen = false; actions.onEnd(song) }
            )
        }
        if (rank != null) {
            Text(tr("$rank"), color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.width(16.dp))
            Spacer(Modifier.width(12.dp))
        }
        AsyncImage(
            model = song.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Chip)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        if (chip) {
            Text(trailing, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Chip).padding(horizontal = 10.dp, vertical = 5.dp))
        } else {
            Text(trailing, color = TextMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ArtistRow(artist: UsageArtist, rank: Int, animate: Boolean, index: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index, animate, baseDelay = 80)
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(tr("$rank"), color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.width(16.dp))
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Rose.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(artist.name.take(1).uppercase(), color = Rose, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(artist.name, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(tr("${artist.playCount}x"), color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Chip).padding(horizontal = 10.dp, vertical = 5.dp))
    }
}

@Composable
private fun EmptyState(text: String, animate: Boolean) {
    val float = if (animate) {
        val t = rememberInfiniteTransition(label = "float")
        val y by t.animateFloat(
            initialValue = -3f, targetValue = 3f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
            label = "y"
        )
        y
    } else 0f
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .graphicsLayer { translationY = float.dp.toPx() }
                .size(48.dp).clip(CircleShape).background(Chip),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.MusicNote, null, tint = TextMuted, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(tr(text), color = TextMuted, fontSize = 14.sp)
    }
}

@Composable
private fun Modifier.staggeredEntrance(index: Int, enabled: Boolean, baseDelay: Int = 60): Modifier {
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (enabled) {
            delay(index * baseDelay.toLong())
            progress.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
        }
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 16.dp.toPx()
    }
}

@Composable
private fun rememberCountUp(target: Int, enabled: Boolean, key: Any? = null): Int {
    val anim = remember(target, key) { Animatable(if (enabled) 0f else target.toFloat()) }
    LaunchedEffect(target, key) {
        if (enabled) {
            delay(150)
            anim.animateTo(target.toFloat(), tween(800, easing = FastOutSlowInEasing))
        }
    }
    return anim.value.roundToInt()
}

@Composable
private fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

private fun formatDuration(minutes: Int): String =
    if (minutes >= 60) "${minutes / 60} Std ${minutes % 60} Min" else "$minutes Min"
