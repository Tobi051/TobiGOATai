package de.du.tobigoatai

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tobigoatai.ui.music.MusicScreen

@Composable
fun MainNav(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    val selected = state.selectedTab

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selected == "AI",
                    onClick = { viewModel.setTab("AI") },
                    icon = { Text("AI") },
                    label = null
                )

                NavigationBarItem(
                NavigationBarItem(
                    selected = selected == "MUSIC",
                    onClick = { viewModel.setTab("MUSIC") },
                    icon = {
                        Box(
                            modifier = Modifier.pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        viewModel.setTab("MUSIC")
                                        FeedRefresh.counter.value++
                                    }
                                )
                            }
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "Musik"
                            )
                        }
                    },
                    label = null
                )

                NavigationBarItem(
                    selected = selected == "PLUS",
                    onClick = { viewModel.setTab("PLUS") },
                    icon = {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = "Plus"
                        )
                    },
                    label = null
                )

                NavigationBarItem(
                    selected = selected == "CHAT",
                    onClick = { viewModel.setTab("CHAT") },
                    icon = {
                        Icon(
                            Icons.Filled.Chat,
                            contentDescription = "Chat"
                        )
                    },
                    label = null
                )

                NavigationBarItem(
                    selected = selected == "PROFILE",
                    onClick = { viewModel.setTab("PROFILE") },
                    icon = {
                        Icon(
                            Icons.Filled.Person,
                            contentDescription = "Profil"
                        )
                    },
                    label = null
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
                "MUSIC" -> VideoFeedScreen()
                "PLUS" -> Text("Plus kommt später")
                "CHAT" -> Text("Chat kommt später")
                "PROFILE" -> ProfileScreen()
                else -> ChatScreen(viewModel)
            }
        }
    }
}
