package de.du.tobigoatai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
    var friends by remember { mutableStateOf<List<ShareFriend>>(emptyList()) }

    LaunchedEffect(token) {
        friends = withContext(Dispatchers.IO) {
            runCatching { loadSongFriends(token) }.getOrDefault(emptyList())
        }
    }

    val baseText = buildString {
        append("Schau dir diesen Song an: ")
        append(titleSong)
        if (artistSong.isNotBlank()) append(" – ").append(artistSong)
        if (songId.isNotBlank()) append("\n#song:").append(songId)
        if (songArt.isNotBlank()) append("\n#art:").append(songArt)
    }

    ShareSheet(
        friends = friends,
        shareTitle = titleSong.ifBlank { "Song" },
        shareTypeLabel = "Song",
        thumbnailUrl = songArt,
        onDismiss = onDismiss,
        onSend = { friendIds, message ->
            val text = buildString {
                append(baseText)
                if (message.isNotBlank()) append("\n\n").append(message)
            }
            scope.launch {
                try {
                    val owner = ownerIdFromJwt(token)
                    if (token.isBlank() || owner.isBlank()) {
                        onResult("Teilen: Token/Nutzer fehlt")
                    } else {
                        var sent = 0
                        withContext(Dispatchers.IO) {
                            friendIds.forEach { peer ->
                                runCatching {
                                    LocalChatStore(context, owner).use { it.queueOutgoing(peer, text) }
                                    ChatTransport.sync(context, owner, peer, token, activePeerId = null)
                                }.onSuccess { r -> sent += r.sent }
                            }
                        }
                        onResult(if (sent > 0) "Gesendet ($sent)" else "Nicht gesendet (0)")
                    }
                } catch (e: Exception) {
                    onResult("Teilen fehlgeschlagen: ${e.message}")
                }
            }
            onDismiss()
        }
    )
}

private fun loadSongFriends(token: String): List<ShareFriend> {
    val conn = URL(ServerApi.baseUrl + "/api/friends").openConnection() as HttpURLConnection
    conn.setRequestProperty("Authorization", "Bearer $token")
    conn.connectTimeout = 5000
    conn.readTimeout = 5000
    val text = conn.inputStream.bufferedReader().readText()
    conn.disconnect()
    val arr = JSONObject(text).optJSONArray("friends") ?: return emptyList()
    val out = mutableListOf<ShareFriend>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val id = item.optString("id")
        if (id.isBlank()) continue
        val name = item.optString("displayName").ifBlank { id }
        val avatar = item.optString("avatarUrl").takeIf { it.isNotBlank() }
        out.add(ShareFriend(id = id, name = name, avatarUrl = avatar))
    }
    return out
}
