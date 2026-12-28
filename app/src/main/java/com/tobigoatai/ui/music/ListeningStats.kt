package com.tobigoatai.ui.music

import coil.compose.AsyncImage
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class PlayEntry(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?,
    val downloadUrl: String?,
    val audioUrl: String?,
    val source: String?,
    val youtubeVideoId: String?,
    val ts: Long
) {
    fun toSaved() = SavedSong(
        id = id, title = title, artist = artist, thumbnail = thumbnail,
        audioUrl = audioUrl, downloadUrl = downloadUrl, source = source,
        youtubeVideoId = youtubeVideoId
    )
}

private val TextMain = Color(0xFFF4F4F8)
private val TextDim = Color(0xFF9A9AA8)
private val Chip = Color(0xFF262633)

@Composable
fun ListeningStatsScreen(vm: MusicViewModel) {
    val history by vm.history.collectAsState()
    var range by remember { mutableStateOf(1) }
    val now = System.currentTimeMillis()
    val from = when (range) {
        0 -> now - 7L * 86400000L
        1 -> now - 30L * 86400000L
        else -> 0L
    }
    val items = history.filter { it.ts >= from }
    val topSongs = items.groupBy { it.id }.values.sortedByDescending { it.size }.take(10)
    val topArtists = items.groupBy { it.artist }.entries.sortedByDescending { it.value.size }.take(10)
    val recent = items.asReversed().take(30)
    val labels = listOf("Woche", "Monat", "Gesamt")

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l ->
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(if (range == i) Chip else Color.Transparent)
                            .clickable { range = i }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(l, color = if (range == i) TextMain else TextDim,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                items.size.toString() + " Wiedergaben · " + items.map { it.id }.distinct().size +
                    " Songs · " + items.map { it.artist }.distinct().size + " Künstler",
                color = TextDim, style = MaterialTheme.typography.bodySmall
            )
        }
        if (items.isEmpty()) {
            item {
                Text("Noch nichts gehört. Ein Song zählt nach 30 Sekunden.",
                    color = TextDim, modifier = Modifier.padding(top = 24.dp))
            }
        } else {
            item { StatHeader("Meistgespielte Songs") }
            items(topSongs, key = { "s" + it.first().id }) { g ->
                StatSongRow(g.last(), g.size.toString() + "x", vm)
            }
            item { StatHeader("Meistgespielte Künstler") }
            items(topArtists, key = { "a" + it.key }) { en ->
                Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(en.key, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(en.value.size.toString() + "x", color = TextDim,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            item { StatHeader("Zuletzt gehört") }
            items(recent, key = { "r" + it.ts }) { e ->
                val mins = ((now - e.ts) / 60000L).coerceAtLeast(0L)
                val ago = when {
                    mins < 60 -> "vor " + mins + " Min."
                    mins < 1440 -> "vor " + (mins / 60) + " Std."
                    else -> "vor " + (mins / 1440) + " Tg."
                }
                StatSongRow(e, ago, vm)
            }
        }
    }
}

@Composable
private fun StatHeader(text: String) {
    Text(text, color = TextMain, fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatSongRow(e: PlayEntry, right: String, vm: MusicViewModel) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(56.dp).combinedClickable(
            onClick = { vm.playPlaylistSongs(listOf(e.toSaved()), 0, false) },
            onLongClick = { menuOpen = true }
        )
    ) {
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Als Nächstes spielen") },
                onClick = { menuOpen = false; vm.queueNextSaved(e.toSaved()) }
            )
            DropdownMenuItem(
                text = { Text("Ans Ende der Warteschlange") },
                onClick = { menuOpen = false; vm.queueEndSaved(e.toSaved()) }
            )
        }
        AsyncImage(
            model = e.thumbnail, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(e.title, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium)
            Text(e.artist, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall)
        }
        Text(right, color = TextDim, style = MaterialTheme.typography.labelMedium)
    }
}
