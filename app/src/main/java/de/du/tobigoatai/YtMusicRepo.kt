package de.du.tobigoatai

import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.searchPage
import com.tobigoatai.ui.music.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object YtMusicRepo {
    suspend fun search(q: String): List<SearchResult> = withContext(Dispatchers.IO) {
        try {
            FeedStreamResolver.innerTube.searchPage(q, SearchFilter.SONGS)
                .items
                .filterIsInstance<SongItem>()
                .distinctBy { it.id }
                .take(30)
                .map { s ->
                    SearchResult(
                        id = "ytmusic_${s.id}",
                        title = s.title,
                        artist = s.artists.joinToString(", ") { it.name }.ifBlank { "YouTube Music" },
                        thumbnail = s.thumbnail ?: "https://i.ytimg.com/vi/${s.id}/hqdefault.jpg",
                        audioUrl = null,
                        source = "YouTube Music",
                        youtubeVideoId = s.id
                    )
                }
        } catch (e: Exception) {
            android.util.Log.w("YtMusicRepo", "search failed", e)
            emptyList()
        }
    }
}
