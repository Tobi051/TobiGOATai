package de.du.tobigoatai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class VideoPlaylistEntry(val videoId: String, val title: String)

object VideoPlaylistStore {
    lateinit var prefs: SharedPreferences
    private var userId = "guest"
    private var token = ""
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val playlists = mutableStateMapOf<String, List<VideoPlaylistEntry>>()
    private val ids = mutableMapOf<String, String>()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("tobigoatai", Context.MODE_PRIVATE)
        reload()
    }

    fun setUser(id: String) {
        val v = id.ifBlank { "guest" }
        if (v == userId) return
        userId = v
        reload()
    }

    fun setToken(t: String) { token = t }

    private fun key() = "videoPlaylists.$userId"

    private fun reload() {
        playlists.clear(); ids.clear()
        val raw = prefs.getString(key(), null) ?: return
        runCatching {
            val obj = JSONObject(raw)
            obj.keys().forEach { name ->
                val arr = obj.getJSONArray(name)
                val list = (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val vid = o.optString("videoId")
                    if (vid.isBlank()) null else VideoPlaylistEntry(vid, o.optString("title"))
                }
                playlists[name] = list
            }
        }
    }

    private fun persist() {
        val obj = JSONObject()
        playlists.forEach { (name, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(JSONObject().put("videoId", it.videoId).put("title", it.title)) }
            obj.put(name, arr)
        }
        prefs.edit().putString(key(), obj.toString()).apply()
    }

    fun syncFromServer() {
        val t = token
        if (t.isBlank()) return
        scope.launch {
            try {
                val arr = ServerApi.getVideoPlaylists(t)
                val merged = linkedMapOf<String, List<VideoPlaylistEntry>>()
                ids.clear()
                for (i in 0 until arr.length()) {
                    val pl = arr.optJSONObject(i) ?: continue
                    val name = pl.optString("name")
                    if (name.isBlank()) continue
                    ids[name] = pl.optString("id")
                    val vids = pl.optJSONArray("videos") ?: JSONArray()
                    merged[name] = (0 until vids.length()).mapNotNull { j ->
                        val v = vids.optJSONObject(j) ?: return@mapNotNull null
                        val vid = v.optString("videoId")
                        if (vid.isBlank()) null else VideoPlaylistEntry(vid, v.optString("title"))
                    }
                }
                playlists.clear()
                merged.forEach { (k, v) -> playlists[k] = v }
                persist()
            } catch (_: Exception) { }
        }
    }

    fun create(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isBlank() || playlists.containsKey(trimmed)) return false
        playlists[trimmed] = emptyList()
        persist()
        val t = token
        if (t.isNotBlank()) scope.launch {
            runCatching { ServerApi.addVideoToPlaylist(t, trimmed, "", "", null) }
            syncFromServer()
        }
        return true
    }

    fun exists(name: String): Boolean = playlists.containsKey(name.trim())

    fun createWithVideo(name: String, entry: VideoPlaylistEntry): Boolean {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return false
        val current = playlists[trimmed].orEmpty()
        if (current.any { it.videoId == entry.videoId }) return true
        playlists[trimmed] = current + entry
        persist()
        val t = token
        if (t.isNotBlank()) scope.launch {
            runCatching {
                ServerApi.addVideoToPlaylist(t, trimmed, entry.videoId, entry.title,
                    "https://img.youtube.com/vi/${entry.videoId}/hqdefault.jpg")
            }
            syncFromServer()
        }
        return true
    }

    fun addToPlaylist(playlist: String, entry: VideoPlaylistEntry): Boolean {
        val current = playlists[playlist] ?: return false
        if (current.any { it.videoId == entry.videoId }) return false
        playlists[playlist] = current + entry
        persist()
        val t = token
        if (t.isNotBlank()) scope.launch {
            runCatching {
                ServerApi.addVideoToPlaylist(t, playlist, entry.videoId, entry.title,
                    "https://img.youtube.com/vi/${entry.videoId}/hqdefault.jpg")
            }
            syncFromServer()
        }
        return true
    }

    fun removeFromPlaylist(playlist: String, videoId: String) {
        val current = playlists[playlist] ?: return
        playlists[playlist] = current.filterNot { it.videoId == videoId }
        persist()
        val t = token
        val id = ids[playlist]
        if (t.isNotBlank() && !id.isNullOrBlank()) scope.launch {
            runCatching { ServerApi.removeVideoFromPlaylist(t, id, videoId) }
            syncFromServer()
        }
    }

    fun deletePlaylist(name: String) {
        val id = ids[name]
        playlists.remove(name); ids.remove(name); persist()
        val t = token
        if (t.isNotBlank() && !id.isNullOrBlank()) scope.launch {
            runCatching { ServerApi.deleteVideoPlaylist(t, id) }
            syncFromServer()
        }
    }

    fun thumbnail(videoId: String) = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
}
