package com.tobigoatai.ui.music
import de.du.tobigoatai.tr
import com.tobigoatai.data.Playlist

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tobigoatai.data.Song

@Composable
fun PlaylistPickerDialog(
    playlists: List<Playlist>,
    song: Song,
    onDismiss: () -> Unit,
    onAddToPlaylist: (Playlist, Song) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Zu Playlist hinzufügen")) },
        text = {
            Column {
                if (playlists.isEmpty()) {
                    Text(tr("Noch keine Playlists"))
                } else {
                    playlists.forEach { playlist ->
                        val alreadyInPlaylist = playlist.songs.any { it.id == song.id }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = playlist.name,
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(onClick = {
                                if (!alreadyInPlaylist) {
                                    onAddToPlaylist(playlist, song)
                                }
                            }) {
                                Icon(
                                    imageVector = if (alreadyInPlaylist) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = if (alreadyInPlaylist) "Bereits hinzugefügt" else "Hinzufügen"
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Schließen"))
            }
        }
    )
}
