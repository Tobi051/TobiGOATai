package de.du.tobigoatai
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Send
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.zIndex

import android.content.Context
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tobigoatai.ui.music.MusicScreen
import androidx.compose.runtime.collectAsState
import com.tobigoatai.ui.music.MusicViewModel
import com.tobigoatai.ui.music.SearchResult
import com.tobigoatai.ui.music.YouTubePlayerBridge
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.MoreVert

data class VideoItem(
    val videoId: String,
    val artist: String,
    val releaseDate: String,
    val views: String,
    val title: String = ""
)

@Composable
fun VideoFeedScreen(musicViewModel: MusicViewModel) {
val apiKeys = listOf("server")
val apiKey: String = "server"
    val context = LocalContext.current
    remember { LikedVideosStore.init(context); true }
    remember {
        VideoPlaylistStore.init(context)
        VideoPlaylistStore.setUser(ownerIdFromJwt(feedToken(context)))
        VideoPlaylistStore.setToken(feedToken(context))
        VideoPlaylistStore.syncFromServer()
        true
    }
    remember { SafeSearchStore.init(context); true }
    val prefs = remember { context.getSharedPreferences("tobigoatai", Context.MODE_PRIVATE) }
    val seenIds = remember { mutableStateOf(prefs.getStringSet("seenIds", emptySet())!!.toMutableSet()) }
    val items = remember { mutableStateListOf<VideoItem>() }
    var nextPageToken by remember { mutableStateOf<String?>(null) }
    var useSearch by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf<String?>(null) }
    var autoLoadAllowed by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showMusicSearch by remember { mutableStateOf(false) }
    var feedMode by remember { mutableStateOf("foryou") }
    val musicState by musicViewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { musicViewModel.loadRecommendations() }
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("videoLikesMigratedV1", false)) {
            LikedVideosStore.allLikedVideos().forEach { item ->
                musicViewModel.toggleLike(
                    SearchResult(
                        id = item.videoId,
                        title = item.title.ifBlank { item.artist },
                        artist = item.artist,
                        thumbnail = "https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg",
                        source = "YouTube",
                        youtubeVideoId = item.videoId
                    )
                )
            }
            prefs.edit().putBoolean("videoLikesMigratedV1", true).apply()
        }
    }
    var likeQueryIndex by remember { mutableStateOf(0) }
    var randomQueryIndex by remember { mutableStateOf(0) }
    var chartRegionIndex by remember { mutableStateOf(0) }
    var lastQueryWasLike by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val likedVersion by LikedVideosStore.likedVideosVersion
    val pagerState = rememberPagerState(pageCount = { items.size })
    LaunchedEffect(feedMode, musicState.recommendations, musicState.likedSongs.size, musicState.recentArtists.size) {
        musicViewModel.loadRecommendations()
        if (feedMode == "foryou" && musicState.recommendations.isNotEmpty()) {
            val insertAt = if (items.isEmpty()) 0 else (pagerState.currentPage + 1).coerceAtMost(items.size)
            musicState.recommendations.asReversed().forEach { song ->
                val vid = song.youtubeVideoId ?: return@forEach
                if (items.none { it.videoId == vid }) {
                    items.add(insertAt, VideoItem(vid, song.artist, "", "", song.title))
                }
            }
        }
    }

    fun buildUrl(token: String?): String {
        return if (!useSearch) {
            buildString {
                append("https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics,contentDetails&chart=mostPopular&regionCode=DE&videoCategoryId=10&maxResults=50")
                if (token != null) append("&pageToken=$token")
                append("&key=$apiKey")
            }
        } else {
            val randomQueries = listOf(
                "official music video",
                "official audio",
                "vevo official music video",
                "new music videos 2026",
                "top music videos 2026",
                "pop official music video",
                "hip hop official music video",
                "rap official music video",
                "official music video 2026"
            )
            val specialQueries = listOf(
                "looksmaxxing songs",
                "gym motivation song",
                "sigma song",
                "motivation song official music video"
            )

            fun nextQuery(): String {
                if (feedMode == "all") {
                    lastQueryWasLike = false
                    return randomQueries[randomQueryIndex++ % randomQueries.size]
                }

                val recent = LikedVideosStore.recentLikedVideos()
                val artists = recent
                    .map { it.artist.trim() }
                    .filter { it.isNotBlank() && !it.equals("YouTube", ignoreCase = true) }
                    .distinct()
                val likeQueries = artists.take(6).map { "$it official music video" }

                return if (!lastQueryWasLike && likeQueries.isNotEmpty()) {
                    lastQueryWasLike = true
                    likeQueries[likeQueryIndex++ % likeQueries.size]
                } else {
                    lastQueryWasLike = false
                    val useSpecial = (randomQueryIndex % 5) == 4
                    val pool = if (useSpecial) specialQueries else randomQueries
                    pool[randomQueryIndex++ % pool.size]
                }
            }

            val q = searchQuery ?: nextQuery().also { searchQuery = it }
            buildString {
                append("https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&safeSearch=${if (SafeSearchStore.enabled.value) "strict" else "none"}&videoCategoryId=10&order=relevance&relevanceLanguage=de&maxResults=25&q=")
                append(URLEncoder.encode(q + " -live -reaction -clip -shorts -auftritt -mashup", "UTF-8"))
                if (token != null) append("&pageToken=$token")
                append("&key=$apiKey")
            }
        }
    }

    fun fetchJson(url: String): Pair<Int, String> {
        var target = url
        val ytBase = "https://www.googleapis.com/youtube/v3/"
        if (url.startsWith(ytBase)) {
            val rest = url.removePrefix(ytBase)
            val endpoint = rest.substringBefore("?")
            val query = rest.substringAfter("?", "").split("&").filter { it.isNotEmpty() && !it.startsWith("key=") }.joinToString("&")
            target = ServerApi.baseUrl + "/api/yt/" + endpoint + (if (query.isNotEmpty()) "?" + query else "")
        }
        val conn = URL(target).openConnection() as HttpURLConnection
        conn.connectTimeout = 70000
        conn.readTimeout = 70000
        val tk = ServerApi.authToken
        if (tk != null) conn.setRequestProperty("Authorization", "Bearer " + tk)
        conn.connect()
        val code = conn.responseCode
        val stream = if (code == 200) conn.inputStream else conn.errorStream
        return Pair(code, stream?.bufferedReader()?.readText() ?: "")
    }

    fun addFromVideosResponse(json: JSONObject): Int {
        val arr = json.getJSONArray("items")
        var added = 0
        for (i in 0 until arr.length()) {
            val v = arr.getJSONObject(i)
            val id = v.getString("id")
            if (items.any { it.videoId == id }) continue
            if (seenIds.value.contains(id)) continue
            val snip = v.getJSONObject("snippet")
            val stats = v.optJSONObject("statistics")
            val artist = snip.optString("channelTitle", "Unbekannt")
            val title = snip.optString("title", "").lowercase()
            val channel = artist.lowercase()
            val bad = listOf(" ai ", "ai ", "a.i.", "suno", "udio", "cover", "mashup", "nightcore", "slowed", "sped up", "type beat", "instrumental", "karaoke", "podcast", "interview", "compilation", "mix", "dj set", "live set", "reaction", "tier", "animal", "horse", "pferd", "ai generated", "ai music", "ai song", "lyric video", "lyrics", "visualizer", "fan made", "8d audio", "bass boosted", "remix", "lofi", "lo-fi", "phonk", "parody", "meme", "funny", "bootleg", "megamix", "vip mix", "extended mix", "club mix", "radio edit", "slowed reverb", "status video", "whatsapp status", "vlog", "asmr", "unboxing", "tutorial", "review", "top 10", "best of", "merge verses", "vyrma", "ravnir", "dj gg", "gates aura", "midnight-riddim", "ndou advocate", "hymo music", "melody mesh", "phoveo entertainment", "ag&l vibe", "king yc zambia", "mitsu tauren", "hd love official music")
            if (bad.any { title.contains(it) || channel.contains(it) }) continue
            val dur = v.optJSONObject("contentDetails")?.optString("duration", "") ?: ""
            val seconds = parseIsoDuration(dur)
            if (seconds in 1..60) continue
            if (title.contains("#shorts") || title.contains("shorts")) continue
            val strict = listOf("official", "vevo", "records", "music video", "official audio", "- topic")
            if (!strict.any { title.contains(it) || channel.contains(it) }) continue
            if (true) {
                val explicit = listOf("explicit", "nsfw", "porn", "sex", "sexy", "nude", "naked", "xxx", "18+", "erotic", "lewd", "onlyfans", "twerk", "lingerie", "bikini", "striptease", "strip tease", "hentai", "sexy girls", "hot girls", "seductive", "sensual")
                if (SafeSearchStore.enabled.value && explicit.any { title.contains(it) || channel.contains(it) }) continue
            }
            val raw = snip.optString("publishedAt", "")
            val date = if (raw.length >= 10) {
                val p = raw.substring(0, 10).split("-")
                "${p[2]}.${p[1]}.${p[0]}"
            } else ""
            val viewCount = stats?.optLong("viewCount", 0) ?: 0
            if (viewCount < 10000) continue
            val views = formatViews(stats?.optLong("viewCount", 0) ?: 0)
            items.add(VideoItem(id, artist, date, views, snip.optString("title", "")))
            added++
        }
        return added
    }

    fun loadMore() {
        if (isLoading) return
        isLoading = true
        errorMessage = null

        scope.launch {
            val initialCount = items.size
            var chartsRan = false

            suspend fun loadCharts() {
                if (chartsRan) return
                chartsRan = true
                val regions = listOf(
                    "DE", "US", "GB", "FR", "ES", "IT", "NL", "AT", "CH", "CA",
                    "AU", "BR", "MX", "SE", "PL", "TR", "IN", "JP", "KR"
                )
                var tries = 0
                while (tries < 4 && items.size - initialCount < 6) {
                    tries++
                    val region = regions[chartRegionIndex++ % regions.size]
                    try {
                        for (k in apiKeys) {
                            val url = "https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics,contentDetails&chart=mostPopular&regionCode=$region&videoCategoryId=10&maxResults=50&key=$k"
                            val response = withContext(Dispatchers.IO) { fetchJson(url) }
                            if (response.first == 200) {
                                addFromVideosResponse(JSONObject(response.second))
                                break
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            fun checkedJson(response: Pair<Int, String>): JSONObject {
                if (response.first != 200) {
                    val reason = runCatching {
                        val error = JSONObject(response.second)
                            .optJSONObject("error")
                        error?.optJSONArray("errors")
                            ?.optJSONObject(0)
                            ?.optString("reason")
                            ?.takeIf { it.isNotBlank() }
                            ?: error?.optString("message")
                    }.getOrNull()

                    throw java.io.IOException(
                        "YouTube HTTP ${response.first}: ${reason ?: "Anfrage fehlgeschlagen"}"
                    )
                }
                return JSONObject(response.second)
            }

            try {
                try {
                if (feedMode == "all") loadCharts()
                var attempts = 0
                while (attempts < 2 && items.size - initialCount < 6) {
                    attempts++
                    val requestUsesSearch = useSearch
val beforeCount = items.size
                    val url = buildUrl(nextPageToken)
                    val response = withContext(Dispatchers.IO) {
                        fetchJson(url)
                    }
                    val json = checkedJson(response)
                    val followingToken = json.optString("nextPageToken", "")
                        .takeIf { it.isNotBlank() }

                    if (!requestUsesSearch) {
                        addFromVideosResponse(json)
                    } else {
                        val results = json.getJSONArray("items")
                        val ids = mutableListOf<String>()

                        for (i in 0 until results.length()) {
                            val id = results.optJSONObject(i)
                                ?.optJSONObject("id")
                                ?.optString("videoId", "")
                                .orEmpty()

                            if (id.isBlank()) continue
                            if (seenIds.value.contains(id)) continue
                            if (items.any { it.videoId == id }) continue
                            ids.add(id)
                        }

                        if (ids.isNotEmpty()) {
                            val detailsUrl =
                                "https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics,contentDetails&id=${ids.distinct().joinToString(",")}&key=$apiKey"

                            val details = withContext(Dispatchers.IO) {
                                fetchJson(detailsUrl)
                            }
                            addFromVideosResponse(checkedJson(details))
                        }
                    }

if (requestUsesSearch && items.size == beforeCount) searchQuery = null
                    nextPageToken = followingToken
                    if (followingToken == null) {
                        useSearch = true
                        searchQuery = null
                    }
                }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                if (items.size - initialCount < 6) loadCharts()

                if (items.size - initialCount < 6) {
                    val fallbackQuery = listOf(
                        "official music video",
                        "official audio",
                        "vevo official music video",
                        "pop official music video",
                        "hip hop official music video",
                        "rap official music video",
                        "rock official music video",
                        "new official music video"
                    ).random()

                    val fallbackVideos = InvidiousFallback.searchVideos(fallbackQuery)
                    val existingIds = items.map { it.videoId }.toSet()
                    val freshFallback = fallbackVideos.filter {
                        it.videoId.isNotBlank() &&
                        it.videoId !in existingIds &&
                        !seenIds.value.contains(it.videoId)
                    }

                    if (freshFallback.isNotEmpty()) {
                        items.addAll(freshFallback.take(20))
                    }
                }

                if (items.size > initialCount) {
                    FeedCache.saveVideos(feedMode, items.toList())
                }

                if (items.size == initialCount) {
                    val cachedVideos = FeedCache.getCachedVideos(feedMode)
                    val existingIds = items.map { it.videoId }.toSet()
                    val cachedNew = cachedVideos.filter { it.videoId !in existingIds }

                    if (cachedNew.isNotEmpty()) {
                        items.addAll(cachedNew.take(30))
                    }
                }

                if (items.size == initialCount) {
                    val otherMode = if (feedMode == "all") "foryou" else "all"
                    val otherCached = FeedCache.getCachedVideos(otherMode)
                    val existingIds = items.map { it.videoId }.toSet()
                    val otherNew = otherCached.filter { it.videoId !in existingIds }

                    if (otherNew.isNotEmpty()) {
                        items.addAll(otherNew.take(30))
                    }
                }

                if (items.isEmpty()) {
                    val emergency = listOf(
                        VideoItem("dQw4w9WgXcQ", "Rick Astley", "", ""),
                        VideoItem("kJQP7kiw5Fk", "Luis Fonsi", "", ""),
                        VideoItem("9bZkp7q19f0", "PSY", "", ""),
                        VideoItem("JGwWNGJdvx8", "Ed Sheeran", "", ""),
                        VideoItem("RgKAFK5djSk", "Wiz Khalifa", "", ""),
                        VideoItem("OPf0YbXqDm0", "Mark Ronson", "", ""),
                        VideoItem("fJ9rUzIMcZQ", "Queen", "", ""),
                        VideoItem("YQHsXMglC9A", "Adele", "", ""),
                        VideoItem("hT_nvWreIhg", "OneRepublic", "", ""),
                        VideoItem("CevxZvSJLk8", "Katy Perry", "", ""),
                        VideoItem("e-ORhEE9VVg", "Taylor Swift", "", ""),
                        VideoItem("09R8_2nJtjg", "Maroon 5", "", ""),
                        VideoItem("lp-EO5I60KA", "Ed Sheeran", "", ""),
                        VideoItem("nfWlot6h_JM", "Taylor Swift", "", ""),
                        VideoItem("kffacxfA7G4", "Justin Bieber", "", "")
                    )
                    items.addAll(emergency.shuffled())
                }

                if (items.size > initialCount || items.isNotEmpty()) {
                    errorMessage = null
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage =
                    "Fehler: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                if (items.size > initialCount) FeedRefresh.emptyRetryCount = 0 else FeedRefresh.emptyRetryCount++
autoLoadAllowed = errorMessage == null
                isLoading = false
                if (FeedRefresh.pendingRefresh.value) { FeedRefresh.pendingRefresh.value = false; nextPageToken = null; searchQuery = null; useSearch = true; loadMore() }
            }
        }
    }

    LaunchedEffect(Unit) { snapshotFlow { YouTubePlayerBridge.requestedVideoId.value }.collect { requestedId ->
        val videoId = requestedId ?: return@collect
        YouTubePlayerBridge.requestedVideoId.value = null
        showMusicSearch = false
        val existingIndex = items.indexOfFirst { it.videoId == videoId }
        if (existingIndex >= 0) {
            pagerState.scrollToPage(existingIndex)
        } else {
            val response = withContext(Dispatchers.IO) {
fetchJson("https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics&id=$videoId&key=$apiKey")
            }
            if (response.first == 200) {
                val json = JSONObject(response.second)
                val video = json.optJSONArray("items")?.optJSONObject(0)
                if (video != null) {
                    val snippet = video.optJSONObject("snippet")
                    val stats = video.optJSONObject("statistics")
                    items.add(
                        0,
                        VideoItem(
                            videoId = videoId,
                            artist = snippet?.optString("channelTitle", "YouTube") ?: "YouTube",
                            releaseDate = snippet?.optString("publishedAt", "")?.take(10) ?: "",
                            views = formatViews(stats?.optLong("viewCount", 0) ?: 0)
                        )
                    )
                    pagerState.scrollToPage(0)
                }
            }
        }
    }

    } ; LaunchedEffect(Unit) { loadMore() }

    LaunchedEffect(FeedRefresh.counter.value) {
        if (FeedRefresh.counter.value > 0) { FeedRefresh.emptyRetryCount = 0
            if (isLoading) { FeedRefresh.pendingRefresh.value = true; return@LaunchedEffect }
            nextPageToken = null
            searchQuery = null
            useSearch = true
            loadMore()
        }
    }

    LaunchedEffect(feedMode) {
        if (isLoading) {
            FeedRefresh.pendingRefresh.value = true
            return@LaunchedEffect
        }
        items.clear()
        nextPageToken = null
        searchQuery = null
        likeQueryIndex = 0
        randomQueryIndex = 0
        lastQueryWasLike = false
        useSearch = true
        loadMore()
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { Triple(pagerState.currentPage, items.size, isLoading) }.collect { (page, count, loading) ->
            items.getOrNull(page)?.let { current ->
                seenIds.value.add(current.videoId)
                UsageTracker.videoViewed(current.videoId)
                prefs.edit().putStringSet("seenIds", seenIds.value.toSet()).apply()
            }
            if (page >= count - 2) {
                if (loading || !autoLoadAllowed) return@collect
                loadMore()
            }
        }
    }

    if (showMusicSearch) {
        Dialog(onDismissRequest = { showMusicSearch = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(themeColor("feed_bg"))
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(top = 56.dp)) { MusicScreen(searchOnly = true) }
                IconButton(
                    onClick = { showMusicSearch = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = tr("Schließen"), tint = themeColor("feed_text"))
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColor("feed_bg"))
    ) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .zIndex(10f)
                                .statusBarsPadding()
                                .padding(top = 4.dp)
                        ) {
                            Text(
                                text = "Allgemein",
                                color = if (feedMode == "all") themeColor("feed_text") else themeColor("feed_muted"),
                                fontWeight = if (feedMode == "all") FontWeight.Bold else FontWeight.Normal,
                                fontSize = 18.sp,
                                modifier = Modifier
                                    .clickable {
                                        if (feedMode != "all") feedMode = "all"
                                    }
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = "For You",
                                color = if (feedMode == "foryou") themeColor("feed_text") else themeColor("feed_muted"),
                                fontWeight = if (feedMode == "foryou") FontWeight.Bold else FontWeight.Normal,
                                fontSize = 18.sp,
                                modifier = Modifier
                                    .clickable {
                                        if (feedMode != "foryou") feedMode = "foryou"
                                    }
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        IconButton(
                            onClick = { showMusicSearch = true },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .zIndex(10f)
                                .padding(top = 84.dp, end = 16.dp)
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = tr("Suche"),
                                tint = themeColor("feed_text")
                            )
                        }
if (items.isEmpty() && !isLoading) {
            Text(
                text = errorMessage ?: "Keine neuen passenden Videos gefunden. Bitte erneut aktualisieren.",
                color = themeColor("feed_text"),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp)
            )
        } else if (items.isEmpty() && isLoading) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = themeColor("feed_text"))
                Spacer(Modifier.height(8.dp))
                Text(tr("Lade Videos..."), color = themeColor("feed_text"))
            }
        } else {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                if (page >= items.size) return@VerticalPager
                val item = items[page]
                val isCurrentPage = pagerState.currentPage == page

                key(item.videoId) {
                    val heartScale = remember { Animatable(1f) }
                    var showHeart by remember { mutableStateOf(false) }

                    fun likeWithPop() {
                        val wasLiked = LikedVideosStore.isLiked(item.videoId)
                        val musicLiked = musicState.likedSongs.any { it.youtubeVideoId == item.videoId || it.id == item.videoId }
                        LikedVideosStore.toggle(item)
                        if (musicLiked == wasLiked) musicViewModel.toggleLike(
                            SearchResult(
                                id = item.videoId,
                                title = item.title.ifBlank { item.artist },
                                artist = item.artist,
                                thumbnail = "https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg",
                                source = "YouTube",
                                youtubeVideoId = item.videoId
                            )
                        )
                        if (!wasLiked) {
                            showHeart = true
                            scope.launch {
                                heartScale.snapTo(0.4f)
                                heartScale.animateTo(1.5f, tween(150))
                                heartScale.animateTo(1f, tween(250))
                                delay(500)
                                showHeart = false
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(themeColor("feed_bg"))
                            .statusBarsPadding()
                    ) {
                        val playerWebView = remember { mutableStateOf<WebView?>(null) }
                        var isVideoPlaying by remember(item.videoId) { mutableStateOf(!musicViewModel.uiState.value.isPlaying) }
                        val musicIsPlaying = musicViewModel.uiState.collectAsState().value.isPlaying
                        LaunchedEffect(musicIsPlaying, item.videoId) { if (musicIsPlaying) isVideoPlaying = false }
                        var fetchedDate by remember(item.videoId) { mutableStateOf("") }
                        LaunchedEffect(item.videoId) {
                            if (item.releaseDate.isBlank()) fetchedDate = VideoDateResolver.get(item.videoId)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxSize()
                                .background(themeColor("feed_bg"))
                        ) {
                            if (isCurrentPage) {

                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            playerWebView.value = this
                                            settings.javaScriptEnabled = true
                                            settings.domStorageEnabled = true
                                            settings.mediaPlaybackRequiresUserGesture = false
                                            webViewClient = WebViewClient()
                                            webChromeClient = WebChromeClient()

                                            val html = """
                                                <!DOCTYPE html>
                                                <html>
                                                <body style="margin:0;padding:0;background:#000;overflow:hidden;">
                                                    <style>html,body{background:#000!important;} iframe{pointer-events:none;} .ytp-chrome-top,.ytp-chrome-bottom,.ytp-gradient-top,.ytp-gradient-bottom,.ytp-pause-overlay,.ytp-show-cards-title{display:none!important;}</style>
                                                    <div style="position:fixed;inset:0;overflow:hidden;">
                                                        <iframe
                                                            width="100%"
                                                            height="100%"
                                                            src="https://www.youtube-nocookie.com/embed/${item.videoId}?enablejsapi=1&autoplay=${if (musicViewModel.uiState.value.isPlaying) "0" else PlaybackPrefs.autoplayParam(ctx)}&mute=0&controls=0&rel=0&playsinline=1&modestbranding=1&iv_load_policy=3&fs=0&disablekb=1&showinfo=0&color=black"
                                                            title="YouTube video player"
                                                            referrerpolicy="strict-origin-when-cross-origin"
                                                            frameborder="0"
                                                            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                                                            allowfullscreen
                                                            style="position:absolute;top:50%;left:50%;width:100%;height:100%;min-width:177.78vh;min-height:56.25vw;transform:translate(-50%,-50%);border:0;">
                                                        </iframe>
                                                    </div>
                                                </body>
                                                </html>
                                            """.trimIndent()

                                            loadDataWithBaseURL(
                                                "https://com.tobigoatai/",
                                                html,
                                                "text/html",
                                                "utf-8",
                                                null
                                            )
                                        }
                                    },
update = { webView ->
    val command = if (isVideoPlaying) "playVideo" else "pauseVideo"
    webView.evaluateJavascript(
        """document.querySelector("iframe")?.contentWindow?.postMessage(JSON.stringify({event:"command",func:"$command",args:[]}), "https://www.youtube-nocookie.com");""",
        null
    )
},
                                    onRelease = { webView ->
                                        webView.stopLoading()
                                        webView.loadUrl("about:blank")
                                    }
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            val wv = playerWebView.value ?: return@clickable
                                            val cmd = if (isVideoPlaying) "pauseVideo" else "playVideo"
                                            wv.evaluateJavascript(
                                                """document.querySelector("iframe")?.contentWindow?.postMessage(JSON.stringify({event:"command",func:"$cmd",args:[]}), "https://www.youtube-nocookie.com");""",
                                                null
                                            )
                                            isVideoPlaying = !isVideoPlaying
                                        }
                                )
                            }
                        }

                        // Schwarze Balken über den YouTube-Leisten (oben/unten neben dem 16:9-Video)
                        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val barHeight = (((maxHeight - maxWidth * 9f / 16f) / 2f) * 0.55f).coerceAtLeast(0.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .align(Alignment.TopCenter)
                                    .background(Color.Black)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .align(Alignment.BottomCenter)
                                    .background(Color.Black)
                            )
                        }

                        // Doppeltipp aufs Video = liken mit Herz-Pop (obere 75%, YouTube-Steuerung unten bleibt frei)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.75f)
                                .pointerInput(item.videoId) {
                                    detectTapGestures(
                                        onTap = {
                                            val wv = playerWebView.value
                                            if (wv != null) {
                                                val cmd = if (isVideoPlaying) "pauseVideo" else "playVideo"
                                                wv.evaluateJavascript(
                                                    """document.querySelector("iframe")?.contentWindow?.postMessage(JSON.stringify({event:"command",func:"$cmd",args:[]}), "https://www.youtube-nocookie.com");""",
                                                    null
                                                )
                                                isVideoPlaying = !isVideoPlaying
                                            }
                                        },
                                        onDoubleTap = {
                                            likeWithPop()
                                        }
                                    )
                                }
                        )

                        // Herz-Pop in der Mitte
                        if (showHeart) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = Color.Red,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(100.dp)
                                    .graphicsLayer {
                                        scaleX = heartScale.value
                                        scaleY = heartScale.value
                                    }
                            )
                        }

                        // Aktions-Buttons rechts (Overlay, Videobereich unveraendert)
                        var showShareSheet by remember { mutableStateOf(false) }
                        var shareStatus by remember { mutableStateOf<String?>(null) }
                        ShareStatusBanner(shareStatus) { shareStatus = null }
                        var showPlaylistSheet by remember { mutableStateOf(false) }
                        VideoActionRail(
                            liked = LikedVideosStore.isLiked(item.videoId),
                            onLikeClick = { likeWithPop() },
                            onShareClick = { showShareSheet = true },
                            onAddToPlaylistClick = { showPlaylistSheet = true },
                            onMoreClick = { },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 12.dp)
                        )

                        if (showShareSheet) {
                            ShareVideoSheet(
                                video = item,
                                token = feedToken(context),
                                onDismiss = { showShareSheet = false },
                                onSend = { peerId, text ->
                                    scope.launch {
                                        val tk = feedToken(context)
                                        val owner = ownerIdFromJwt(tk)
                                        if (tk.isBlank() || owner.isBlank()) {
                                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                shareStatus = "Teilen: Token/Nutzer fehlt"
                                            }
                                            return@launch
                                        }
                                        try {
                                            val res = withContext(Dispatchers.IO) {
                                                LocalChatStore(context, owner).use { it.queueOutgoing(peerId, text) }
                                                ChatTransport.sync(context, owner, peerId, tk, activePeerId = null)
                                            }
                                            val msg = if (res.sent > 0) "Geteilt (${res.sent})" else "Nicht gesendet (0)"
                                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                shareStatus = msg
                                            }
                                        } catch (e: Exception) {
                                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                shareStatus = "Teilen fehlgeschlagen: ${e.message}"
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        if (showPlaylistSheet) {
                            VideoPlaylistSheet(
                                song = SearchResult(
                                    id = item.videoId,
                                    title = item.title.ifBlank { item.artist },
                                    artist = item.artist,
                                    thumbnail = "https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg",
                                    source = "YouTube",
                                    youtubeVideoId = item.videoId
                                ),
                                playlists = musicState.playlists,
                                onDismiss = { showPlaylistSheet = false },
                                onSaved = { showPlaylistSheet = false },
                                onCreatePlaylist = { name ->
                                    musicViewModel.createPlaylistWithSong(name, SearchResult(
                                        id = item.videoId,
                                        title = item.title.ifBlank { item.artist },
                                        artist = item.artist,
                                        thumbnail = "https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg",
                                        source = "YouTube",
                                        youtubeVideoId = item.videoId
                                    ))
                                },
                                onAddToPlaylist = { name ->
                                    musicViewModel.addToPlaylist(name, SearchResult(
                                        id = item.videoId,
                                        title = item.title.ifBlank { item.artist },
                                        artist = item.artist,
                                        thumbnail = "https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg",
                                        source = "YouTube",
                                        youtubeVideoId = item.videoId
                                    ))
                                }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = item.artist,
                                color = themeColor("feed_text"),
                                style = MaterialTheme.typography.titleLarge
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = item.title,
                                color = themeColor("feed_text").copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = item.releaseDate.ifBlank { fetchedDate },
                                color = themeColor("feed_text").copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

fun parseIsoDuration(iso: String): Int {
    val h = Regex("(\\d+)H").find(iso)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val m = Regex("(\\d+)M").find(iso)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val s = Regex("(\\d+)S").find(iso)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    return h * 3600 + m * 60 + s
}
fun formatViews(count: Long): String = when {
    count >= 1_000_000 -> String.format("%.1f Mio. Aufrufe", count / 1_000_000.0).replace(".", ",")
    count >= 1_000 -> "${count / 1_000} Tsd. Aufrufe"
    else -> "$count Aufrufe"
}

internal fun feedToken(context: android.content.Context): String {
    val p = context.getSharedPreferences("tobigoatai", android.content.Context.MODE_PRIVATE)
    for (k in listOf("authToken", "token", "jwt", "sessionToken")) {
        val v = p.getString(k, null)
        if (!v.isNullOrBlank()) return v
    }
    return ""
}

internal fun ownerIdFromJwt(token: String): String {
    return try {
        val parts = token.split(".")
        if (parts.size < 2) return ""
        val json = android.util.Base64.decode(
            parts[1],
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        ).toString(Charsets.UTF_8)
        val o = org.json.JSONObject(json)
        o.optString("id").ifBlank { o.optString("sub") }.ifBlank { o.optString("userId") }
    } catch (_: Exception) { "" }
}

@Composable
private fun FeedActionButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
