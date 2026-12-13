package de.du.tobigoatai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun ShareVideoSheet(
    video: VideoItem,
    token: String,
    onDismiss: () -> Unit,
    onSend: (peerId: String, text: String) -> Unit
) {
    var friends by remember { mutableStateOf<List<ShareFriend>>(emptyList()) }

    LaunchedEffect(token) {
        friends = withContext(Dispatchers.IO) {
            runCatching { loadFriends(token) }.getOrDefault(emptyList())
        }
    }

    val baseText = "Schau dir dieses Video an: https://youtu.be/${video.videoId}"

    ShareSheet(
        friends = friends,
        shareTitle = video.artist.ifBlank { "Video" },
        shareTypeLabel = "Video",
        thumbnailUrl = "https://img.youtube.com/vi/${video.videoId}/hqdefault.jpg",
        onDismiss = onDismiss,
        onSend = { friendIds, message ->
            val text = buildString {
                append(baseText)
                if (message.isNotBlank()) append("\n\n").append(message)
            }
            friendIds.forEach { id -> onSend(id, text) }
            onDismiss()
        }
    )
}

private fun loadFriends(token: String): List<ShareFriend> {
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
