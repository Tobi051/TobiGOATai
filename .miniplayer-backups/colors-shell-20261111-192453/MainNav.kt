package de.du.tobigoatai

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tobigoatai.ui.music.MiniMusicPlayer
import com.tobigoatai.ui.music.MusicViewModel

@Composable
fun MainNav(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    val selected = state.selectedTab

    val musicViewModel: MusicViewModel = viewModel()

    Scaffold(
        bottomBar = {
            Column {
                MiniMusicPlayer(
                    viewModel = musicViewModel,
                    onOpenMusic = {
                        viewModel.setTab("MUSIC")
                    },
                    onOpenSongSearch = {
                        musicViewModel.openSongSearch()
                    }
                )

                GlassBottomNav(
                    selected = selected,
                    onSelect = { viewModel.setTab(it) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selected) {
                "AI" -> ChatScreen(viewModel)
                "MUSIC" -> VideoFeedScreen(musicViewModel)
                "PLUS" -> Text("Plus kommt später")
                "CHAT" -> Text("Chat kommt später")
                "PROFILE" -> ProfileScreen(viewModel)
                else -> ChatScreen(viewModel)
            }
        }
    }
}
