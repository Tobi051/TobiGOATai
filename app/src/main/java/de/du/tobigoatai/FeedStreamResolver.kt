package de.du.tobigoatai

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogEvent
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.strategy.ContentAwareFallbackStrategy
import io.ktor.client.HttpClient
import io.ktor.serialization.kotlinx.json.json
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FeedStream(
    val videoUrl: String?,
    val audioUrl: String?,
    val headers: Map<String, String>,
    val videoHeight: Int?
)

object FeedStreamResolver {
    @Volatile var lastError: String? = null
    private val logger = object : InnerTubeLogger {
        override fun log(event: InnerTubeLogEvent) {}
    }
    private val httpClient by lazy {
        HttpClient(OkHttp) {
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(kotlinx.serialization.json.Json {
                    ignoreUnknownKeys = true
                    encodeDefaults = true
                    isLenient = true
                })
            }
        }
    }
    private val innerTube by lazy { InnerTube(httpClient) }
    private val extractor by lazy {
        val store = RemotePlayerConfigStore(httpClient, PlayerConfigRepository.disabled(), logger)
        val cipher = YouTubeCipherService(httpClient, store, logger)
        val parser = YtConfigParserImpl(httpClient, innerTube, store, logger, cipher)
        InnerTubeExtractor(parser, cipher, innerTube, ContentAwareFallbackStrategy())
    }
    private val cache = HashMap<String, FeedStream>()

    suspend fun resolveAudio(videoId: String): FeedStream? = withContext(Dispatchers.IO) {
        try {
            val s = extractor.extract(videoId, ContentHints(wantVideo = false), audioQuality = AudioQuality.HIGH); android.util.Log.w("FeedStreamResolver", "audio extract $videoId -> $s"); if (s == null) return@withContext null
            FeedStream(s.videoUrl, s.audioUrl, s.headers, s.videoHeight)
        } catch (e: Exception) {
            android.util.Log.w("FeedStreamResolver", "resolveAudio failed for $videoId", e)
            lastError = e.javaClass.simpleName + " reason=" + (e as? com.metrolist.innertubex.extraction.StreamResolveException)?.reason + " msg=" + e.message + " cause=" + e.cause?.javaClass?.simpleName + ": " + e.cause?.message
            null
        }
    }
    suspend fun resolve(videoId: String): FeedStream? = withContext(Dispatchers.IO) {
        cache[videoId]?.let { return@withContext it }
        try {
            val s = extractor.extract(videoId, ContentHints(wantVideo = true)) ?: return@withContext null
            val result = FeedStream(s.videoUrl, s.audioUrl, s.headers, s.videoHeight)
            if (result.videoUrl != null || result.audioUrl != null) cache[videoId] = result
            result
        } catch (e: Exception) {
            android.util.Log.w("FeedStreamResolver", "resolve failed for $videoId", e)
            null
        }
    }
}

class MemPlayerConfigRepo : PlayerConfigRepository {
    override val enabled: Boolean = true
    override val sourceUrl: String = "https://github.com/MetrolistGroup/faraday/releases/download/player-75013312/player_configs.json"
    override val defaultSourceUrl: String = sourceUrl
    override var cachedJson: String = ""
    override var cachedAtMs: Long = 0L
    override var cachedSourceUrl: String = ""
    override var cachedEtag: String = ""
}
