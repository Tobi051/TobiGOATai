package de.du.tobigoatai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tobigoatai.ui.music.MiniMusicPlayer
import com.tobigoatai.ui.music.MusicViewModel
import com.tobigoatai.ui.music.SavedSong

private val VBg = Color(0xFF0B0B10)
private val VText = Color(0xFFF4F4F8)
private val VMuted = Color(0xFF9A9AA8)
private val VBtn = Color(0xFF22222C)

object PlaylistViewerState {
    var title by mutableStateOf<String?>(null)
        private set
    var songs by mutableStateOf<List<SavedSong>>(emptyList())
        private set
    fun open(t: String, s: List<SavedSong>) { title = t; songs = s }
    fun close() { title = null }
}

@Composable
fun PlaylistViewerOverlay(musicViewModel: MusicViewModel) {
    val title = PlaylistViewerState.title ?: return
    val songs = PlaylistViewerState.songs
    BackHandler { PlaylistViewerState.close() }

    Box(Modifier.fillMaxSize().background(VBg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            ) {
                IconButton(onClick = { PlaylistViewerState.close() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = VText)
                }
                Text(
                    title,
                    color = VText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { musicViewModel.playPlaylistSongs(songs, 0, false) },
                    enabled = songs.isNotEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VText, contentColor = VBg)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Playlist abspielen", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { musicViewModel.playPlaylistSongs(songs, 0, true) },
                    enabled = songs.isNotEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VBtn, contentColor = VText)
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mix", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (songs.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Keine Songs in dieser Playlist.", color = VMuted)
                }
            } else {
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(songs) { index, song ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { musicViewModel.playPlaylistSongs(songs, index, false) }
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .height(56.dp)
                        ) {
                            AsyncImage(
                                model = song.thumbnail,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VBtn)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    color = VText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    song.artist,
                                    color = VMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { musicViewModel.playPlaylistSongs(songs, index, false) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(VBtn),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = "Abspielen: ${song.title}",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            MiniMusicPlayer(
                viewModel = musicViewModel,
                onOpenMusic = { PlaylistViewerState.close() },
                onOpenSongSearch = { musicViewModel.openSongSearch() }
            )
        }
    }
}
