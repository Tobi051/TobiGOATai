package de.du.tobigoatai
import androidx.compose.runtime.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LikedVideosProfileScreen(viewModel: ChatViewModel) {
    val liked = LikedVideosStore.likedIds.value

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Deine gelikten Videos",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )

            IconButton(onClick = viewModel::openSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Einstellungen")
            }
        }

        if (liked.isEmpty()) {
            Text("Noch keine Videos gelikt. Tippe im Musik-Tab doppelt auf ein Video oder nutze das Herz rechts.")
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(liked.toList().reversed()) { entry ->
                    val parts = entry.split("|")
                    val id = parts.getOrElse(0) { "" }
                    val artist = parts.getOrElse(1) { "Unbekannt" }
                    val views = parts.getOrElse(2) { "" }
                    val date = parts.getOrElse(3) { "" }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist, style = MaterialTheme.typography.titleMedium)
                                Text("$views • $date", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { LikedVideosStore.remove(id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Entfernen")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(viewModel: ChatViewModel) {
    val musicViewModel: com.tobigoatai.ui.music.MusicViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel()
    val musicState by musicViewModel.uiState.collectAsState()
    var selectedTab by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        androidx.compose.material3.TabRow(selectedTabIndex = selectedTab) {
            listOf("Gelikte Videos", "Bibliothek", "Playlists")
                .forEachIndexed { index, title ->
                    androidx.compose.material3.Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
        }

        when (selectedTab) {
            0 -> LikedVideosProfileScreen(viewModel)
            1 -> com.tobigoatai.ui.music.LibraryTab(
                musicState, musicViewModel
            )
            2 -> com.tobigoatai.ui.music.PlaylistsTab(
                musicState, musicViewModel
            )
        }
    }
}
