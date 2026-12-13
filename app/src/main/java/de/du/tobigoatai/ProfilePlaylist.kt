package de.du.tobigoatai

import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.tobigoatai.ui.music.MusicViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object ProfilePlaylistState {
    var items by mutableStateOf<List<VideoItem>?>(null)
    var start by mutableStateOf(0)

    fun open(ids: List<String>, current: String) {
        val list = ids.filter { it.isNotBlank() }.distinct()
        if (list.isEmpty()) return
        items = list.map {
            VideoItem(videoId = it, artist = "", releaseDate = "", views = "")
        }
        start = list.indexOf(current).coerceAtLeast(0)
    }

    fun close() {
        items = null
    }
}

@Composable
fun ProfilePlaylistOverlay(musicViewModel: MusicViewModel) {
    val list = ProfilePlaylistState.items ?: return
    val music by musicViewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current

    var meta by remember { mutableStateOf<Map<String, Pair<String, String>>>(emptyMap()) }
    LaunchedEffect(list) {
        val map = mutableMapOf<String, Pair<String, String>>()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            list.forEach { vi ->
                try {
                    val txt = java.net.URL("https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=${vi.videoId}&format=json").readText()
                    val o = org.json.JSONObject(txt)
                    map[vi.videoId] = o.optString("author_name") to o.optString("title")
                } catch (e: Exception) {}
            }
        }
        meta = map
    }

    LaunchedEffect(list) {
        if (music.isPlaying) musicViewModel.togglePlayPause()
    }
    BackHandler { ProfilePlaylistState.close() }

    val pagerState = rememberPagerState(
        initialPage = ProfilePlaylistState.start,
        pageCount = { list.size }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColor("feed_bg"))
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            if (page >= list.size) return@VerticalPager
            val item = list[page]
            val isCurrentPage = pagerState.currentPage == page

            key(item.videoId) {
                val heartScale = remember { Animatable(1f) }
                var showHeart by remember { mutableStateOf(false) }

                fun likeWithPop() {
                    val wasLiked = LikedVideosStore.isLiked(item.videoId)
                    LikedVideosStore.toggle(item)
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
                    if (isCurrentPage) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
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
                                                    src="https://www.youtube-nocookie.com/embed/${item.videoId}?enablejsapi=1&autoplay=${PlaybackPrefs.autoplayParam(ctx)}&mute=0&controls=1&rel=0&playsinline=1"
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

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.75f)
                            .pointerInput(item.videoId) {
                                detectTapGestures(onDoubleTap = { likeWithPop() })
                            }
                    )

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

                    var showShareSheet by remember { mutableStateOf(false) }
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

                    var shareStatus by remember { mutableStateOf<String?>(null) }
                    ShareStatusBanner(shareStatus) { shareStatus = null }
                    if (showShareSheet) {
                        ShareVideoSheet(
                            video = item,
                            token = feedToken(ctx),
                            onDismiss = { showShareSheet = false },
                            onSend = { peerId, text ->
                                scope.launch {
                                    try {
                                        val tk = feedToken(ctx)
                                        val owner = ownerIdFromJwt(tk)
                                        if (tk.isBlank() || owner.isBlank()) {
                                            shareStatus = "Teilen: Token/Nutzer fehlt"
                                        } else {
                                            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                LocalChatStore(ctx, owner).use { it.queueOutgoing(peerId, text) }
                                                ChatTransport.sync(ctx, owner, peerId, tk, activePeerId = null)
                                            }
                                            shareStatus = if (res.sent > 0) "Geteilt (${res.sent})" else "Nicht gesendet (0)"
                                        }
                                    } catch (e: Exception) {
                                        shareStatus = "Teilen fehlgeschlagen: ${e.message}"
                                    }
                                }
                            }
                        )
                    }

                    if (showPlaylistSheet) {
                        VideoPlaylistSheet(
                            videoId = item.videoId,
                            onDismiss = { showPlaylistSheet = false },
                            onSaved = { showPlaylistSheet = false }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 80.dp, top = 16.dp, bottom = 96.dp)
                    ) {
                        Text(
                            text = meta[item.videoId]?.first ?: "",
                            color = themeColor("feed_text"),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = meta[item.videoId]?.second ?: "",
                            color = themeColor("feed_text").copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = { ProfilePlaylistState.close() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(4.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Zurück",
                tint = themeColor("feed_text")
            )
        }
    }
}
