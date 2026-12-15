package de.du.tobigoatai

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object VideoDateResolver {
    private val cache = HashMap<String, String>()
    private val r1 = Regex("""(?:publishDate|uploadDate)":"(\d{4})-(\d{2})-(\d{2})""")
    private val r2 = Regex("""datePublished" content="(\d{4})-(\d{2})-(\d{2})""")

    suspend fun get(videoId: String): String = withContext(Dispatchers.IO) {
        cache[videoId]?.let { return@withContext it }
        try {
            val c = URL("https://www.youtube.com/watch?v=$videoId").openConnection() as HttpURLConnection
            c.connectTimeout = 10000
            c.readTimeout = 10000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
            c.setRequestProperty("Accept-Language", "de-DE,de;q=0.9")
            c.setRequestProperty("Cookie", "CONSENT=YES+1; SOCS=CAI")
            val html = c.inputStream.bufferedReader().use { it.readText() }
            val m = r1.find(html) ?: r2.find(html)
            val d = m?.let { "${it.groupValues[3]}.${it.groupValues[2]}.${it.groupValues[1]}" } ?: ""
            if (d.isNotEmpty()) cache[videoId] = d
            d
        } catch (e: Exception) {
            ""
        }
    }
}
