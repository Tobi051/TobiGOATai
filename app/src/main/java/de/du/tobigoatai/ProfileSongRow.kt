package de.du.tobigoatai

import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val RowTextMain: androidx.compose.ui.graphics.Color get() = lc(0xFFF4F4F8)
private val RowTextMuted: androidx.compose.ui.graphics.Color get() = lc(0xFF9A9AA8)
private val RowButtonBg: androidx.compose.ui.graphics.Color get() = lc(0xFF22222C)

data class ProfileSong(
    val id: String,
    val title: String,
    val artist: String,
    val coverUrl: String
)

fun LazyGridScope.profileSongRows(
    songs: List<ProfileSong>,
    onSongClick: (ProfileSong) -> Unit,
    onPlayClick: (ProfileSong) -> Unit,
    onShareClick: (ProfileSong) -> Unit,
    onDownloadClick: ((ProfileSong) -> Unit)? = null,
    downloadedIds: Set<String> = emptySet(),
    busyId: String? = null,
    onQueueNext: ((ProfileSong) -> Unit)? = null,
    onQueueEnd: ((ProfileSong) -> Unit)? = null
) {
    items(
        items = songs,
        key = { it.id },
        span = { GridItemSpan(maxLineSpan) }
    ) { song ->
        ProfileSongRow(
            song = song,
            onClick = { onSongClick(song) },
            onPlayClick = { onPlayClick(song) },
            onShareClick = { onShareClick(song) },
            onDownloadClick = onDownloadClick?.let { cb -> { cb(song) } },
            isDownloaded = song.id in downloadedIds,
            isBusy = busyId == song.id,
            onQueueNext = onQueueNext?.let { cb -> { cb(song) } },
            onQueueEnd = onQueueEnd?.let { cb -> { cb(song) } }
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ProfileSongRow(
    song: ProfileSong,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    onShareClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    isDownloaded: Boolean = false,
    isBusy: Boolean = false,
    onQueueNext: (() -> Unit)? = null,
    onQueueEnd: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onQueueNext != null || onQueueEnd != null) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(tr("Als Nächstes spielen")) },
                    onClick = { menuOpen = false; onQueueNext?.invoke() }
                )
                DropdownMenuItem(
                    text = { Text(tr("Ans Ende der Warteschlange")) },
                    onClick = { menuOpen = false; onQueueEnd?.invoke() }
                )
            }
        }
        AsyncImage(
            model = song.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RowButtonBg)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = RowTextMain,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                color = RowTextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onDownloadClick != null) {
            IconButton(
                onClick = { if (!isDownloaded && !isBusy) onDownloadClick() },
                modifier = Modifier.size(44.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isDownloaded) fg() else RowButtonBg),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isBusy -> androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = fg()
                        )
                        isDownloaded -> Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Geladen",
                            tint = inv(),
                            modifier = Modifier.size(20.dp)
                        )
                        else -> Icon(
                            imageVector = com.tobigoatai.ui.music.DownloadIcons.Download,
                            contentDescription = "Herunterladen: ${song.title}",
                            tint = fg(),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
        IconButton(onClick = onShareClick, modifier = Modifier.size(44.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(RowButtonBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Send,
                    contentDescription = "Teilen: ${song.title}",
                    tint = fg(),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        IconButton(onClick = onPlayClick, modifier = Modifier.size(44.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(RowButtonBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Abspielen: ${song.title}",
                    tint = fg(),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
