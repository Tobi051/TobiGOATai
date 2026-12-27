package com.tobigoatai.ui.music

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(val synced: List<LyricLine>, val plain: String?) {
    val isSynced get() = synced.isNotEmpty()
}

object LyricsClient {
    private val cache = HashMap<String, Lyrics?>()
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private val genericArtists = setOf("youtube", "youtube music", "dailymotion", "audius", "unbekannter künstler", "")
    private val junkBrackets = Regex(
        """\s*[\(\[\{][^\)\]\}]*(official|video|audio|lyrics?|lyric|visuali[sz]er|m/v|\bmv\b|hd|4k|remaster|explicit|clip)[^\)\]\}]*[\)\]\}]""",
        RegexOption.IGNORE_CASE
    )
    private val featTail = Regex("""\s*[\(\[]?\s*(feat\.?|ft\.?|featuring)\s.*$""", RegexOption.IGNORE_CASE)

    fun cleanArtist(a: String): String = a
        .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s*VEVO$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s*Official$""", RegexOption.IGNORE_CASE), "")
        .trim()

    fun cleanTitle(t: String): String {
        var x = t
        repeat(3) { x = x.replace(junkBrackets, "") }
        x = x.replace(featTail, "")
        x = x.substringBefore("|").trim()
        return x.trim()
    }

    private fun normalize(title: String, artist: String): Pair<String, String> {
        var a = cleanArtist(artist)
        var t = cleanTitle(title)
        if (" - " in t) {
            val left = t.substringBefore(" - ").trim()
            val right = t.substringAfter(" - ").trim()
            if (a.lowercase() in genericArtists || left.equals(a, ignoreCase = true) ||
                a.lowercase().contains(left.lowercase())) {
                a = left; t = right
            }
        }
        return t to a
    }

    suspend fun fetch(title: String, artist: String, album: String? = null, durationSec: Int? = null): Lyrics? =
        withContext(Dispatchers.IO) {
            val (t, a) = normalize(title, artist)
            val artistForQuery = if (a.lowercase() in genericArtists) "" else a
            val key = "$artistForQuery|$t"
            if (cache.containsKey(key)) return@withContext cache[key]
            var failed = false
            fun attempt(block: () -> Lyrics?): Lyrics? = try { block() } catch (e: Exception) {
                failed = true; android.util.Log.w("LyricsClient", "attempt failed", e); null
            }
            val dur = durationSec?.takeIf { it > 0 }
            val result =
                attempt { if (artistForQuery.isNotBlank()) exact(t, artistForQuery, album, dur) else null }
                    ?: attempt { if (artistForQuery.isNotBlank()) search("track_name=${enc(t)}&artist_name=${enc(artistForQuery)}", dur) else null }
                    ?: attempt { search("q=${enc("$artistForQuery $t".trim())}", dur) }
                    ?: attempt { search("q=${enc(t)}", dur) }
            if (result != null || !failed) cache[key] = result
            result
        }

    private fun exact(t: String, a: String, album: String?, dur: Int?): Lyrics? {
        val q = buildString {
            append("https://lrclib.net/api/get?track_name=${enc(t)}&artist_name=${enc(a)}")
            if (!album.isNullOrBlank()) append("&album_name=${enc(album)}")
            if (dur != null) append("&duration=$dur")
        }
        return parse(get(q))
    }

    private fun search(params: String, dur: Int?): Lyrics? {
        val body = get("https://lrclib.net/api/search?$params") ?: return null
        val arr: JsonArray = JsonParser.parseString(body).asJsonArray
        val items = arr.map { it.asJsonObject }
        val ranked = items.sortedWith(
            compareByDescending<JsonObject> { hasSynced(it) }
                .thenBy { o -> if (dur == null) 0.0 else abs((o.get("duration")?.takeIf { !it.isJsonNull }?.asDouble ?: 9999.0) - dur) }
        )
        for (o in ranked) {
            if (dur != null) {
                val d = o.get("duration")?.takeIf { !it.isJsonNull }?.asDouble ?: continue
                if (abs(d - dur) > 8) continue
            }
            parse(o.toString())?.let { return it }
        }
        return null
    }

    private fun hasSynced(o: JsonObject): Boolean =
        o.get("syncedLyrics")?.takeIf { !it.isJsonNull }?.asString?.isNotBlank() == true

    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "TobE Music (Android)")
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
