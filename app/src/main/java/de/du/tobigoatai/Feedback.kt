package de.du.tobigoatai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.material.icons.filled.Delete

object Admin {
    const val USERNAME = "admin"

    fun isAdmin(username: String): Boolean =
        username.trim().equals(USERNAME, ignoreCase = true)
}

enum class FeedbackType(val title: String, val tag: String) {
    FEEDBACK("Feedback", "feedback"),
    REQUEST("Funktionswunsch", "request")
}

@Composable
fun FeedbackDialog(type: FeedbackType, username: String, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(type.title + " senden") },
        text = {
            if (done) {
                Text(tr("Danke! Deine Nachricht ist beim Team angekommen."))
            } else {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = {
                        Text(
                            if (type == FeedbackType.REQUEST)
                                "Welche Funktion wünschst du dir?"
                            else "Deine Nachricht"
                        )
                    },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (!done) {
                TextButton(
                    enabled = text.isNotBlank() && !sending,
                    onClick = {
                        sending = true
                        val data = hashMapOf(
                            "text" to text.trim(),
                            "type" to type.tag,
                            "username" to username.ifBlank { "anonym" },
                            "created" to FieldValue.serverTimestamp()
                        )
                        FirebaseFirestore.getInstance().collection("feedback")
                            .add(data)
                            .addOnCompleteListener { task ->
                                sending = false
                                if (task.isSuccessful) done = true
                            }
                    }
                ) { Text(if (sending) "Senden..." else "Senden") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Schließen")) }
        }
    )
}

data class FeedbackItem(
    val id: String,
    val text: String,
    val isRequest: Boolean,
    val username: String,
    val created: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminInboxScreen(onBack: () -> Unit) {
    var items by remember { mutableStateOf<List<FeedbackItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        items = withContext(Dispatchers.IO) { fetchFeedbackFromServer() }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Feedback & Wünsche")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                }
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                items.isEmpty() -> Text(
                    tr("Noch keine Einträge."),
                    Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> LazyColumn {
                    items(items) { item ->
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        if (item.isRequest) "Wunsch" else "Feedback",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            item.username,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 13.sp
                                        )
                                        IconButton(onClick = {
                                            FirebaseFirestore.getInstance().collection("feedback")
                                                .document(item.id).delete()
                                            items = items.filter { it.id != item.id }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Löschen")
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(item.text)
                                if (item.created > 0L) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMAN)
                                            .format(Date(item.created)),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


private fun fetchFeedbackFromServer(): List<FeedbackItem> {
    val url = URL("https://tobigoatai-server.onrender.com/api/admin/feedback")
    val conn = url.openConnection() as HttpURLConnection
    conn.requestMethod = "GET"
    conn.connectTimeout = 15000
    conn.readTimeout = 20000
    return try {
        if (conn.responseCode !in 200..299) return emptyList()
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        parseFeedback(body)
    } catch (e: Exception) {
        emptyList()
    } finally {
        conn.disconnect()
    }
}

private fun parseFeedback(body: String): List<FeedbackItem> {
    val arr: JSONArray = if (body.trimStart().startsWith("[")) {
        JSONArray(body)
    } else {
        val obj = JSONObject(body)
        obj.optJSONArray("feedback")
            ?: obj.optJSONArray("items")
            ?: obj.optJSONArray("data")
            ?: JSONArray()
    }
    val list = mutableListOf<FeedbackItem>()
    for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        list.add(
            FeedbackItem(
                id = o.optString("id", ""),
                text = o.optString("text", ""),
                isRequest = o.optString("type") == "request",
                username = o.optString("username", "anonym"),
                created = parseCreated(o.opt("created"))
            )
        )
    }
    return list.sortedByDescending { it.created }
}

private fun parseCreated(v: Any?): Long = when (v) {
    is Number -> v.toLong()
    is String -> v.toLongOrNull() ?: runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(v.take(19))?.time
    }.getOrNull() ?: 0L
    is JSONObject -> when {
        v.has("_seconds") -> v.optLong("_seconds") * 1000
        v.has("seconds") -> v.optLong("seconds") * 1000
        else -> 0L
    }
    else -> 0L
}