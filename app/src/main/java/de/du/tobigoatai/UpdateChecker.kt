package de.du.tobigoatai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(val tag: String, val name: String, val apkUrl: String, val publishedAt: Long)

object UpdateChecker {
    private const val REPO = "Tobi051/TobiGOATai"
    private const val PREFS = "update_prefs"
    private const val KEY = "lastTag"

    private fun parseDate(s: String): Long = try {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
        fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
        fmt.parse(s)?.time ?: 0L
    } catch (_: Throwable) { 0L }

    suspend fun fetchLatest(): ReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL("https://api.github.com/repos/$REPO/releases?per_page=10")
                .openConnection() as HttpURLConnection).apply {
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "TobE-Updater")
                connectTimeout = 15000
                readTimeout = 20000
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val rel = arr.getJSONObject(i)
                val tag = rel.optString("tag_name", "")
                val assets = rel.optJSONArray("assets") ?: continue
                var apkUrl: String? = null
                for (j in 0 until assets.length()) {
                    val a = assets.getJSONObject(j)
                    if (a.optString("name", "").endsWith(".apk", true)) {
                        apkUrl = a.optString("browser_download_url", null)
                        break
                    }
                }
                if (tag.isBlank() || apkUrl.isNullOrBlank()) continue
                return@withContext ReleaseInfo(
                    tag,
                    rel.optString("name", tag),
                    apkUrl,
                    parseDate(rel.optString("published_at", ""))
                )
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun fetchLatestThrottled(context: Context, maxAgeMs: Long = 12L * 60 * 60 * 1000L): ReleaseInfo? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = p.getLong("lastCheck", 0L)
        val cachedTag = p.getString("cacheTag", null)
        if (cachedTag != null && maxAgeMs > 0 && now - last in 0 until maxAgeMs) {
            return ReleaseInfo(
                cachedTag,
                p.getString("cacheName", cachedTag) ?: cachedTag,
                p.getString("cacheUrl", "") ?: "",
                p.getLong("cachePub", 0L)
            )
        }
        val fresh = fetchLatest()
        if (fresh != null) {
            p.edit()
                .putLong("lastCheck", now)
                .putString("cacheTag", fresh.tag)
                .putString("cacheName", fresh.name)
                .putString("cacheUrl", fresh.apkUrl)
                .putLong("cachePub", fresh.publishedAt)
                .apply()
        }
        return fresh
    }

    fun isUpdateAvailable(context: Context, info: ReleaseInfo): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "")
        if (info.tag == last) return false
        if (info.publishedAt <= 0L) return true
        val installed = try {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        } catch (_: Throwable) { 0L }
        return info.publishedAt > installed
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

    fun download(context: Context, info: ReleaseInfo): Long {
        return try {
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
            dm.enqueue(request)
        } catch (_: Throwable) { -1L }
    }

    fun progress(context: Context, id: Long): Triple<Long, Long, Int> {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val c = dm.query(DownloadManager.Query().setFilterById(id)) ?: return Triple(0L, 0L, -1)
        c.use {
            if (!it.moveToFirst()) return Triple(0L, 0L, -1)
            val bytes = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            return Triple(bytes, total, status)
        }
    }

    fun install(context: Context, id: Long) {
        try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val uri = dm.getUriForDownloadedFile(id) ?: return
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            try {
                context.startActivity(
                    android.content.Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Throwable) {}
        }
    }
}

@Composable
fun UpdateCheckHost() {
    val context = LocalContext.current
    var info by remember { mutableStateOf<ReleaseInfo?>(null) }
    var show by remember { mutableStateOf(false) }
    var downloadInfo by remember { mutableStateOf<ReleaseInfo?>(null) }

    LaunchedEffect(Unit) {
        if (!UpdateChecker.shouldAutoCheck(context)) return@LaunchedEffect
        UpdateChecker.markAutoChecked(context)
        val latest = UpdateChecker.fetchLatest() ?: return@LaunchedEffect
        if (UpdateChecker.isUpdateAvailable(context, latest)) {
            UpdateChecker.markPrompted(context, latest.tag)
            info = latest
            show = true
        }
    }

    val current = info
    if (show && current != null) {
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text(tr("Update verfügbar")) },
            text = {
                Text(tr("Eine neue Version (${current.tag}) von TobE ist verfügbar. Jetzt herunterladen und installieren?"))
            },
            confirmButton = {
                TextButton(onClick = {
                    show = false
                    downloadInfo = current
                }) { Text(tr("Jetzt aktualisieren")) }
            },
            dismissButton = {
                TextButton(onClick = { show = false }) { Text(tr("Später")) }
            }
        )
    }

    val dl = downloadInfo
    if (dl != null) {
        UpdateDownloadDialog(context, dl) { downloadInfo = null }
    }
}

@Composable
fun UpdateDownloadDialog(context: Context, info: ReleaseInfo, onClose: () -> Unit) {
    var id by remember { mutableStateOf<Long?>(null) }
    var percent by remember { mutableStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val newId = UpdateChecker.download(context, info)
        if (newId <= 0L) failed = true else id = newId
    }

    LaunchedEffect(id) {
        val dlId = id ?: return@LaunchedEffect
        while (!done && !failed) {
            delay(400)
            val (bytes, total, status) = UpdateChecker.progress(context, dlId)
            if (total > 0) percent = (bytes.toFloat() / total).coerceIn(0f, 1f)
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                percent = 1f
                done = true
                UpdateChecker.install(context, dlId)
            } else if (status == DownloadManager.STATUS_FAILED) {
                failed = true
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (done || failed) onClose() },
        title = { Text(if (done) "Download fertig" else if (failed) "Download fehlgeschlagen" else "Update wird geladen") },
        text = {
            Column {
                Text(info.tag)
                Spacer(Modifier.height(8.dp))
                if (!failed) {
                    LinearProgressIndicator(progress = { percent }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(tr("${(percent * 100).toInt()} %"))
                } else {
                    Text(tr("Der Download konnte nicht gestartet werden. Öffne die Release-Seite im Browser und lade die APK dort."))
                }
            }
        },
        confirmButton = {
            if (done) {
                TextButton(onClick = { id?.let { UpdateChecker.install(context, it) }; onClose() }) {
                    Text(tr("Installieren"))
                }
            } else if (failed) {
                TextButton(onClick = {
                    try {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(info.apkUrl))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Throwable) {}
                    onClose()
                }) { Text(tr("Im Browser öffnen")) }
            } else {
                TextButton(onClick = { onClose() }) { Text(tr("Schließen")) }
            }
        }
    )
}

@Composable
fun UpdateSettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var latest by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloadInfo by remember { mutableStateOf<ReleaseInfo?>(null) }

    Text(tr("Updates"), style = MaterialTheme.typography.titleMedium)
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
            Text(tr("Kein Update gefunden oder Server nicht erreichbar."))
        } else if (!UpdateChecker.isUpdateAvailable(context, current)) {
            Text(tr("Du hast bereits die neueste Version (${current.tag})."))
        } else {
            Text(tr("Neueste Version: ${current.tag}"))
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { downloadInfo = current },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(tr("Jetzt installieren"))
            }
        }
    }

    val dl = downloadInfo
    if (dl != null) {
        UpdateDownloadDialog(context, dl) { downloadInfo = null }
    }
}
