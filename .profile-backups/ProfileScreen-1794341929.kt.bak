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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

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
        TabRow(selectedTabIndex = selectedTab) {
            listOf("Gelikte Videos", "Bibliothek", "Playlists", "Konto")
                .forEachIndexed { index, title ->
                    Tab(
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
            3 -> AccountTab(viewModel)
        }
    }
}

@Composable
fun AccountTab(viewModel: ChatViewModel) {
    val scope = rememberCoroutineScope()
val uiState by viewModel.state.collectAsState()
    var profile by remember { mutableStateOf<JSONObject?>(null) }
    var newName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        loading = true
        try {
            profile = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ServerApi.getProfile((uiState.authToken ?: "")) }
            newName = profile?.optString("displayName") ?: ""
        } catch (e: Exception) {
            message = "${e.javaClass.simpleName}: ${e.message ?: "Keine weiteren Details"}"
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Konto", style = MaterialTheme.typography.titleLarge)

        if (loading) {
            CircularProgressIndicator()
        }

        profile?.let { p ->
            Text("E-Mail: " + p.optString("email"))
            Text("@Name: " + (p.optJSONArray("handles")?.let { arr -> (0 until arr.length()).joinToString(", ") { arr.optString(it) } } ?: ""))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Anzeigename") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        try {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ServerApi.updateDisplayName((uiState.authToken ?: ""), newName) }
                            profile = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ServerApi.getProfile((uiState.authToken ?: "")) }
                            message = "Anzeigename geändert"
                        } catch (e: Exception) {
                            message = "${e.javaClass.simpleName}: ${e.message ?: "Keine weiteren Details"}"
                        }
                        loading = false
                    }
                },
                enabled = !loading
            ) {
                Text("Speichern")
            }
        }

        if (message.isNotEmpty()) {
            Text(message)
        }
    }
}
