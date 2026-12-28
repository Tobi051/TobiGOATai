package com.tobigoatai.ui.music
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.random.Random
data class YouTubeSearchResponse(val items: List<YouTubeItem>? = null)
data class YouTubeItem(val id: YouTubeItemId? = null, val snippet: YouTubeSnippet? = null)
data class YouTubeItemId(val videoId: String? = null)
data class YouTubeSnippet(val title: String? = null, val channelTitle: String? = null, val thumbnails: YouTubeThumbnails? = null)
data class YouTubeThumbnails(val high: YouTubeThumbnail? = null, val medium: YouTubeThumbnail? = null)
data class YouTubeThumbnail(val url: String? = null)
data class SearchResult(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?,
    val audioUrl: String? = null,
    val downloadUrl: String? = null,
    val isDownloadable: Boolean = false,
    val source: String = "Audius",
    val youtubeVideoId: String? = null
)
data class MusicUiState(
    val hideSuggestions: Boolean = false,
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val currentPlayingId: String? = null,
    val recentArtists: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    val error: String? = null,
    val likedSongs: List<SavedSong> = emptyList(),
    val playlists: Map<String, List<SavedSong>> = emptyMap(),
    val queue: List<SearchResult> = emptyList(),
    val queueIndex: Int = -1,
    val shuffle: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isDownloadingId: String? = null,
    val downloadedIds: Set<String> = emptySet(),
    val downloadedSongs: List<SavedSong> = emptyList(),
    val onlyDownloadable: Boolean = false,
    val videoOnly: Boolean = false,
    val musicOnly: Boolean = false,
    val recommendations: List<SearchResult> = emptyList(),
    val isLoadingRecommendations: Boolean = false,
    val sleepTimerEndsAt: Long? = null,
    val sleepAfterSong: Boolean = false,
    val playbackSpeed: Float = 1f,
    val skipSilence: Boolean = false
)
class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val _showSongSearch = MutableStateFlow(false)
    val showSongSearch: StateFlow<Boolean> = _showSongSearch.asStateFlow()
    fun openSongSearch() {
        _showSongSearch.value = true
    }
    fun closeSongSearch() {
        _showSongSearch.value = false
    }
    private val exoPlayer = ExoPlayer.Builder(application).build().also { PlayerHolder.player = it }
    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState
    private val gson = Gson()
    private val audiusApi = "https://api.audius.co/v1"
    private val jamendoClientId = "664e228b"
    private val youtubeApiKey = "AIzaSyCofh2Ah3kgL7roQWMIfrJYv4SPUfsepVc"
    private val musicDir = File(application.filesDir, "music").apply { mkdirs() }
    private val downloadsFile = File(application.filesDir, "downloads.json")
    private val likedSongs = mutableListOf<SavedSong>()
    private val playlists = mutableMapOf<String, MutableList<SavedSong>>()
    private val downloadedSongs = loadDownloads()
    init { syncDownloadsFromServer() }
    private var lastPlayRequestId: String? = null
    private var lastPlayRequestAt = 0L
    init {
        _uiState.value = _uiState.value.copy(
            likedSongs = likedSongs.toList(),
            playlists = playlists.toMap(),
            downloadedSongs = downloadedSongs.toList(),
            downloadedIds = downloadedSongs.filter { File(musicDir, "${it.id}.mp3").exists() }.map { it.id }.toSet()
        )
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (_uiState.value.sleepAfterSong) {
                        _uiState.value = _uiState.value.copy(sleepAfterSong = false, isPlaying = false)
                        de.du.tobigoatai.UsageTracker.setMusicPlaying(false)
                    } else {
                        playNext()
                    }
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Song nicht abspielbar (z. B. toter audioUrl): naechstes Lied versuchen
                val state = _uiState.value
                val next = state.queueIndex + 1
                if (next in 0 until state.queue.size) {
                    playFromQueue(next)
                } else {
                    _uiState.value = _uiState.value.copy(isPlaying = false)
                        .also { de.du.tobigoatai.UsageTracker.setMusicPlaying(false) }
                }
            }
        })
        viewModelScope.launch {
            while (true) {
                delay(500)
                val position = exoPlayer.currentPosition
                val duration = exoPlayer.duration
                _uiState.value = _uiState.value.copy(
                    positionMs = if (position > 0) position else 0L,
                    durationMs = if (duration > 0) duration else 0L
                )
                val curId = _uiState.value.currentPlayingId
                trackListening(curId, if (duration > 0) duration else 0L)
                if (curId != null && curId == lastPlayRequestId) {
                    val progressed = position > 1500 || exoPlayer.isPlaying
                    if (!progressed && System.currentTimeMillis() - lastPlayRequestAt > 6000) {
                        lastPlayRequestId = null
                        playNext()
                    }
                }
            }
        }
    }
    private var musicAccountId: String? = null
    private var musicAccountToken: String? = null
    private var musicAccountReady = false
    private val musicOperations = kotlinx.coroutines.sync.Mutex()
    init {
        viewModelScope.launch {
            de.du.tobigoatai.ServerApi.authChanges.collectLatest { token ->
                musicAccountReady = false
                musicAccountId = null
                musicAccountToken = token
                exoPlayer.stop()
                YouTubePlayerBridge.requestedVideoId.value = null
                likedSongs.clear()
                playlists.clear()
                _uiState.value = _uiState.value.copy(
                    likedSongs = emptyList(),
                    playlists = emptyMap(),
                    queue = emptyList(),
                    queueIndex = -1,
                    currentPlayingId = null,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    query = "",
                    results = emptyList(),
                    error = null
                )
                if (token != null) {
                    try {
                        val profile = withContext(Dispatchers.IO) {
                            de.du.tobigoatai.ServerApi.getProfile(token)
                        }
                        if (de.du.tobigoatai.ServerApi.authToken != token) {
                            return@collectLatest
                        }
                        val userId = profile.getString("id")
                        check(userId.isNotBlank()) { "Benutzer-ID fehlt." }
                        musicAccountId = userId
                        likedSongs.addAll(
                            MusicAccountCache.loadLiked(getApplication(), userId)
                        )
                        MusicAccountCache.loadPlaylists(
                            getApplication(),
                            userId
                        ).forEach { (name, songs) ->
                            playlists[name] = songs.toMutableList()
                        }
                        publishAccountMusic()
                        val loaded = withContext(Dispatchers.IO) {
                            Pair(
                                MusicSyncApi.getLikedSongs(token),
                                MusicSyncApi.getPlaylists(token)
                            )
                        }
                        if (de.du.tobigoatai.ServerApi.authToken != token) {
                            return@collectLatest
                        }
                        val migrated = migrateLegacyMusic(token, userId)

                        if (migrated) {
                            val refreshed = withContext(Dispatchers.IO) {
                                Pair(
                                    MusicSyncApi.getLikedSongs(token),
                                    MusicSyncApi.getPlaylists(token)
                                )
                            }

                            if (de.du.tobigoatai.ServerApi.authToken != token) {
                                return@collectLatest
                            }

                            applyServerMusic(refreshed.first, refreshed.second)
                        } else {
                            applyServerMusic(loaded.first, loaded.second)
                        }

                        musicAccountReady = true
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (de.du.tobigoatai.ServerApi.authToken == token) {
                            _uiState.value = _uiState.value.copy(
                                error = "Musikdaten konnten nicht geladen werden: ${e.message}"
                            )
                        }
                    }
                }
            }
        }
    }
    private fun publishAccountMusic() {
        _uiState.value = _uiState.value.copy(
            likedSongs = likedSongs.toList(),
            playlists = playlists.mapValues { it.value.toList() }
        )
    }
    private fun applyServerMusic(
        serverLikes: List<SavedSong>,
        serverPlaylists: List<ServerMusicPlaylist>
    ) {
        likedSongs.clear()
        likedSongs.addAll(serverLikes)
        playlists.clear()
        serverPlaylists.forEach {
            playlists[it.name] = it.songs.toMutableList()
        }
        val userId = musicAccountId
            ?: error("Kein aktives Musikkonto.")
        MusicAccountCache.save(
            getApplication(),
            userId,
            likedSongs.toList(),
            playlists.mapValues { it.value.toList() }
        )
        publishAccountMusic()
    }
    private fun savedSong(song: SearchResult): SavedSong {
        return SavedSong(
            id = song.id,
            title = song.title,
            artist = song.artist,
            thumbnail = song.thumbnail,
            audioUrl = song.audioUrl,
            downloadUrl = song.downloadUrl,
            source = song.source,
            youtubeVideoId = song.youtubeVideoId,
            isDownloadable = song.isDownloadable
        )
    }
    private fun changeAccountMusic(action: (String) -> Unit) {
        val token = musicAccountToken
        val userId = musicAccountId
        if (
            token == null ||
            userId == null ||
            !musicAccountReady ||
            de.du.tobigoatai.ServerApi.authToken != token
        ) {
            _uiState.value = _uiState.value.copy(
                error = "Musikdaten noch nicht bereit. Bitte gegebenenfalls erneut anmelden."
            )
            return
        }
        viewModelScope.launch {
            musicOperations.withLock {
                if (
                    de.du.tobigoatai.ServerApi.authToken != token ||
                    musicAccountId != userId
                ) return@withLock
                var sent = false
                try {
                    val loaded = withContext(Dispatchers.IO) {
                        action(token)
                        sent = true
                        Pair(
                            MusicSyncApi.getLikedSongs(token),
                            MusicSyncApi.getPlaylists(token)
                        )
                    }
                    if (
                        de.du.tobigoatai.ServerApi.authToken == token &&
                        musicAccountId == userId
                    ) {
                        applyServerMusic(loaded.first, loaded.second)
                        _uiState.value = _uiState.value.copy(error = null)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (
                        de.du.tobigoatai.ServerApi.authToken == token &&
                        musicAccountId == userId
                    ) {
                        _uiState.value = _uiState.value.copy(
                            error = if (sent) {
                                "Server hat die Aenderung angenommen, aber das Neuladen ist fehlgeschlagen: ${e.message}"
                            } else {
                                "Musikaenderung nicht bestaetigt: ${e.message}"
                            }
                        )
                    }
                }
            }
        }
    }
    private suspend fun migrateLegacyMusic(
        token: String,
        userId: String
    ): Boolean {
        val context: Application = getApplication()
        if (MusicAccountCache.isLegacyMigrated(context, userId)) {
            return false
        }
        val legacyLikes = MusicPrefs.loadLiked(context)
        val legacyPlaylists = MusicPrefs.loadPlaylists(context)
        if (legacyLikes.isEmpty() && legacyPlaylists.isEmpty()) {
            MusicAccountCache.markLegacyMigrated(context, userId)
            return false
        }
        withContext(Dispatchers.IO) {
            val serverLikes = MusicSyncApi.getLikedSongs(token)
            val existingLikeIds = serverLikes.map { it.id }.toSet()
            legacyLikes.forEach { song ->
                if (song.id !in existingLikeIds) {
                    MusicSyncApi.addLike(token, song)
                }
            }
            val serverPlaylists = MusicSyncApi.getPlaylists(token)
            legacyPlaylists.forEach { (name, songs) ->
                val existing = serverPlaylists.firstOrNull { it.name == name }
                if (existing == null) {
                    MusicSyncApi.createPlaylist(token, name)
                }
                val current = MusicSyncApi.getPlaylists(token)
                    .firstOrNull { it.name == name }
                    ?: error("Playlist konnte nicht erstellt werden.")
                val existingSongIds = current.songs.map { it.id }.toSet()
                songs.forEach { song ->
                    if (song.id !in existingSongIds) {
                        MusicSyncApi.addToPlaylist(token, name, song)
                    }
                }
            }
        }
        MusicAccountCache.markLegacyMigrated(context, userId)
        return true
    }
    private fun loadDownloads(): MutableList<SavedSong> {
        return if (downloadsFile.exists()) {
            try {
                val json = downloadsFile.readText()
                val list = gson.fromJson(json, Array<SavedSong>::class.java)?.toList() ?: emptyList()
                list.toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }
        } else {
            mutableListOf()
        }
    }
    fun clearSearch() {
        searchJob?.cancel()
        _uiState.value = _uiState.value.copy(
            query = "",
            results = emptyList(),
            isSearching = false,
            error = null,
            hideSuggestions = false
        )
    }

    fun onQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(query = query, hideSuggestions = false)
    }
    private var searchJob: kotlinx.coroutines.Job? = null

    fun setSearchFilter(filter: String) {
        _uiState.value = _uiState.value.copy(
            videoOnly = filter == "videos",
            musicOnly = filter == "songs",
            onlyDownloadable = false
        )
        search()
    }

    private fun ytMusicPost(path: String, body: org.json.JSONObject): String? = try {
        val conn = URL("https://music.youtube.com/youtubei/v1/$path?prettyPrint=false")
            .openConnection() as java.net.HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("User-Agent", "Mozilla/5.0")
        conn.setRequestProperty("Origin", "https://music.youtube.com")
        conn.setRequestProperty("Referer", "https://music.youtube.com/")
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        if (conn.responseCode != 200) null
        else conn.inputStream.bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        null
    }

    private fun ytMusicContext(): org.json.JSONObject = org.json.JSONObject().put(
        "client",
        org.json.JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", "1.20241127.01.00")
            .put("hl", "de")
            .put("gl", "DE")
    )

    private suspend fun fetchYouTubeMusicHome(): List<SearchResult> = withContext(Dispatchers.IO) {
        val text = ytMusicPost(
            "browse",
            org.json.JSONObject()
                .put("context", ytMusicContext())
                .put("browseId", "FEmusic_home")
        ) ?: return@withContext emptyList()
        val items = mutableListOf<org.json.JSONObject>()
        collectMusicItems(org.json.JSONObject(text), items)
        items.mapNotNull { parseMusicItem(it) }.distinctBy { it.youtubeVideoId }.take(30)
    }

    private suspend fun fetchRecommendationsFromSeeds(): List<SearchResult> = withContext(Dispatchers.IO) {
        val seeds = (_uiState.value.likedSongs.map { it.artist } +
            _uiState.value.results.take(5).map { it.artist })
            .filter { it.isNotBlank() && it != "YouTube Music" }
            .distinct()
            .take(3)
        val out = mutableListOf<SearchResult>()
        for (seed in seeds) {
            out += try { fetchYouTubeMusic(seed) } catch (e: Exception) { emptyList() }
        }
        out.distinctBy { it.id }.take(30)
    }

    fun loadRecommendations(force: Boolean = false) {
        val signature = (
            _uiState.value.likedSongs.map { it.id }.sorted() +
            _uiState.value.recentArtists
        ).joinToString("|")
        if (!force && signature == lastRecSignature && _uiState.value.recommendations.isNotEmpty()) return
        lastRecSignature = signature
        recJob?.cancel()
        recJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingRecommendations = true)
            val seeds = (_uiState.value.recentArtists + _uiState.value.likedSongs.map { it.artist })
                .filter { it.isNotBlank() && it != "YouTube Music" }
                .distinct()
                .take(4)
            val seeded = mutableListOf<SearchResult>()
            for (seed in seeds) {
                seeded += try { fetchYouTubeMusic(seed) } catch (e: Exception) { emptyList() }
            }
            val home = try { fetchYouTubeMusicHome() } catch (e: Exception) { emptyList() }
            val likedIds = _uiState.value.likedSongs.map { it.id }.toSet()
            val merged = (seeded.shuffled().take(20) + home)
                .distinctBy { it.id }
                .filter { it.id !in likedIds }
                .take(30)
            _uiState.value = _uiState.value.copy(
                recommendations = merged,
                isLoadingRecommendations = false
            )
        }
    }

    fun search() {
        val q = _uiState.value.query.trim()
        val previousYouTubeResults = _uiState.value.results.filter { it.source == "YouTube" }
        var youtubeError: String? = null
        if (q.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                results = emptyList(),
                isSearching = false,
                error = null
            )
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearching = true, error = null)
            val ytMusicSongs = try {
                if (_uiState.value.videoOnly) fetchYouTube(q) else fetchYouTubeMusic(q)
            } catch (e: Exception) {
                emptyList()
            }
            val combined = ytMusicSongs
            val filtered = when {
                _uiState.value.videoOnly -> combined
                _uiState.value.musicOnly -> combined.filter { it.source != "YouTube" && it.source != "Dailymotion" }
                else -> combined
            }
            val finalSongs = if (_uiState.value.onlyDownloadable) {
                filtered.filter { it.isDownloadable }
            } else {
                filtered
            }
            _uiState.value = _uiState.value.copy(
                results = finalSongs,
                isSearching = false,
                error = youtubeError ?: if (finalSongs.isEmpty()) "Keine Songs gefunden" else null
            )
        }
    }
    private suspend fun resolveDailymotionStream(videoId: String): String? = withContext(Dispatchers.IO) {
        try {
            val url = "https://www.dailymotion.com/player/metadata/video/$videoId"
            val conn = URL(url).openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 12000; conn.readTimeout = 12000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            conn.connect()
            if (conn.responseCode != 200) return@withContext null
            val json = conn.inputStream.bufferedReader().readText()
            val root = com.google.gson.JsonParser.parseString(json).asJsonObject
            val auto = root.getAsJsonObject("qualities")?.getAsJsonArray("auto") ?: return@withContext null
            auto.firstOrNull()?.asJsonObject?.get("url")?.asString
        } catch (e: Exception) { null }
    }

    private suspend fun fetchDailymotion(q: String): List<SearchResult> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(q, "UTF-8").replace("+", "%20")
        try {
            val url = "https://api.dailymotion.com/videos?search=$encoded&fields=id,title,thumbnail_360_url,duration&limit=20"
            val conn = URL(url).openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 15000; conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            conn.connect()
            val dmCode = conn.responseCode
            android.util.Log.d("Dailymotion", "HTTP $dmCode")
            if (dmCode != 200) return@withContext emptyList()
            val json = conn.inputStream.bufferedReader().readText()
            val root = gson.fromJson(json, com.google.gson.JsonObject::class.java) ?: return@withContext emptyList()
            val arr = root.getAsJsonArray("list") ?: return@withContext emptyList()
            android.util.Log.d("Dailymotion", "items=${arr.size()}")
            arr.mapNotNull { el ->
                val o = el.asJsonObject
                val vid = o.get("id")?.asString ?: return@mapNotNull null
                SearchResult(
                    id = "dailymotion_$vid",
                    title = o.get("title")?.asString ?: "Unbekannter Titel",
                    artist = "Dailymotion",
                    thumbnail = o.get("thumbnail_360_url")?.takeIf { !it.isJsonNull }?.asString,
                    audioUrl = null,
                    source = "Dailymotion",
                    youtubeVideoId = null
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun firstValue(node: Any?, key: String): Any? {
        when (node) {
            is org.json.JSONObject -> {
                if (node.has(key) && !node.isNull(key)) return node.get(key)
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = firstValue(node.opt(keys.next()), key)
                    if (found != null) return found
                }
            }
            is org.json.JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = firstValue(node.opt(i), key)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun collectMusicItems(node: Any?, out: MutableList<org.json.JSONObject>) {
        when (node) {
            is org.json.JSONObject -> {
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { out.add(it) }
                val keys = node.keys()
                while (keys.hasNext()) collectMusicItems(node.opt(keys.next()), out)
            }
            is org.json.JSONArray -> {
                for (i in 0 until node.length()) collectMusicItems(node.opt(i), out)
            }
        }
    }

    private fun parseMusicItem(item: org.json.JSONObject): SearchResult? {
        val videoId = firstValue(item, "videoId") as? String ?: return null
        if (videoId.isBlank()) return null
        fun column(index: Int): String {
            val runs = item.optJSONArray("flexColumns")
                ?.optJSONObject(index)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.optJSONArray("runs") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until runs.length()) {
                sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
            return sb.toString().trim()
        }
        val title = column(0)
        if (title.isBlank()) return null
        val artist = column(1).split("\u2022").firstOrNull()?.trim().orEmpty()
        return SearchResult(
            id = "ytmusic_$videoId",
            title = title,
            artist = artist.ifBlank { "YouTube Music" },
            thumbnail = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            audioUrl = null,
            source = "YouTube Music",
            youtubeVideoId = videoId
        )
    }

    private suspend fun fetchYouTubeMusic(q: String): List<SearchResult> { val fresh = de.du.tobigoatai.YtMusicRepo.search(q); return if (fresh.isNotEmpty()) fresh else fetchYouTubeMusicLegacy(q) }
    private suspend fun fetchYouTubeMusicLegacy(q: String): List<SearchResult> = withContext(Dispatchers.IO) {
        try {
            val conn = URL("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
                .openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            conn.setRequestProperty("Origin", "https://music.youtube.com")
            conn.setRequestProperty("Referer", "https://music.youtube.com/")
            val body = org.json.JSONObject()
                .put(
                    "context",
                    org.json.JSONObject().put(
                        "client",
                        org.json.JSONObject()
                            .put("clientName", "WEB_REMIX")
                            .put("clientVersion", "1.20241127.01.00")
                            .put("hl", "de")
                            .put("gl", "DE")
                    )
                )
                .put("query", q)
                .put("params", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            if (conn.responseCode != 200) return@withContext emptyList()
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val items = mutableListOf<org.json.JSONObject>()
            collectMusicItems(org.json.JSONObject(text), items)
            items.mapNotNull { parseMusicItem(it) }
                .distinctBy { it.youtubeVideoId }
                .take(30)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private suspend fun fetchYouTube(q: String): List<SearchResult> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(q, "UTF-8")
        // 1) Offizielle API versuchen
        val viaApi = try {
            val url = "https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=20&q=$encoded&key=$youtubeApiKey"
            val conn = URL(url).openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 15000; conn.readTimeout = 15000; conn.connect()
            val code = conn.responseCode
            val json = if (code == 200) conn.inputStream.bufferedReader().readText()
            else conn.errorStream?.bufferedReader()?.readText() ?: ""
            if (code != 200) emptyList() else {
                val response = gson.fromJson(json, YouTubeSearchResponse::class.java)
                response.items?.mapNotNull { item ->
                    val videoId = item.id?.videoId ?: ""
                    if (videoId.isBlank()) null else SearchResult(
                        id = "youtube_$videoId",
                        title = item.snippet?.title ?: "Unbekannter Titel",
                        artist = item.snippet?.channelTitle ?: "YouTube",
                        thumbnail = item.snippet?.thumbnails?.high?.url,
                        audioUrl = null,
                        source = "YouTube",
                        youtubeVideoId = videoId
                    )
                } ?: emptyList()
            }
        } catch (e: Exception) { emptyList() }

        if (viaApi.isNotEmpty()) return@withContext viaApi

        // 2) Schluesselfreier Fallback ueber Invidious
        val instances = listOf(
            "https://inv.nadeko.net",
            "https://invidious.nerdvpn.de",
            "https://yewtu.be",
            "https://invidious.privacyredirect.com"
        )
        for (base in instances) {
            try {
                val url = "$base/api/v1/search?q=$encoded&type=video"
                val conn = URL(url).openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                conn.connect()
                if (conn.responseCode != 200) continue
                val json = conn.inputStream.bufferedReader().readText()
                val arr = gson.fromJson(json, com.google.gson.JsonArray::class.java) ?: continue
                val list = arr.mapNotNull { el ->
                    val o = el.asJsonObject
                    val vid = o.get("videoId")?.asString ?: return@mapNotNull null
                    SearchResult(
                        id = "youtube_$vid",
                        title = o.get("title")?.asString ?: "Unbekannter Titel",
                        artist = o.get("author")?.asString ?: "YouTube",
                        thumbnail = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                        audioUrl = null,
                        source = "YouTube",
                        youtubeVideoId = vid
                    )
                }
                if (list.isNotEmpty()) return@withContext list
            } catch (e: Exception) { }
        }
        emptyList()
    }

    private suspend fun fetchAudius(q: String): List<SearchResult> {
        return withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            var url = "$audiusApi/tracks/search?query=$encoded&limit=30"
            if (_uiState.value.onlyDownloadable) {
                url += "&only_downloadable=true"
            }
            val conn = URL(url).openConnection() as java.net.HttpURLConnection; conn.connectTimeout = 15000; conn.readTimeout = 15000; conn.connect(); val code = conn.responseCode; val json = if (code == 200) conn.inputStream.bufferedReader().readText() else conn.errorStream?.bufferedReader()?.readText() ?: ""; if (code != 200) throw RuntimeException("YouTube HTTP " + code + ": " + json)
            val response = gson.fromJson(json, AudiusSearchResponse::class.java)
            response.data?.map { track ->
                SearchResult(
                    id = track.id ?: "",
                    title = track.title ?: "Unbekannter Titel",
                    artist = track.user?.name ?: "Unbekannter Künstler",
                    thumbnail = track.artwork?.medium ?: track.artwork?.small,
                    audioUrl = track.stream?.url ?: "$audiusApi/tracks/${track.id}/stream?app_name=TobiGOATai",
                    isDownloadable = (track.downloadable == true) || (track.isDownloadable == true),
                    source = "Audius"
                )
            }?.filter { it.id.isNotBlank() } ?: emptyList()
        }
    }
    private suspend fun fetchJamendo(q: String): List<SearchResult> {
        return withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "https://api.jamendo.com/v3.0/tracks/?client_id=$jamendoClientId&format=json&limit=30&search=$encoded&audioformat=mp32&audiodlformat=mp32"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "TobiGOATai")
            connection.connect()
            val json = connection.inputStream.bufferedReader().readText()
            connection.disconnect()
            val response = gson.fromJson(json, JamendoResponse::class.java)
            response.results?.map { track ->
                val downloadable = track.audiodownloadAllowed == true && !track.audiodownload.isNullOrBlank()
                SearchResult(
                    id = "jamendo_${track.id}",
                    title = track.name ?: "Unbekannter Titel",
                    artist = track.artistName ?: "Unbekannter Künstler",
                    thumbnail = track.albumImage,
                    audioUrl = track.audio,
                    downloadUrl = track.audiodownload,
                    isDownloadable = downloadable,
                    source = "Jamendo"
                )
            }?.filter { it.id.isNotBlank() && !it.audioUrl.isNullOrBlank() } ?: emptyList()
        }
    }
    fun toggleVideoOnly() {
        val newState = !_uiState.value.videoOnly
        _uiState.value = _uiState.value.copy(
            videoOnly = newState,
            musicOnly = if (newState) false else _uiState.value.musicOnly
        )
        if (_uiState.value.query.isNotBlank()) search()
    }
    fun toggleMusicOnly() {
        val newState = !_uiState.value.musicOnly
        _uiState.value = _uiState.value.copy(
            musicOnly = newState,
            videoOnly = if (newState) false else _uiState.value.videoOnly
        )
        if (_uiState.value.query.isNotBlank()) search()
    }
    fun setAllFilter() {
        _uiState.value = _uiState.value.copy(videoOnly = false, musicOnly = false, onlyDownloadable = false)
        if (_uiState.value.query.isNotBlank()) search()
    }
    fun toggleOnlyDownloadable() {
        _uiState.value = _uiState.value.copy(
            onlyDownloadable = !_uiState.value.onlyDownloadable
        )
        if (_uiState.value.query.isNotBlank()) {
            search()
        }
    }
    private var lastRecSignature: String? = null
    private var recJob: kotlinx.coroutines.Job? = null

    fun notePlayed(song: SearchResult) {
        val artist = song.artist.trim()
        if (artist.isBlank() || artist == "YouTube Music") return
        val updated = (listOf(artist) + _uiState.value.recentArtists)
            .distinct()
            .take(10)
        _uiState.value = _uiState.value.copy(recentArtists = updated)
        loadRecommendations()
    }

    fun scheduleRecommendationRefresh() {
        viewModelScope.launch {
            kotlinx.coroutines.delay(1500)
            loadRecommendations(force = true)
        }
    }

    private val _history = kotlinx.coroutines.flow.MutableStateFlow(loadHistory())
    val history: kotlinx.coroutines.flow.StateFlow<List<PlayEntry>> = _history
    private var trackedId: String? = null
    private var trackedMs = 0L
    private var trackedCounted = false
    private fun loadHistory(): List<PlayEntry> = try {
        val json = getApplication<android.app.Application>()
            .getSharedPreferences("listen_history", 0).getString("plays", null)
        if (json.isNullOrBlank()) emptyList()
        else gson.fromJson(json, Array<PlayEntry>::class.java).toList()
    } catch (e: Throwable) { emptyList() }
    private fun trackListening(curId: String?, durationMs: Long) {
        if (curId != trackedId) { trackedId = curId; trackedMs = 0L; trackedCounted = false }
        if (trackedCounted && exoPlayer.currentPosition < 1500) { trackedMs = 0L; trackedCounted = false }
        if (curId == null || trackedCounted || !exoPlayer.isPlaying) return
        trackedMs += 500
        val need = if (durationMs > 0) minOf(30000L, durationMs / 2) else 30000L
        if (trackedMs < need) return
        val s = _uiState.value.queue.firstOrNull { it.id == curId } ?: return
        trackedCounted = true
        val yt = s.youtubeVideoId != null || s.source == "YouTube"
        val entry = PlayEntry(
            id = s.id, title = s.title, artist = s.artist, thumbnail = s.thumbnail,
            downloadUrl = s.downloadUrl, audioUrl = if (yt) null else s.audioUrl,
            source = s.source, youtubeVideoId = s.youtubeVideoId, ts = System.currentTimeMillis()
        )
        val list = (_history.value + entry).takeLast(5000)
        _history.value = list
        getApplication<android.app.Application>().getSharedPreferences("listen_history", 0)
            .edit().putString("plays", gson.toJson(list)).apply()
    }
    fun play(song: SearchResult) {
        notePlayed(song)
        if (song.source == "YouTube") { exoPlayer.pause(); _uiState.value = _uiState.value.copy(isPlaying = false).also { de.du.tobigoatai.UsageTracker.setMusicPlaying(false) }
            YouTubePlayerBridge.requestedVideoId.value = song.youtubeVideoId
            return
        }
        if (song.source == "Dailymotion") {
            exoPlayer.pause()
            _uiState.value = _uiState.value.copy(isPlaying = false, currentPlayingId = song.id)
            viewModelScope.launch {
                val direct = song.audioUrl ?: resolveDailymotionStream(song.id.removePrefix("dailymotion_"))
                if (direct.isNullOrBlank()) {
                    _uiState.value = _uiState.value.copy(error = "Dailymotion-Video konnte nicht geladen werden.")
                } else {
                    startPlayback(song.copy(audioUrl = direct))
                }
            }
            return
        }
        val results = _uiState.value.results
        var queue = results
        var index = queue.indexOfFirst { it.id == song.id }
        if (index < 0) {
            queue = listOf(song)
            index = 0
        }
        if (_uiState.value.shuffle) {
            queue = results.shuffled(Random(System.currentTimeMillis()))
            queue = listOf(song) + queue.filter { it.id != song.id }
            index = 0
        }
        _uiState.value = _uiState.value.copy(
            queue = queue,
            queueIndex = index,
            currentPlayingId = song.id
        )
        playFromQueue(index)
    }
    private fun videoIdOf(song: SearchResult): String? {
        song.youtubeVideoId?.takeIf { it.isNotBlank() }?.let { return it }
        return when {
            song.id.startsWith("ytmusic_") -> song.id.removePrefix("ytmusic_")
            song.id.startsWith("youtube_") -> song.id.removePrefix("youtube_")
            Regex("[A-Za-z0-9_-]{11}").matches(song.id) -> song.id
            else -> null
        }
    }

    private fun savedToSearchResult(song: SavedSong): SearchResult {
        val source = song.source?.takeIf { it.isNotBlank() } ?: when {
            song.id.startsWith("ytmusic_") -> "YouTube Music"
            song.id.startsWith("youtube_") -> "YouTube"
            song.id.startsWith("jamendo_") -> "Jamendo"
            Regex("[A-Za-z0-9_-]{11}").matches(song.id) -> "YouTube Music"
            else -> "Audius"
        }
        val youtubeId = song.youtubeVideoId?.takeIf { it.isNotBlank() }
            ?: when (source) {
                "YouTube" -> song.id.removePrefix("youtube_")
                "YouTube Music" -> song.id.removePrefix("ytmusic_")
                else -> null
            }
        val audioUrl = song.audioUrl?.takeIf { it.isNotBlank() }
            ?: if (source == "Audius") "$audiusApi/tracks/${song.id}/stream?app_name=TobiGOATai" else null
        return SearchResult(
            id = song.id,
            title = song.title,
            artist = song.artist,
            thumbnail = song.thumbnail,
            audioUrl = audioUrl,
            downloadUrl = song.downloadUrl,
            isDownloadable = song.isDownloadable,
            source = source,
            youtubeVideoId = youtubeId
        )
    }

    fun playSaved(song: SavedSong) {
        val sr = savedToSearchResult(song)
        var queue = likedSongs.map { savedToSearchResult(it) }
        var index = queue.indexOfFirst { it.id == sr.id }
        if (index < 0) {
            queue = queue + sr
            index = queue.size - 1
        }
        _uiState.value = _uiState.value.copy(
            queue = queue,
            queueIndex = index,
            currentPlayingId = sr.id
        )
        playFromQueue(index)
    }
    fun playDownloaded(song: SavedSong) {
        playSaved(song)
    }

    private fun toast(msg: String) {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            val cm = getApplication<android.app.Application>().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("err", msg))
            android.widget.Toast.makeText(getApplication(), msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    private fun startPlayback(song: SearchResult, headers: Map<String, String> = emptyMap()) {
        MusicService.start(getApplication())
        val localFile = File(musicDir, "${song.id}.mp3")
        val audioUri = if (localFile.exists()) {
            Uri.fromFile(localFile).toString()
        } else {
            song.audioUrl
        }
        if (audioUri.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                error = "Dieser Song kann momentan nicht abgespielt werden."
            )
            return
        }
        try {
            val item = MediaItem.Builder()
                .setUri(Uri.parse(audioUri))
                .setMediaId(song.id)
                .setMediaMetadata(
                    androidx.media3.common.MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setArtworkUri(song.thumbnail?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
                        .build()
                )
                .build()
            if (headers.isNotEmpty()) {
                try {
                    val dsFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                        .setDefaultRequestProperties(headers)
                        .setAllowCrossProtocolRedirects(true)
                    val source = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(dsFactory)
                        .createMediaSource(item)
                    exoPlayer.setMediaSource(source)
                } catch (t: Throwable) {
                    exoPlayer.setMediaItem(item)
                }
            } else {
                exoPlayer.setMediaItem(item)
            }
            exoPlayer.prepare()
            exoPlayer.play()
            _uiState.value = _uiState.value.copy(isPlaying = true).also { de.du.tobigoatai.UsageTracker.setMusicPlaying(true) }
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                error = e.message ?: "Wiedergabe fehlgeschlagen"
            )
        }
    }
    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            _uiState.value = _uiState.value.copy(isPlaying = false).also { de.du.tobigoatai.UsageTracker.setMusicPlaying(false) }
        } else {
            exoPlayer.play()
            _uiState.value = _uiState.value.copy(isPlaying = true).also { de.du.tobigoatai.UsageTracker.setMusicPlaying(true) }
        }
    }
    fun seekToFraction(fraction: Float) {
        val duration = exoPlayer.duration
        if (duration > 0) {
            val target = (duration * fraction).toLong()
            exoPlayer.seekTo(target)
            _uiState.value = _uiState.value.copy(positionMs = target)
        }
    }
    fun playPlaylistSongs(songs: List<SavedSong>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        var list = songs.map { savedToSearchResult(it) }
        if (shuffle) list = list.shuffled(Random(System.currentTimeMillis()))
        val idx = if (shuffle) 0 else startIndex.coerceIn(0, list.size - 1)
        _uiState.value = _uiState.value.copy(
            queue = list,
            queueIndex = idx,
            currentPlayingId = list[idx].id,
            shuffle = shuffle
        )
        playFromQueue(idx)
    }
    private fun playFromQueue(index: Int) {
        val state = _uiState.value
        val song = state.queue.getOrNull(index) ?: return
        _uiState.value = state.copy(queueIndex = index, currentPlayingId = song.id)
        lastPlayRequestId = song.id
        lastPlayRequestAt = System.currentTimeMillis()
        val localFile = File(musicDir, "${song.id}.mp3")
        val url = song.audioUrl
        val isYoutubePage = url != null &&
            (url.contains("youtube.com") || url.contains("youtu.be"))
        val hasAudio = localFile.exists() ||
            (!url.isNullOrBlank() && !isYoutubePage)
        if (hasAudio) {
            startPlayback(song)
            return
        }
        val ytId = song.youtubeVideoId?.takeIf { it.isNotBlank() }
            ?: if (song.source == "YouTube") song.id.removePrefix("youtube_") else null
        if (ytId != null) {
            viewModelScope.launch {
                try {
                    val stream = de.du.tobigoatai.FeedStreamResolver.resolveAudio(ytId)
                        ?: de.du.tobigoatai.FeedStreamResolver.resolve(ytId)
                    val audio = stream?.audioUrl
                    if (audio.isNullOrBlank()) {
                        YouTubePlayerBridge.requestedVideoId.value = ytId
                    } else {
                        startPlayback(song.copy(audioUrl = audio), stream.headers ?: emptyMap())
                    }
                } catch (e: Throwable) {
                    _uiState.value = _uiState.value.copy(error = "Video-Audio-Fehler: ${e.message}"); toast("Audio-Fehler: ${e.message}")
                }
            }
            return
        }
        if (index + 1 < state.queue.size) {
            playFromQueue(index + 1)
        } else {
            exoPlayer.pause()
            _uiState.value = _uiState.value.copy(isPlaying = false)
                .also { de.du.tobigoatai.UsageTracker.setMusicPlaying(false) }
        }
    }
    init {
        val prefs = getApplication<Application>().getSharedPreferences("settings_prefs", 0)
        val spd = prefs.getFloat("playback_speed", 1f)
        val sk = prefs.getBoolean("skip_silence", false)
        exoPlayer.playbackParameters = androidx.media3.common.PlaybackParameters(spd, 1f)
        exoPlayer.skipSilenceEnabled = sk
        _uiState.value = _uiState.value.copy(playbackSpeed = spd, skipSilence = sk)
    }
    fun setPlaybackSpeed(v: Float) {
        exoPlayer.playbackParameters = androidx.media3.common.PlaybackParameters(v, 1f)
        getApplication<Application>().getSharedPreferences("settings_prefs", 0)
            .edit().putFloat("playback_speed", v).apply()
        _uiState.value = _uiState.value.copy(playbackSpeed = v)
    }
    fun setSkipSilence(on: Boolean) {
        exoPlayer.skipSilenceEnabled = on
        getApplication<Application>().getSharedPreferences("settings_prefs", 0)
            .edit().putBoolean("skip_silence", on).apply()
        _uiState.value = _uiState.value.copy(skipSilence = on)
    }
    private var sleepJob: kotlinx.coroutines.Job? = null
    fun setSleepTimer(minutes: Int?, afterSong: Boolean = false) {
        sleepJob?.cancel()
        sleepJob = null
        if (afterSong) {
            _uiState.value = _uiState.value.copy(sleepTimerEndsAt = null, sleepAfterSong = true)
            return
        }
        if (minutes == null) {
            _uiState.value = _uiState.value.copy(sleepTimerEndsAt = null, sleepAfterSong = false)
            return
        }
        val total = minutes * 60_000L
        _uiState.value = _uiState.value.copy(
            sleepTimerEndsAt = System.currentTimeMillis() + total,
            sleepAfterSong = false
        )
        sleepJob = viewModelScope.launch {
            delay(total)
            exoPlayer.pause()
            _uiState.value = _uiState.value.copy(isPlaying = false, sleepTimerEndsAt = null)
            de.du.tobigoatai.UsageTracker.setMusicPlaying(false)
        }
    }
    fun playQueueIndex(index: Int) {
        if (index in _uiState.value.queue.indices) playFromQueue(index)
    }
    fun removeFromQueue(index: Int) {
        val st = _uiState.value
        if (index !in st.queue.indices || index == st.queueIndex) return
        val newQueue = st.queue.toMutableList().also { it.removeAt(index) }
        val newIndex = if (index < st.queueIndex) st.queueIndex - 1 else st.queueIndex
        _uiState.value = st.copy(queue = newQueue, queueIndex = newIndex)
    }
    fun addToQueueNext(song: SearchResult) {
        val st = _uiState.value
        if (st.queue.isEmpty()) return
        val current = st.queue.getOrNull(st.queueIndex)
        if (current?.id == song.id) return
        val list = st.queue.toMutableList()
        val oldPos = list.indexOfFirst { it.id == song.id }
        var curIdx = st.queueIndex
        if (oldPos >= 0) {
            list.removeAt(oldPos)
            if (oldPos < curIdx) curIdx -= 1
        }
        list.add((curIdx + 1).coerceAtMost(list.size), song)
        _uiState.value = st.copy(queue = list, queueIndex = curIdx)
    }
    fun addToQueueEnd(song: SearchResult) {
        val st = _uiState.value
        if (st.queue.isEmpty()) return
        if (st.queue.any { it.id == song.id }) return
        _uiState.value = st.copy(queue = st.queue + song)
    }
    fun queueNextSaved(song: SavedSong) {
        if (_uiState.value.queue.isEmpty()) playPlaylistSongs(listOf(song), 0, false)
        else addToQueueNext(savedToSearchResult(song))
    }
    fun queueEndSaved(song: SavedSong) {
        if (_uiState.value.queue.isEmpty()) playPlaylistSongs(listOf(song), 0, false)
        else addToQueueEnd(savedToSearchResult(song))
    }
    fun playNext() {
        val state = _uiState.value
        if (state.queueIndex + 1 < state.queue.size) {
            playFromQueue(state.queueIndex + 1)
        }
    }
    fun playPrevious() {
        val state = _uiState.value
        if (state.queueIndex - 1 >= 0) {
            playFromQueue(state.queueIndex - 1)
        }
    }
    fun toggleShuffle() {
        val state = _uiState.value
        val newShuffle = !state.shuffle
        _uiState.value = state.copy(shuffle = newShuffle)
        if (newShuffle && state.queue.isNotEmpty()) {
            val current = state.queue.getOrNull(state.queueIndex) ?: return
            val rest = state.queue
                .filter { it.id != current.id }
                .shuffled(Random(System.currentTimeMillis()))
            _uiState.value = _uiState.value.copy(
                queue = listOf(current) + rest,
                queueIndex = 0
            )
        }
    }
    fun download(song: SearchResult) {
        val file = File(musicDir, "${song.id}.mp3")
        if (file.exists()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDownloadingId = song.id)
            try {
                withContext(Dispatchers.IO) {
                    val ytId = videoIdOf(song)
                    if (song.source != "Jamendo" && ytId != null) {
                        val vid = ytId
                        val st = de.du.tobigoatai.FeedStreamResolver.resolveAudio(vid)
                            ?: de.du.tobigoatai.FeedStreamResolver.resolve(vid)
                        val au = st?.audioUrl ?: throw Exception("Stream nicht verfügbar.")
                        val yc = URL(au).openConnection() as HttpURLConnection
                        st.headers.forEach { (k, v) -> yc.setRequestProperty(k, v) }
                        yc.connect()
                        if (yc.responseCode !in 200..299) {
                            val c = yc.responseCode
                            yc.disconnect()
                            throw Exception("Download nicht möglich (HTTP $c, YouTube $vid).")
                        }
                        yc.inputStream.use { input ->
                            FileOutputStream(file).use { output -> input.copyTo(output) }
                        }
                        yc.disconnect()
                        return@withContext
                    }
                    val url = when (song.source) {
                        "Jamendo" -> song.downloadUrl
                        else -> "$audiusApi/tracks/${song.id}/stream?app_name=TobiGOATai"
                    }
                    if (url.isNullOrBlank()) {
                        throw Exception("Download nicht möglich.")
                    }
                    val connection = URL(url).openConnection() as HttpURLConnection
                    connection.setRequestProperty("User-Agent", "TobiGOATai")
                    connection.connect()
                    val code = connection.responseCode
                    if (code != HttpURLConnection.HTTP_OK) {
                        val errorStream = connection.errorStream
                        val errorText = errorStream?.bufferedReader()?.readText() ?: ""
                        connection.disconnect()
                        throw Exception("Download nicht möglich (HTTP $code, ${song.source} ${song.id}). $errorText")
                    }
                    connection.inputStream.use { input ->
                        FileOutputStream(file).use { output ->
                            input.copyTo(output)
                        }
                    }
                    connection.disconnect()
                }
                val saved = SavedSong(
                    id = song.id,
                    title = song.title,
                    artist = song.artist,
            thumbnail = song.thumbnail,
            audioUrl = song.audioUrl,
            downloadUrl = song.downloadUrl,
            source = song.source,
            youtubeVideoId = song.youtubeVideoId,
            isDownloadable = song.isDownloadable
                )
                if (downloadedSongs.none { it.id == song.id }) {
                    downloadedSongs.add(saved)
                }
                saveDownloads(getApplication(), downloadedSongs)
                syncAddDownload(saved)
                _uiState.value = _uiState.value.copy(
                    isDownloadingId = null,
                    downloadedIds = downloadedSongs.filter { File(musicDir, "${it.id}.mp3").exists() }.map { it.id }.toSet(),
                    downloadedSongs = downloadedSongs.toList()
                )
            } catch (e: Exception) {
                file.delete()
                _uiState.value = _uiState.value.copy(
                    isDownloadingId = null,
                    error = e.message ?: "Download fehlgeschlagen"
                )
            }
        }
    }
    private fun syncAddDownload(s: SavedSong) {
        val token = de.du.tobigoatai.feedToken(getApplication())
        if (token.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                de.du.tobigoatai.DownloadsApi.add(token, s.id, s.title, s.artist, s.thumbnail, s.source, s.youtubeVideoId)
            } catch (e: Exception) { }
        }
    }
    fun syncDownloadsFromServer() {
        val token = de.du.tobigoatai.feedToken(getApplication())
        if (token.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val remote = de.du.tobigoatai.DownloadsApi.list(token)
                fun str(o: org.json.JSONObject, k: String): String? =
                    if (o.isNull(k)) null else o.optString(k).takeIf { it.isNotBlank() }
                var changed = false
                for (o in remote) {
                    val id = str(o, "id") ?: continue
                    if (downloadedSongs.any { it.id == id }) continue
                    downloadedSongs.add(
                        SavedSong(
                            id = id,
                            title = str(o, "title") ?: "Unbekannter Titel",
                            artist = str(o, "artist") ?: "",
                            thumbnail = str(o, "thumbnail"),
                            source = str(o, "source"),
                            youtubeVideoId = str(o, "youtubeVideoId")
                        )
                    )
                    changed = true
                }
                val remoteIds = remote.mapNotNull { str(it, "id") }.toSet()
                downloadedSongs.filter { it.id !in remoteIds && File(musicDir, "${it.id}.mp3").exists() }
                    .forEach { syncAddDownload(it) }
                if (changed) {
                    saveDownloads(getApplication(), downloadedSongs)
                    _uiState.value = _uiState.value.copy(
                        downloadedSongs = downloadedSongs.toList(),
                        downloadedIds = downloadedSongs.filter { File(musicDir, "${it.id}.mp3").exists() }.map { it.id }.toSet()
                    )
                }
            } catch (e: Exception) { }
        }
    }
    private fun saveDownloads(app: Application, songs: List<SavedSong>) {
        try {
            downloadsFile.writeText(gson.toJson(songs))
        } catch (e: Exception) {
            // Download bleibt trotzdem erhalten
        }
    }
    init {
        viewModelScope.launch {
            _uiState.map { it.isDownloadingId != null }.distinctUntilChanged().collectLatest { active ->
                if (active) {
                    setDownloadService(true)
                } else {
                    kotlinx.coroutines.delay(2500)
                    setDownloadService(false)
                }
            }
        }
    }
    private fun setDownloadService(on: Boolean) {
        val app = getApplication<android.app.Application>()
        try {
            val i = android.content.Intent(app, de.du.tobigoatai.DownloadKeepAliveService::class.java)
            if (on) androidx.core.content.ContextCompat.startForegroundService(app, i) else app.stopService(i)
        } catch (e: Exception) { }
    }
    fun downloadSaved(song: SavedSong) { download(savedToSearchResult(song)) }
    fun deleteDownload(id: String) {
        File(musicDir, "$id.mp3").delete()
        downloadedSongs.removeAll { it.id == id }
        saveDownloads(getApplication(), downloadedSongs)
        _uiState.value = _uiState.value.copy(
            downloadedIds = downloadedSongs.filter { File(musicDir, "${it.id}.mp3").exists() }.map { it.id }.toSet(),
            downloadedSongs = downloadedSongs.toList()
        )
        val token = de.du.tobigoatai.feedToken(getApplication())
        if (token.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try { de.du.tobigoatai.DownloadsApi.remove(token, id) } catch (e: Exception) { }
        }
    }
    fun downloadAll(songs: List<SavedSong>) {
        viewModelScope.launch {
            for (s in songs) {
                if (File(musicDir, "${s.id}.mp3").exists()) continue
                download(savedToSearchResult(s))
                _uiState.first { it.isDownloadingId == null }
            }
        }
    }
    fun toggleLike(song: SearchResult) {
        val saved = savedSong(song)
        scheduleRecommendationRefresh()
        changeAccountMusic { token ->
            val serverLikes = MusicSyncApi.getLikedSongs(token)
            if (serverLikes.any { it.id == song.id }) {
                MusicSyncApi.removeLike(token, song.id)
            } else {
                MusicSyncApi.addLike(token, saved)
            }
        }
    }
    fun createPlaylistWithSong(name: String, song: SearchResult) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val saved = savedSong(song)
        changeAccountMusic { token ->
            MusicSyncApi.createPlaylist(token, trimmed)
            MusicSyncApi.addToPlaylist(token, trimmed, saved)
        }
    }
    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        changeAccountMusic { token ->
            MusicSyncApi.createPlaylist(token, trimmed)
        }
    }
    fun addToPlaylist(playlist: String, song: SearchResult) {
        val trimmed = playlist.trim()
        if (trimmed.isBlank()) return
        val saved = savedSong(song)
        changeAccountMusic { token ->
            MusicSyncApi.addToPlaylist(token, trimmed, saved)
        }
    }
    fun deletePlaylist(name: String) {
        changeAccountMusic { token ->
            val playlist = MusicSyncApi.getPlaylists(token)
                .firstOrNull { it.name == name }
                ?: error("Playlist nicht gefunden.")
            MusicSyncApi.deletePlaylist(token, playlist.id)
        }
    }
    override fun onCleared() {
        PlayerHolder.player = null
        MusicService.stop(getApplication())
        exoPlayer.release()
        super.onCleared()
    }
}
data class AudiusSearchResponse(
    val data: List<AudiusTrack>? = null
)
data class AudiusTrack(
    val id: String? = null,
    val title: String? = null,
    val user: AudiusUser? = null,
    val artwork: AudiusArtwork? = null,
    val stream: AudiusStream? = null,
    @SerializedName("downloadable")
    val downloadable: Boolean? = false,
    @SerializedName("is_downloadable")
    val isDownloadable: Boolean? = false
)
data class AudiusStream(
    val url: String? = null
)
data class AudiusUser(
    val name: String? = null
)
data class AudiusArtwork(
    @SerializedName("150x150")
    val small: String? = null,
    @SerializedName("480x480")
    val medium: String? = null,
    @SerializedName("1000x1000")
    val large: String? = null
)
data class JamendoResponse(
    val results: List<JamendoTrack>? = null
)
data class JamendoTrack(
    val id: String? = null,
    val name: String? = null,
    @SerializedName("artist_name")
    val artistName: String? = null,
    @SerializedName("album_image")
    val albumImage: String? = null,
    val audio: String? = null,
    val audiodownload: String? = null,
    @SerializedName("audiodownload_allowed")
    val audiodownloadAllowed: Boolean? = false
)
