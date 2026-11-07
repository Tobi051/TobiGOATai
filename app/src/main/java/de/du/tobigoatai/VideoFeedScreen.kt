package de.du.tobigoatai

import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class VideoItem(
    val videoId: String,
    val artist: String,
    val releaseDate: String,
    val views: String
)

@Composable
fun VideoFeedScreen() {
    val apiKey = "AIzaSyC1Ox7-b7jlFWpQ-UND8-VvvwgZ-bJsUTk"
    val items = remember { mutableStateListOf<VideoItem>() }
    var nextPageToken by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { items.size })

    fun loadMore() {
        if (isLoading) return
        isLoading = true
        scope.launch {
            try {
                val url = buildString {
                    append("https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics&chart=mostPopular&regionCode=DEregionCode=DE&maxResults=10videoCategoryId=10regionCode=DE&maxResults=10maxResults=10")
                    if (nextPageToken != null) append("&pageToken=$nextPageToken")
                    append("&key=$apiKey")
                }
                val response = withContext(Dispatchers.IO) {
                    val conn = URL(url).openConnection() as HttpURLConnection
                    conn.connect()
                    conn.inputStream.bufferedReader().readText()
                }
                val json = JSONObject(response)
                val token = json.optString("nextPageToken", "")
                nextPageToken = if (token.isNotEmpty()) token else null
                val arr = json.getJSONArray("items")
                for (i in 0 until arr.length()) {
                    val v = arr.getJSONObject(i)
                    val id = v.getString("id")
                    val snip = v.getJSONObject("snippet")
                    val stats = v.optJSONObject("statistics")
                    val artist = snip.optString("channelTitle", "Unbekannt")
                    val views = formatViews(stats?.optLong("viewCount", 0) ?: 0)
                    val raw = snip.optString("publishedAt", "")
                    val date = if (raw.length >= 10) {
                        val p = raw.substring(0, 10).split("-")
                        "${p[2]}.${p[1]}.${p[0]}"
                    } else ""
                    val item = VideoItem(id, artist, date, views)
                    if (items.none { it.videoId == id }) items.add(item)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadMore() }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (page >= items.size - 2 && nextPageToken != null && !isLoading) {
                loadMore()
            }
        }
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        if (page >= items.size) return@VerticalPager
        val item = items[page]
        val isCurrentPage = pagerState.currentPage == page

        key(item.videoId) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    if (isCurrentPage) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { context ->
                                WebView(context).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    webViewClient = WebViewClient()
                                    webChromeClient = WebChromeClient()

                                    val html = """
                                        <!DOCTYPE html>
                                        <html>
                                        <body style="margin:0;padding:0;background:#000;overflow:hidden;">
                                            <div style="position:fixed;inset:0;overflow:hidden;">
                                                <iframe
                                                    width="100%"
                                                    height="100%"
                                                    src="https://www.youtube-nocookie.com/embed/${item.videoId}?autoplay=1&mute=0&controls=1&rel=0&playsinline=1"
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
                            onRelease = { webView ->
                                webView.stopLoading()
                                webView.loadUrl("about:blank")
                            }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = item.artist,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = item.views,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = item.releaseDate,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

fun formatViews(count: Long): String = when {
    count >= 1_000_000 -> String.format("%.1f Mio. Aufrufe", count / 1_000_000.0).replace(".", ",")
    count >= 1_000 -> "${count / 1_000} Tsd. Aufrufe"
    else -> "$count Aufrufe"
}
