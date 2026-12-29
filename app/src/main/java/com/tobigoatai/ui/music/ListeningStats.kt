package com.tobigoatai.ui.music

import de.du.tobigoatai.tr

import coil.compose.AsyncImage
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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

@Composable
fun ListeningStatsCards(vm: MusicViewModel) {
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
    val recent = items.asReversed().take(15)
    val labels = listOf("Woche", "Monat", "Gesamt")

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Hörverlauf"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l ->
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(
                                if (range == i) MaterialTheme.colorScheme.secondaryContainer
                                else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .clickable { range = i }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) { Text(l, style = MaterialTheme.typography.labelLarge) }
                }
            }
            if (items.isEmpty()) {
                Text(tr("Noch nichts gehört. Ein Song zählt nach 30 Sekunden."))
            } else {
                Text(
                    items.size.toString() + " Wiedergaben · " + items.map { it.id }.distinct().size +
                        " Songs · " + items.map { it.artist }.distinct().size + " Künstler"
                )
            }
        }
    }
    if (items.isNotEmpty()) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Meistgespielte Songs"), style = MaterialTheme.typography.titleMedium)
                topSongs.forEach { g -> StatSongRow(g.last(), g.size.toString() + "x", vm) }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr("Meistgespielte Künstler"), style = MaterialTheme.typography.titleMedium)
                topArtists.forEach { en ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(en.key, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f))
                        Text(en.value.size.toString() + "x",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Zuletzt gehört"), style = MaterialTheme.typography.titleMedium)
                recent.forEach { e ->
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatSongRow(e: PlayEntry, right: String, vm: MusicViewModel) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(52.dp).combinedClickable(
            onClick = { vm.playPlaylistSongs(listOf(e.toSaved()), 0, false) },
            onLongClick = { menuOpen = true }
        )
    ) {
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(tr("Als Nächstes spielen")) },
                onClick = { menuOpen = false; vm.queueNextSaved(e.toSaved()) }
            )
            DropdownMenuItem(
                text = { Text(tr("Ans Ende der Warteschlange")) },
                onClick = { menuOpen = false; vm.queueEndSaved(e.toSaved()) }
            )
        }
        AsyncImage(
            model = e.thumbnail, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp))
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium)
            Text(e.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
        Text(right, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium)
    }
}
