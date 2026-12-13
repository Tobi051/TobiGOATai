package de.du.tobigoatai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSongSheet(
    titleSong: String,
    artistSong: String,
    songId: String = "",
    songArt: String = "",
    token: String,
    onDismiss: () -> Unit,
    onResult: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    val sheet = rememberModalBottomSheetState()
    var friends by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Pair<String, String>?>(null) }
    var message by remember { mutableStateOf("") }
    val SONGTAG = if (songId.isNotBlank()) "\n#song:$songId" else ""
    val SONGART = if (songArt.isNotBlank()) "\n#art:$songArt" else ""

    LaunchedEffect(token) {
        friends = withContext(Dispatchers.IO) {
            runCatching { loadFriendsForSong(token) }.getOrDefault(emptyList())
        }
    }

    val filtered = friends.filter { query.isBlank() || it.second.contains(query, ignoreCase = true) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Song teilen", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Text(titleSong.ifBlank { "Song" }, fontWeight = FontWeight.SemiBold)
            Text(artistSong, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("Freund suchen") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                items(filtered) { friend ->
                    ListItem(
                        headlineContent = { Text(friend.second.ifBlank { friend.first }) },
                        modifier = Modifier.selectable(
                            selected = selected?.first == friend.first,
                            onClick = { selected = friend }
                        )
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = message, onValueChange = { message = it },
                label = { Text("Nachricht (optional)") }, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val peer = selected ?: return@Button
                    val text = buildString {
                        append("Schau dir diesen Song an: ")
                        append(titleSong)
                        if (artistSong.isNotBlank()) append(" – ").append(artistSong)
                        if (message.isNotBlank()) append("\n\n").append(message)
                        append(SONGTAG)
                        append(SONGART)
                    }
                    scope.launch {
                        try {
                            val owner = ownerIdFromJwt(token)
                            if (token.isBlank() || owner.isBlank()) {
                                onResult("Teilen: Token/Nutzer fehlt")
                            } else {
                                val res = withContext(Dispatchers.IO) {
                                    LocalChatStore(context, owner).use { it.queueOutgoing(peer.first, text) }
                                    ChatTransport.sync(context, owner, peer.first, token, activePeerId = null)
                                }
                                onResult(if (res.sent > 0) "Geteilt (${res.sent})" else "Nicht gesendet (0)")
                            }
                        } catch (e: Exception) {
                            onResult("Teilen fehlgeschlagen: ${e.message}")
                        }
                    }
                    onDismiss()
                },
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Senden") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun loadFriendsForSong(token: String): List<Pair<String, String>> {
    val conn = URL(ServerApi.baseUrl + "/api/friends").openConnection() as HttpURLConnection
    conn.setRequestProperty("Authorization", "Bearer $token")
    conn.connectTimeout = 5000
    conn.readTimeout = 5000
    val text = conn.inputStream.bufferedReader().readText()
    conn.disconnect()
    val arr = JSONObject(text).optJSONArray("friends") ?: return emptyList()
    val out = mutableListOf<Pair<String, String>>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val id = item.optString("id")
        if (id.isNotBlank()) out.add(id to item.optString("displayName"))
    }
    return out
}
