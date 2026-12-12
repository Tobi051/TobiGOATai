package de.du.tobigoatai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object InvidiousFallback {

    private val instances = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://iv.melmac.space",
        "https://invidious.f5.si",
        "https://invidious.privacyredirect.com"
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val bad = listOf(
        " ai ", "ai ", "a.i.", "suno", "udio", "cover", "mashup", "nightcore", "slowed",
        "sped up", "type beat", "instrumental", "karaoke", "podcast", "interview",
        "compilation", "mix", "dj set", "live set", "reaction", "tier", "animal", "horse",
        "pferd", "ai generated", "ai music", "ai song", "lyric video", "lyrics",
        "visualizer", "fan made", "8d audio", "bass boosted", "remix", "lofi", "lo-fi",
        "phonk", "parody", "meme", "funny", "bootleg", "megamix", "vip mix", "extended mix",
        "club mix", "radio edit", "slowed reverb", "status video", "whatsapp status",
        "vlog", "asmr", "unboxing", "tutorial", "review", "top 10", "best of",
        "live", "clip", "shorts", "#shorts", "auftritt"
    )

    private val explicit = listOf(
        "explicit", "nsfw", "porn", "sex", "sexy", "nude", "naked", "xxx", "18+", "erotic",
        "lewd", "onlyfans", "twerk", "lingerie", "bikini", "striptease", "strip tease",
        "hentai", "sexy girls", "hot girls", "seductive", "sensual", "nackt", "erotik",
        "porno", "dessous", "oben ohne", "booty", "boobs", "tits", "nudes"
    )

    private val strict = listOf(
        "official", "vevo", "records", "music video", "official audio", "- topic"
    )

    private fun isAllowed(title: String, channel: String, seconds: Long, views: Long): Boolean {
        val t = title.lowercase()
        val c = channel.lowercase()
        if (seconds in 1..60) return false
        if (views < 10000) return false
        if (bad.any { t.contains(it) || c.contains(it) }) return false
        if (SafeSearchStore.enabled.value && explicit.any { t.contains(it) || c.contains(it) }) return false
        if (!strict.any { t.contains(it) || c.contains(it) }) return false
        return true
    }

    suspend fun searchVideos(query: String): List<VideoItem> =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val page = (1..3).random()

            for (instance in instances.shuffled()) {
                try {
                    val url = URL(
                        "$instance/api/v1/search?q=$encoded&type=video&sort_by=relevance&page=$page"
                    )

                    val connection = url.openConnection() as HttpURLConnection
                    connection.connectTimeout = 8000
                    connection.readTimeout = 8000
                    connection.setRequestProperty("User-Agent", "TobiGOATai/1.0")

                    if (connection.responseCode != 200) {
                        connection.disconnect()
                        continue
                    }

                    val body = connection.inputStream.bufferedReader().readText()
                    connection.disconnect()

                    val videos = json.parseToJsonElement(body).jsonArray
                        .mapNotNull { element ->
                            val obj = element.jsonObject
                            val type = obj["type"]?.jsonPrimitive?.content ?: return@mapNotNull null
                            if (type != "video") return@mapNotNull null

                            val videoId = obj["videoId"]?.jsonPrimitive?.content ?: return@mapNotNull null
                            val title = obj["title"]?.jsonPrimitive?.content ?: ""
                            val author = obj["author"]?.jsonPrimitive?.content ?: "Unbekannt"
                            val published = obj["publishedText"]?.jsonPrimitive?.content ?: ""
                            val views = obj["viewCount"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                            val seconds = obj["lengthSeconds"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L

                            if (!isAllowed(title, author, seconds, views)) return@mapNotNull null

                            VideoItem(
                                videoId = videoId,
                                artist = author,
                                releaseDate = published,
                                views = formatViews(views)
                            )
                        }
                        .distinctBy { it.videoId }

                    if (videos.isNotEmpty()) return@withContext videos
                } catch (e: Exception) {
                    // Nächste Instanz versuchen.
                }
            }

            emptyList()
        }

    private fun formatViews(count: Long): String = when {
        count >= 1_000_000 -> "%.1f Mio. Aufrufe".format(count / 1_000_000.0)
        count >= 1_000 -> "%.1f Tsd. Aufrufe".format(count / 1_000.0)
        else -> "$count Aufrufe"
    }
}
