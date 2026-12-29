package com.tobigoatai.ui.music

import de.du.tobigoatai.tr

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LyricsPanel(
    title: String,
    artist: String,
    positionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
    color: Color = Color.White
) {
    var lyrics by remember(title, artist) { mutableStateOf<Lyrics?>(null) }
    var loading by remember(title, artist) { mutableStateOf(true) }

    LaunchedEffect(title, artist) {
        loading = true
        lyrics = LyricsClient.fetch(title, artist, null, (durationMs / 1000).toInt())
        loading = false
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val l = lyrics
        when {
            loading -> Text(tr("Lade Songtext…"), color = color.copy(alpha = 0.6f), fontSize = 14.sp)
            l == null -> Text(tr("Kein Songtext gefunden"), color = color.copy(alpha = 0.6f), fontSize = 14.sp)
            l.isSynced -> {
                val state = rememberLazyListState()
                val idx = LyricsClient.currentIndex(l.synced, positionMs)
                LaunchedEffect(idx) { if (idx >= 0) state.animateScrollToItem(idx, -200) }
                LazyColumn(
                    state = state,
                    contentPadding = PaddingValues(vertical = 120.dp, horizontal = 20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(l.synced) { i, line ->
                        val active = i == idx
                        Text(
                            text = line.text.ifBlank { "♪" },
                            color = if (active) color else color.copy(alpha = 0.4f),
                            fontSize = if (active) 22.sp else 18.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)
                        )
                    }
                }
            }
            else -> Text(
                l.plain.orEmpty(),
                color = color,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
            )
        }
    }
}
