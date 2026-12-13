package de.du.tobigoatai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlaylistSheet(
    videoId: String,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val sheet = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun close(savedAs: String?) {
        scope.launch {
            runCatching { sheet.hide() }
            if (savedAs != null) onSaved(savedAs) else onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Zu Playlist hinzufuegen", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))

            if (creating) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it; error = null },
                    label = { Text("Name der Video-Playlist") },
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { creating = false; error = null }) { Text("Abbrechen") }
                    Button(onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isBlank()) {
                            error = "Bitte einen Namen eingeben."
                        } else {
                            val ok = runCatching {
                                VideoPlaylistStore.createWithVideo(
                                    trimmed,
                                    VideoPlaylistEntry(videoId, "")
                                )
                            }.getOrDefault(false)
                            if (ok) close(trimmed) else error = "Playlist konnte nicht erstellt werden."
                        }
                    }) { Text("Erstellen") }
                }
            } else {
                TextButton(onClick = { creating = true; error = null }) { Text("+ Neue Playlist") }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(VideoPlaylistStore.playlists.keys.toList()) { name ->
                        ListItem(
                            headlineContent = { Text(name) },
                            supportingContent = { Text("${VideoPlaylistStore.playlists[name]?.size ?: 0} Videos") },
                            modifier = Modifier.clickable {
                                if (VideoPlaylistStore.addToPlaylist(name, VideoPlaylistEntry(videoId, ""))) {
                                    close(name)
                                }
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
