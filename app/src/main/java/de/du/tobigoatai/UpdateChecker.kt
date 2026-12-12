package de.du.tobigoatai

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

data class ReleaseInfo(val tag: String, val name: String, val apkUrl: String)

object UpdateChecker {
    private const val REPO = "Tobi051/TobiGOATai"
    private const val PREFS = "update_prefs"
    private const val KEY = "lastTag"

    suspend fun fetchLatest(): ReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://api.github.com/repos/$REPO/releases?per_page=1")
            val conn = url.openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "TobE-Updater")
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONArray(body)
            if (arr.length() == 0) return@withContext null
            val rel = arr.getJSONObject(0)
            val tag = rel.optString("tag_name", "")
            if (tag.isBlank()) return@withContext null
            val assets = rel.optJSONArray("assets") ?: return@withContext null
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name", "").endsWith(".apk", true)) {
                    apkUrl = a.optString("browser_download_url", null)
                    break
                }
            }
            if (apkUrl.isNullOrBlank()) return@withContext null
            ReleaseInfo(tag, rel.optString("name", tag), apkUrl)
        } catch (_: Throwable) {
            null
        }
    }

    fun shouldPrompt(context: Context, tag: String): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "")
        return tag != last
    }

    fun markPrompted(context: Context, tag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
    }

    private fun today(): String =
        java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())

    fun shouldAutoCheck(context: Context): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("lastAutoCheck", "")
        return last != today()
    }

    fun markAutoChecked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("lastAutoCheck", today()).apply()
    }

    fun download(context: Context, info: ReleaseInfo) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(info.apkUrl)).apply {
            setTitle("TobE ${info.tag}")
            setDescription("Update wird heruntergeladen …")
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                "TobE-${info.tag}.apk"
            )
        }
        val id = dm.enqueue(request)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                val doneId = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (doneId == id) {
                    try { context.unregisterReceiver(this) } catch (_: Throwable) {}
                    val uri = dm.getUriForDownloadedFile(id) ?: return
                    val install = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(install)
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
    }
}

@Composable
fun UpdateCheckHost() {
    val context = LocalContext.current
    var info by remember { mutableStateOf<ReleaseInfo?>(null) }
    var show by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!UpdateChecker.shouldAutoCheck(context)) return@LaunchedEffect
        UpdateChecker.markAutoChecked(context)
        val latest = UpdateChecker.fetchLatest() ?: return@LaunchedEffect
        if (UpdateChecker.shouldPrompt(context, latest.tag)) {
            UpdateChecker.markPrompted(context, latest.tag)
            info = latest
            show = true
        }
    }

    val current = info
    if (show && current != null) {
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text("Update verfügbar") },
            text = {
                Text("Eine neue Version (${current.tag}) von TobE ist verfügbar. Jetzt herunterladen und installieren?")
            },
            confirmButton = {
                TextButton(onClick = {
                    show = false
                    UpdateChecker.download(context, current)
                }) { Text("Jetzt aktualisieren") }
            },
            dismissButton = {
                TextButton(onClick = { show = false }) { Text("Später") }
            }
        )
    }
}

@Composable
fun UpdateSettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var latest by remember { mutableStateOf<ReleaseInfo?>(null) }

    Text("Updates", style = MaterialTheme.typography.titleMedium)

    Spacer(Modifier.height(4.dp))

    Button(
        onClick = {
            scope.launch {
                checking = true
                latest = UpdateChecker.fetchLatest()
                checking = false
                checked = true
            }
        },
        enabled = !checking,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (checking) "Suche nach Update …" else "Nach Update suchen")
    }

    if (checked) {
        Spacer(Modifier.height(8.dp))
        val current = latest
        if (current == null) {
            Text("Kein Update gefunden oder Server nicht erreichbar.")
        } else {
            Text("Neueste Version: ${current.tag}")
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { UpdateChecker.download(context, current) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Jetzt installieren")
            }
        }
    }
}
