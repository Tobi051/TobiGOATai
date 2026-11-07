package com.tobigoatai.ui.music

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.innertubex.Innertube
import com.metrolist.innertubex.models.SearchResponse
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.call.body
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class MusicUiState(
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val currentPlayingId: String? = null,
    val isPlaying: Boolean = false,
    val error: String? = null,
    val likedIds: Set<String> = emptySet(),
    val playlists: Map<String, List<SearchResult>> = emptyMap(),
    val queue: List<SearchResult> = emptyList(),
    val queueIndex: Int = -1
)

data class SearchResult(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val exoPlayer = ExoPlayer.Builder(application).build()
    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState

    private val likedSongs = MusicPrefs.loadLiked(application)
    private val playlists = MusicPrefs.loadPlaylists(application)

    init {
        _uiState.value = _uiState.value.copy(
            likedIds = likedSongs.map { it.id }.toSet(),
            playlists = playlists.mapValues { entry ->
                entry.value.map { SearchResult(it.id, it.title, it.artist, it.thumbnail) }
            }
        )
    }

    fun onQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(query = query)
    }

    fun search() {
        val q = _uiState.value.query.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearching = true, error = null)
            try {
                val client = Innertube(httpClient = HttpClient(OkHttp))
                val response = client.search(YouTubeClient.WEB, query = q).body<SearchResponse>()
                client.close()
                val songs = response.items
                    .filterIsInstance<com.metrolist.innertubex.models.SongItem>()
                    .map { SearchResult(it.id, it.title, it.artists.firstOrNull()?.name ?: "", it.thumbnail) }
                _uiState.value = _uiState.value.copy(results = songs, isSearching = false)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSearching = false,
                    error = e.message ?: "Suche fehlgeschlagen"
                )
            }
        }
    }

    fun play(song: SearchResult) {
        val queue = _uiState.value.results
        val index = queue.indexOfFirst { it.id == song.id }
        _uiState.value = _uiState.value.copy(
            queue = queue,
            queueIndex = index,
            currentPlayingId = song.id
        )
        startPlayback(song.id)
    }

    private fun startPlayback(videoId: String) {
        viewModelScope.launch {
            try {
                val client = Innertube(httpClient = HttpClient(OkHttp))
                val response = client.player(videoId, client = YouTubeClient.WEB_REMIX).body<com.metrolist.innertubex.models.PlayerResponse>()
                client.close()
                val format = response.streamingData?.adaptiveFormats
                    ?.filter { it.isAudio }
                    ?.maxByOrNull { it.bitrate }
                val url = format?.url
                if (url != null) {
                    exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                    exoPlayer.prepare()
                    exoPlayer.play()
                    _uiState.value = _uiState.value.copy(isPlaying = true)
                } else {
                    _uiState.value = _uiState.value.copy(error = "Kein Audio-Stream gefunden")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = e.message ?: "Playback fehlgeschlagen")
            }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            _uiState.value = _uiState.value.copy(isPlaying = false)
        } else {
            exoPlayer.play()
            _uiState.value = _uiState.value.copy(isPlaying = true)
        }
    }

    fun playNext() {
        val s = _uiState.value
        if (s.queueIndex + 1 < s.queue.size) {
            play(s.queue[s.queueIndex + 1])
        }
    }

    fun playPrevious() {
        val s = _uiState.value
        if (s.queueIndex - 1 >= 0) {
            play(s.queue[s.queueIndex - 1])
        }
    }

    fun toggleLike(song: SearchResult) {
        val app = getApplication<Application>()
        val saved = SavedSong(song.id, song.title, song.artist, song.thumbnail)
        if (song.id in _uiState.value.likedIds) {
            likedSongs.removeAll { it.id == song.id }
        } else {
            likedSongs.add(saved)
        }
        MusicPrefs.saveLiked(app, likedSongs)
        _uiState.value = _uiState.value.copy(likedIds = likedSongs.map { it.id }.toSet())
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        val app = getApplication<Application>()
        playlists[name] = mutableListOf()
        MusicPrefs.savePlaylists(app, playlists)
        _uiState.value = _uiState.value.copy(playlists = playlists.toMap())
    }

    fun addToPlaylist(playlist: String, song: SearchResult) {
        val app = getApplication<Application>()
        val saved = SavedSong(song.id, song.title, song.artist, song.thumbnail)
        playlists.getOrPut(playlist) { mutableListOf() }.add(saved)
        MusicPrefs.savePlaylists(app, playlists)
        _uiState.value = _uiState.value.copy(playlists = playlists.toMap())
    }

    fun deletePlaylist(name: String) {
        val app = getApplication<Application>()
        playlists.remove(name)
        MusicPrefs.savePlaylists(app, playlists)
        _uiState.value = _uiState.value.copy(playlists = playlists.toMap())
    }

    override fun onCleared() {
        exoPlayer.release()
        super.onCleared()
    }
}
