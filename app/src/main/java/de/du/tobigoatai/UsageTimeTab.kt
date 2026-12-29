package de.du.tobigoatai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tobigoatai.ui.music.MusicViewModel
import com.tobigoatai.ui.music.PlayEntry
import kotlinx.coroutines.delay

private data class UsageExtra(
    val history: Map<HistoryPeriod, HistoryStats>,
    val topSongs: List<UsageSong>,
    val topArtists: List<UsageArtist>,
    val recent: List<UsageSong>
)

private fun agoText(now: Long, ts: Long): String {
    val mins = ((now - ts) / 60000L).coerceAtLeast(0L)
    return when {
        mins < 60 -> "vor $mins Min."
        mins < 1440 -> "vor ${mins / 60} Std."
        else -> "vor ${mins / 1440} Tg."
    }
}

private fun periodStats(items: List<PlayEntry>) = HistoryStats(
    items.size, items.map { it.id }.distinct().size, items.map { it.artist }.distinct().size
)

@Composable
fun UsageTimeTab() {
    val context = LocalContext.current
    val vm: MusicViewModel = viewModel()
    val history by vm.history.collectAsState()
    var period by rememberSaveable { mutableStateOf(HistoryPeriod.Week) }
    var s by remember { mutableStateOf(UsageTracker.Snapshot()) }

    LaunchedEffect(Unit) {
        UsageTracker.init(context)
        while (true) {
            s = UsageTracker.snapshot()
            delay(1000)
        }
    }

    val extra = remember(history, period) {
        val now = System.currentTimeMillis()
        fun slice(p: HistoryPeriod): List<PlayEntry> {
            val from = when (p) {
                HistoryPeriod.Week -> now - 7L * 86400000L
                HistoryPeriod.Month -> now - 30L * 86400000L
                HistoryPeriod.All -> 0L
            }
            return history.filter { it.ts >= from }
        }
        val items = slice(period)
        UsageExtra(
            history = HistoryPeriod.values().associateWith { periodStats(slice(it)) },
            topSongs = items.groupBy { it.id }.values.sortedByDescending { it.size }.take(10).map { g ->
                val e = g.last()
                UsageSong(e.id, e.title, e.artist, e.thumbnail, playCount = g.size)
            },
            topArtists = items.groupBy { it.artist }.entries.sortedByDescending { it.value.size }.take(10)
                .map { UsageArtist(it.key, it.value.size) },
            recent = items.asReversed().take(15).map {
                UsageSong(it.id, it.title, it.artist, it.thumbnail, playedAgo = agoText(now, it.ts))
            }
        )
    }

    val todayTracks = s.tracks.mapIndexed { i, p ->
        val cover = history.lastOrNull { it.title == p.first && it.artist == p.second }?.thumbnail
        UsageSong("today$i", p.first, p.second, cover)
    }

    val stats = UsageStats(
        todayMinutes = (s.appToday / 60000L).toInt(),
        weekMinutes = (s.appWeek / 60000L).toInt(),
        videosToday = s.videosToday,
        longestSessionMinutes = (s.streak / 60000L).toInt(),
        musicTodayMinutes = (s.musicToday / 60000L).toInt(),
        musicWeekMinutes = (s.musicWeek / 60000L).toInt(),
        listenedToday = todayTracks,
        history = extra.history,
        topSongs = extra.topSongs,
        topArtists = extra.topArtists,
        recent = extra.recent
    )

    fun saved(song: UsageSong) =
        (history.lastOrNull { it.id == song.id }
            ?: history.lastOrNull { it.title == song.title && it.artist == song.artist })?.toSaved()

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
        if (s.streak >= UsageTracker.BREAK_AFTER_MS) {
            val m = s.streak / 60000L
            val dur = if (m >= 60) "${m / 60} Std ${m % 60} Min" else "$m Min"
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF3B1820))
                    .padding(14.dp)
            ) {
                Text(tr("Zeit für eine Pause"), color = Color(0xFFFB7185), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    tr("Du bist seit $dur am Stück in der App. Steh kurz auf, trink etwas und gönn deinen Augen eine Pause."),
                    color = Color(0xFFF4F4F8), fontSize = 13.sp
                )
            }
        }
        UsageTimeScreen(
            stats = stats,
            selectedPeriod = period,
            onPeriodSelected = { period = it },
            onSongClick = { song -> saved(song)?.let { vm.playPlaylistSongs(listOf(it), 0, false) } },
            onSongNext = { song -> saved(song)?.let { vm.queueNextSaved(it) } },
            onSongEnd = { song -> saved(song)?.let { vm.queueEndSaved(it) } },
            modifier = Modifier.weight(1f)
        )
    }
}
