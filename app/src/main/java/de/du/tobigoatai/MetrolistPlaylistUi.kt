package de.du.tobigoatai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tobigoatai.ui.music.DownloadIcons
import com.tobigoatai.ui.music.SavedSong

private val MBg: androidx.compose.ui.graphics.Color get() = lc(0xFF0B0B10)
private val MText: androidx.compose.ui.graphics.Color get() = lc(0xFFF4F4F8)
private val MMuted: androidx.compose.ui.graphics.Color get() = lc(0xFF9A9AA8)
private val MBtn: androidx.compose.ui.graphics.Color get() = lc(0xFF22222C)

data class PlTile(val id: String, val title: String, val subtitle: String, val cover: String)

@Composable
fun MetrolistPlaylistTile(item: PlTile, onClick: () -> Unit, onMenuClick: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp)).background(MBtn),
            contentAlignment = Alignment.Center
        ) {
            if (item.cover.isNotBlank()) {
                AsyncImage(
                    model = item.cover, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MMuted,
                    modifier = Modifier.size(40.dp))
            }
        }
        Text(item.title, color = MText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp))
        Text(item.subtitle, color = MMuted, fontSize = 12.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
    }
}

@Composable
fun PlaylistHeader(
    title: String,
    songs: List<SavedSong>,
    isDl: Boolean,
    missingCount: Int,
    downloading: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onDownloadAll: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.fillMaxWidth(0.62f).aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp)).background(MBtn),
            contentAlignment = Alignment.Center
        ) {
            val cover = songs.firstOrNull()?.thumbnail
            if (!cover.isNullOrBlank()) {
                AsyncImage(
                    model = cover, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MMuted,
                    modifier = Modifier.size(56.dp))
            }
        }
        Text(title, color = MText, fontSize = 24.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 16.dp))
        Text(songs.size.toString() + " Songs", color = MMuted, fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp))
        if (songs.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Button(
                    onClick = onShuffle,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MBtn, contentColor = MText)
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Zufall"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onPlay,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MText, contentColor = MBg)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Alle abspielen"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!isDl && missingCount > 0) {
                Button(
                    onClick = onDownloadAll,
                    enabled = !downloading,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 44.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MBtn, contentColor = MText)
                ) {
                    Icon(DownloadIcons.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Alle herunterladen (") + missingCount + ")", fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
