package de.du.tobigoatai

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tobigoatai.ui.music.MusicViewModel

private data class SharedSong(val title: String, val artist: String, val id: String?)

private fun parseSharedSong(text: String): SharedSong? {
    val first = text.lineSequence().firstOrNull()?.trim() ?: return null
    val prefix = "Schau dir diesen Song an:"
    if (!first.startsWith(prefix, ignoreCase = true) && !text.contains("#song:")) return null
    val body = if (first.startsWith(prefix, ignoreCase = true)) first.removePrefix(prefix).trim() else first
    val sep = body.indexOf('–').let { if (it > 0) it else body.indexOf(" - ") }
    val title = if (sep > 0) body.substring(0, sep).trim() else body
    val artist = if (sep > 0) body.substring(sep + (if (body[sep] == '–') 1 else 3)).trim() else ""
    val id = Regex("#song:([A-Za-z0-9_-]+)").find(text)?.groupValues?.getOrNull(1)
    return SharedSong(title.ifBlank { "Song" }, artist, id)
}

@Composable
private fun VinylDisc(label: String, angle: Float, modifier: Modifier = Modifier) {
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
            for (i in 1..15) {
                drawCircle(
                    Color.White.copy(alpha = 0.05f),
                    radius = r * (0.45f + i * 0.033f),
                    style = Stroke(width = 1.2f)
                )
            }
            drawCircle(Color(0xFF17171F), radius = r * 0.40f)
            drawCircle(brush = labelBrush, radius = r * 0.32f)
            drawCircle(Color(0xFF0B0B0F), radius = r * 0.035f)
        }
        Text(
            label.trim().take(2).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
    }
}

@Composable
fun SharedSongCard(text: String, modifier: Modifier = Modifier): Boolean {
    val song = remember(text) { parseSharedSong(text) } ?: return false
    val musicVm: MusicViewModel = viewModel()
    val ui by musicVm.uiState.collectAsState()

    val isCurrent = song.id != null && ui.currentPlayingId == song.id
    val spinning = isCurrent && ui.isPlaying
    val transition = rememberInfiniteTransition(label = "vinyl")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "vinylAngle"
    )

    Column(
        modifier
            .width(210.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF12121A))
            .clickable {
                val songs = ui.likedSongs
                val idx = songs.indexOfFirst {
                    if (song.id != null) it.id == song.id
                    else it.title.equals(song.title, ignoreCase = true)
                }
                if (idx >= 0) musicVm.playPlaylistSongs(songs, idx)
            }
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VinylDisc(
            label = song.title,
            angle = if (spinning) angle else 0f,
            modifier = Modifier.size(150.dp)
        )
        Spacer(Modifier.height(10.dp))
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
        Spacer(Modifier.height(6.dp))
        Text(
            if (spinning) "❚❚ Läuft" else "▶ Abspielen",
            color = Color(0xFF7C6CFF),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
    return true
}
