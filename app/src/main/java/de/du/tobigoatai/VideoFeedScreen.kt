package de.du.tobigoatai

import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

data class VideoItem(
    val artist: String,
    val releaseDate: String,
    val views: String,
    val videoId: String
)

@Composable
fun VideoFeedScreen() {
    val items = listOf(
        VideoItem(
            artist = "Test Künstler 1",
            releaseDate = "12.03.2024",
            views = "1,2 Mio. Aufrufe",
            videoId = "dQw4w9WgXcQ"
        ),
        VideoItem(
            artist = "Test Künstler 2",
            releaseDate = "04.07.2023",
            views = "890 Tsd. Aufrufe",
            videoId = "kJQP7kiw5Fk"
        ),
        VideoItem(
            artist = "Test Künstler 3",
            releaseDate = "21.11.2025",
            views = "3,4 Mio. Aufrufe",
            videoId = "2Vv-BfVoq4g"
        )
    )

    val pagerState = rememberPagerState(pageCount = { items.size })

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        val item = items[page]
        val isCurrentPage = pagerState.currentPage == page

        key(item.videoId) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
            ) {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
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

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = item.artist,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.releaseDate,
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Text(
                            text = item.views,
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
