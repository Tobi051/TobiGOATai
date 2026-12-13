package de.du.tobigoatai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlaylistSheet(
    videoId: String,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val sheet = rememberModalBottomSheetState()
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Zu Playlist hinzufuegen", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))

            if (creating) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name der Video-Playlist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { creating = false }) { Text("Abbrechen") }
                    Button(onClick = {
                        if (VideoPlaylistStore.create(newName)) {
                            VideoPlaylistStore.addToPlaylist(newName.trim(), VideoPlaylistEntry(videoId, ""))
                            onSaved(newName.trim())
                            onDismiss()
                        }
                    }) { Text("Erstellen") }
                }
            } else {
                TextButton(onClick = { creating = true }) { Text("+ Neue Playlist") }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(VideoPlaylistStore.playlists.keys.toList()) { name ->
                        ListItem(
                            headlineContent = { Text(name) },
                            supportingContent = { Text("${VideoPlaylistStore.playlists[name]?.size ?: 0} Videos") },
                            modifier = Modifier.clickable {
                                if (VideoPlaylistStore.addToPlaylist(name, VideoPlaylistEntry(videoId, ""))) {
                                    onSaved(name)
                                    onDismiss()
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
