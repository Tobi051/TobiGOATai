package de.du.tobigoatai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class VideoItem(
    val artist: String,
    val releaseDate: String,
    val views: String
)

@Composable
fun VideoFeedScreen() {
    val items = listOf(
        VideoItem("Künstler 1", "12.03.2024", "1,2 Mio. Aufrufe"),
        VideoItem("Künstler 2", "04.07.2023", "890 Tsd. Aufrufe"),
        VideoItem("Künstler 3", "21.11.2025", "3,4 Mio. Aufrufe")
    )

    val pagerState = rememberPagerState(pageCount = { items.size })

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        val item = items[page]

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Später: YouTube-Player / Video-Stream

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = item.artist,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = "Veröffentlicht: ${item.releaseDate}",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    text = item.views,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
