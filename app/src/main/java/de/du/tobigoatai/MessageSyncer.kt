package de.du.tobigoatai

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object MessageSyncer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    @Volatile
    var activePeerId: String? = null

    fun start(context: Context) {
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                try {
                    tick(context.applicationContext)
                } catch (_: Exception) {
                }
                delay(5000)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private fun ownerIdFromToken(token: String): String = try {
        val payload = token.split(".").getOrNull(1).orEmpty()
        val decoded = Base64.decode(
            payload,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        JSONObject(String(decoded, Charsets.UTF_8)).optString("id")
    } catch (_: Exception) {
        ""
    }

    private fun tick(context: Context) {
        val token = ServerApi.authToken ?: return
        val ownerId = ownerIdFromToken(token)
        if (ownerId.isBlank()) return

        val friends = fetchFriends(token)
        if (friends.isEmpty()) return

        for (friend in friends) {
            val result = try {
                ChatTransport.sync(
                    context,
                    ownerId,
                    friend.first,
                    token,
                    activePeerId = activePeerId
                )
            } catch (_: Exception) {
                continue
            }

            if (result.received > 0 && friend.first != activePeerId) {
                Notifier.show(
                    context,
                    friend.first,
                    friend.second,
                    "Du hast eine neue Nachricht."
                )
            }
        }
    }

    private fun fetchFriends(token: String): List<Pair<String, String>> {
        val conn = URL(ServerApi.baseUrl + "/api/friends")
            .openConnection() as HttpURLConnection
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
}

object Notifier {
    fun show(context: Context, peerId: String, name: String, text: String) {
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                android.app.NotificationChannel(
                    "messages",
                    "Nachrichten",
                    android.app.NotificationManager.IMPORTANCE_HIGH
                )
            )
        }

        val intent = android.content.Intent(context, MainActivity::class.java).apply {
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("chatPeerId", peerId)
        }
        val pending = android.app.PendingIntent.getActivity(
            context,
            peerId.hashCode(),
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                android.app.PendingIntent.FLAG_IMMUTABLE
        )

        val notification = androidx.core.app.NotificationCompat.Builder(context, "messages")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (name.isBlank()) "Neue Nachricht" else name)
            .setContentText(text.ifBlank { "Du hast eine neue Nachricht." })
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(peerId.hashCode(), notification)
    }
}
