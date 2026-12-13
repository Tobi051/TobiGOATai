package de.du.tobigoatai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tobigoatai.ui.music.MiniMusicPlayer
import com.tobigoatai.ui.music.MusicViewModel

@Composable
fun MainNav(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    val selected = state.selectedTab
    var showExitDialog by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? android.app.Activity

    BackHandler {
        if (selected == "CHAT") {
            showExitDialog = true
        } else {
            viewModel.setTab("CHAT")
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(tr("App schliessen?")) },
            text = { Text(tr("Moechtest du TobiGOATai wirklich beenden?")) },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    activity?.finish()
                }) { Text(tr("Ja")) }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text(tr("Nein")) }
            }
        )
    }

    val musicViewModel: MusicViewModel = viewModel()

    val imeOpen = WindowInsets.ime
        .getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    val hideBar = imeOpen && selected == "CHAT"

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        bottomBar = {
            if (!hideBar) Column(
                modifier = Modifier
                    .background(androidx.compose.ui.graphics.Color.Black)
            ) {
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
    ) { scaffoldPadding ->
        val padding = if (hideBar) {
            PaddingValues(
                top = scaffoldPadding.calculateTopPadding()
            )
        } else scaffoldPadding
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            when (selected) {
                "AI" -> AiScreen(viewModel)
                "MUSIC" -> ForceDark { VideoFeedScreen(musicViewModel) }
                "PLUS" -> Text(tr("Plus kommt später"))
                "CHAT" -> MessagesScreen(viewModel)
                "PROFILE" -> ProfileScreen(viewModel)
                else -> AiThemed { ChatScreen(viewModel) }
            }
        }
    }
    ProfilePlaylistOverlay(musicViewModel)
    PlaylistViewerOverlay(musicViewModel)
    }
}