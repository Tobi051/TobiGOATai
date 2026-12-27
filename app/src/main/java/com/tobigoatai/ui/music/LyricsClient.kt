package com.tobigoatai.ui.music

import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(val synced: List<LyricLine>, val plain: String?) {
    val isSynced get() = synced.isNotEmpty()
}

object LyricsClient {
    private val cache = HashMap<String, Lyrics?>()
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun fetch(title: String, artist: String, album: String? = null, durationSec: Int? = null): Lyrics? =
        withContext(Dispatchers.IO) {
            val key = "$artist|$title"
            if (cache.containsKey(key)) return@withContext cache[key]
            val result = try {
                val q = buildString {
                    append("https://lrclib.net/api/get?track_name=${enc(title)}&artist_name=${enc(artist)}")
                    if (!album.isNullOrBlank()) append("&album_name=${enc(album)}")
                    if (durationSec != null && durationSec > 0) append("&duration=$durationSec")
                }
                parse(get(q)) ?: searchFallback(title, artist)
            } catch (e: Exception) {
                android.util.Log.w("LyricsClient", "fetch failed", e)
                null
            }
            cache[key] = result
            result
        }

    private fun searchFallback(title: String, artist: String): Lyrics? {
        val body = get("https://lrclib.net/api/search?q=${enc("$artist $title")}") ?: return null
        val arr = JsonParser.parseString(body).asJsonArray
        for (el in arr) parse(el.toString())?.let { return it }
        return null
    }

    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "TobE (https://github.com/)")
        return try {
            if (c.responseCode != 200) null else c.inputStream.bufferedReader().readText()
        } finally { c.disconnect() }
    }

    private fun parse(json: String?): Lyrics? {
        if (json == null) return null
        val o = JsonParser.parseString(json).asJsonObject
        val synced = o.get("syncedLyrics")?.takeIf { !it.isJsonNull }?.asString
        val plain = o.get("plainLyrics")?.takeIf { !it.isJsonNull }?.asString
        val lines = synced?.let(::parseLrc).orEmpty()
        return if (lines.isEmpty() && plain.isNullOrBlank()) null else Lyrics(lines, plain)
    }

    private val lrc = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]\s*(.*)""")
    private fun parseLrc(s: String): List<LyricLine> = s.lines().mapNotNull { l ->
        val m = lrc.matchEntire(l.trim()) ?: return@mapNotNull null
        val (mm, ss, frac, text) = m.destructured
        val ms = when (frac.length) { 0 -> 0L; 1 -> frac.toLong() * 100; 2 -> frac.toLong() * 10; else -> frac.take(3).toLong() }
        LyricLine(mm.toLong() * 60000 + ss.toLong() * 1000 + ms, text)
    }.sortedBy { it.timeMs }

    fun currentIndex(lines: List<LyricLine>, positionMs: Long): Int =
        lines.indexOfLast { it.timeMs <= positionMs }
}
