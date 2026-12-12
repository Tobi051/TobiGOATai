package de.du.tobigoatai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object PendingChat {
    val peerId = MutableStateFlow<String?>(null)
    fun consume(): String? = peerId.value.also { peerId.value = null }
}

object PushTokens {
    fun report(context: Context, fcmToken: String) {
        val auth = ServerApi.authToken ?: return
        Thread {
            try {
                val conn = URL(ServerApi.baseUrl + "/api/devices")
                    .openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Authorization", "Bearer $auth")
                conn.doOutput = true
                val body = "{\"token\":\"$fcmToken\",\"platform\":\"android\"}"
                OutputStreamWriter(conn.outputStream).use { it.write(body) }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {
            }
        }.start()
    }
}

class PushService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        PushTokens.report(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val peerId = message.data["peerId"].orEmpty()
        val title = message.notification?.title ?: "Neue Nachricht"
        val body = message.notification?.body ?: "Du hast eine neue Nachricht."
        Thread {
            if (peerId.isNotBlank() && isPeerBlocked(peerId)) return@Thread
            showNotification(peerId, title, body)
        }.start()
    }

    private fun isPeerBlocked(peerId: String): Boolean {
        return try {
            val token = getSharedPreferences("tobigoatai", Context.MODE_PRIVATE).getString("authToken", null)
            if (token.isNullOrBlank()) return false
            val arr = ServerApi.getBlocked(token).optJSONArray("blocked") ?: return false
            for (i in 0 until arr.length()) {
                if (arr.getJSONObject(i).optString("id") == peerId) return true
            }
            false
        } catch (_: Exception) { false }
    }

    private fun showNotification(peerId: String, title: String, body: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "messages", "Nachrichten", NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("chatPeerId", peerId)
        }
        val pending = PendingIntent.getActivity(
            this, peerId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, "messages")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(peerId.hashCode(), notification)
    }
}
