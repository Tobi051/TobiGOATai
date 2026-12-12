package de.du.tobigoatai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tobigoatai.ui.music.MiniMusicPlayer
import com.tobigoatai.ui.music.MusicViewModel
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tobigoatai.ui.music.SavedSong
import com.tobigoatai.ui.music.VinylCover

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

    Box(Modifier.fillMaxSize().background(themeColor("feed_bg"))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            ) {
                IconButton(onClick = { PlaylistViewerState.close() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = themeColor("feed_text"))
                }
                Text(
                    title,
                    color = themeColor("feed_text"),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { musicViewModel.playPlaylistSongs(songs, 0, false) },
                    enabled = songs.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Playlist abspielen")
                }
                Button(
                    onClick = { musicViewModel.playPlaylistSongs(songs, 0, true) },
                    enabled = songs.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Mix")
                }
            }
            Spacer(Modifier.height(8.dp))
            if (songs.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Keine Songs in dieser Playlist.", color = themeColor("feed_text"))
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
                        ) {
                            VinylCover(
                                model = song.thumbnail,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    color = themeColor("feed_text"),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    song.artist,
                                    color = themeColor("feed_text").copy(alpha = 0.65f),
                                    fontSize = 12.sp
                                )
                            }
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = themeColor("feed_text"))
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
