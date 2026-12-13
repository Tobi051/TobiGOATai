package de.du.tobigoatai

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.tobigoatai.ui.music.MusicViewModel
import com.tobigoatai.ui.music.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class SharedSong(
    val title: String,
    val artist: String,
    val id: String?,
    val art: String?
)

private fun parseSharedSong(text: String): SharedSong? {
    val first = text.lineSequence().firstOrNull()?.trim() ?: return null
    val prefix = "Schau dir diesen Song an:"
    if (!first.startsWith(prefix, ignoreCase = true) && !text.contains("#song:")) return null
    val body = if (first.startsWith(prefix, ignoreCase = true)) first.removePrefix(prefix).trim() else first
    val sep = body.indexOf('–').let { if (it > 0) it else body.indexOf(" - ") }
    val title = if (sep > 0) body.substring(0, sep).trim() else body
    val artist = if (sep > 0) body.substring(sep + (if (body[sep] == '–') 1 else 3)).trim() else ""
    val id = Regex("#song:([A-Za-z0-9_-]+)").find(text)?.groupValues?.getOrNull(1)
    val art = Regex("#art:(\\S+)").find(text)?.groupValues?.getOrNull(1)
    return SharedSong(title.ifBlank { "Song" }, artist, id, art)
}

@Composable
private fun VinylDisc(label: String, art: String?, angle: Float, modifier: Modifier = Modifier) {
    val hue = (label.hashCode() and 0x7fffffff) % 360
    val labelBrush = Brush.linearGradient(
        listOf(
            Color.hsl(hue.toFloat(), 0.55f, 0.45f),
            Color.hsl(((hue + 40) % 360).toFloat(), 0.65f, 0.22f)
        )
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle }) {
            val r = size.minDimension / 2f
            drawCircle(Color(0xFF0B0B0F), radius = r)
            for (i in 1..12) {
                drawCircle(
                    Color.White.copy(alpha = 0.06f),
                    radius = r * (0.48f + i * 0.04f),
                    style = Stroke(width = 1.1f)
                )
            }
            drawCircle(brush = labelBrush, radius = r * 0.42f)
        }
        if (art.isNullOrBlank()) {
            Text(
                label.trim().take(2).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        } else {
            AsyncImage(
                model = art,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize(0.56f)
                    .clip(CircleShape)
            )
        }
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(Color(0xFF0B0B0F))
        )
    }
}

@Composable
fun SharedSongCard(text: String, modifier: Modifier = Modifier): Boolean {
    val song = remember(text) { parseSharedSong(text) } ?: return false
    val musicVm: MusicViewModel = viewModel()
    val ui by musicVm.uiState.collectAsState()

    val spinning = song.id != null && ui.currentPlayingId == song.id
    var angle by remember { mutableFloatStateOf(0f) }
    var showPlaylists by remember { mutableStateOf(false) }
    var art by remember(song.id) { mutableStateOf(song.art.orEmpty()) }

    LaunchedEffect(spinning) {
        while (spinning) {
            angle = (angle + 1.2f) % 360f
            delay(30)
        }
    }

    LaunchedEffect(song.id, song.art) {
        if (art.isBlank() && song.id != null) {
            art = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL("https://api.audius.co/v1/tracks/${song.id}?app_name=TobE")
                        .openConnection() as HttpURLConnection
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val data = JSONObject(body).getJSONObject("data")
                    when (val artwork = data.opt("artwork")) {
                        is JSONObject -> artwork.optString("480x480")
                        is String -> artwork
                        else -> ""
                    }
                }.getOrDefault("")
            }
        }
    }

    val result = SearchResult(
        id = song.id.orEmpty(),
        title = song.title,
        artist = song.artist,
        thumbnail = art.takeIf { it.isNotBlank() }
    )
    val liked = song.id != null && ui.likedSongs.any { it.id == song.id }

    Row(
        modifier
            .width(272.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF16161F))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VinylDisc(
            label = song.title,
            art = art,
            angle = angle,
            modifier = Modifier.size(78.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (song.artist.isNotBlank()) {
                Text(
                    song.artist,
                    color = Color(0xFF9E9EAE),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF7C6CFF))
                    .clickable {
                        val songs = ui.likedSongs
                        val idx = songs.indexOfFirst {
                            if (song.id != null) it.id == song.id
                            else it.title.equals(song.title, ignoreCase = true)
                        }
                        if (idx >= 0) musicVm.playPlaylistSongs(songs, idx)
                    }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    if (spinning) "❚❚ Läuft" else "▶ Abspielen",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                if (liked) "♥" else "♡",
                color = if (liked) Color(0xFFFF5C7A) else Color(0xFFB9B9C6),
                fontSize = 22.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { if (song.id != null) musicVm.toggleLike(result) }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
            Box {
                Text(
                    "+",
                    color = Color(0xFFB9B9C6),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showPlaylists = true }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                DropdownMenu(
                    expanded = showPlaylists,
                    onDismissRequest = { showPlaylists = false }
                ) {
                    if (ui.playlists.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Keine Playlist") },
                            onClick = { showPlaylists = false }
                        )
                    } else {
                        ui.playlists.keys.forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    if (song.id != null) musicVm.addToPlaylist(name, result)
                                    showPlaylists = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    return true
}
