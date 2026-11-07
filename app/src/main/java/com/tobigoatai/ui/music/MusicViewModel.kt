package com.tobigoatai.ui.music

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import java.net.URLEncoder

data class SearchResult(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?
)

data class MusicUiState(
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val currentPlayingId: String? = null,
    val isPlaying: Boolean = false,
    val error: String? = null,
    val likedIds: Set<String> = emptySet(),
    val playlists: Map<String, List<SavedSong>> = emptyMap(),
    val queue: List<SearchResult> = emptyList(),
    val queueIndex: Int = -1
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val exoPlayer = ExoPlayer.Builder(application).build()
    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState

    private val gson = Gson()
    private val pipedApi = "https://api.piped.private.coffee"

    private val likedSongs = MusicPrefs.loadLiked(application)
    private val playlists = MusicPrefs.loadPlaylists(application)

    init {
        _uiState.value = _uiState.value.copy(
            likedIds = likedSongs.map { it.id }.toSet(),
            playlists = playlists.toMap()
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
                val json = withContext(Dispatchers.IO) {
                    URL("$pipedApi/search?q=${URLEncoder.encode(q, "UTF-8")}&filter=music_songs")
                        .openStream().bufferedReader().readText()
                }
                val response = gson.fromJson(json, PipedSearchResponse::class.java)
                val songs = response.items?.map { item ->
                    val videoId = item.url?.substringAfter("v=") ?: ""
                    SearchResult(videoId, item.title ?: "", item.uploaderName ?: "", item.thumbnail)
                } ?: emptyList()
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
                val json = withContext(Dispatchers.IO) {
                    URL("$pipedApi/streams/$videoId")
                        .openStream().bufferedReader().readText()
                }
                val streams = gson.fromJson(json, PipedStreamsResponse::class.java)
                val audio = streams.audioStreams?.maxByOrNull { it.bitrate ?: 0 }
                val url = audio?.url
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

data class PipedSearchResponse(val items: List<PipedSearchItem>?)

data class PipedSearchItem(
    val url: String?,
    val title: String?,
    val uploaderName: String?,
    val thumbnail: String?
)

data class PipedStreamsResponse(val audioStreams: List<PipedAudioStream>?)

data class PipedAudioStream(
    val url: String?,
    val bitrate: Int?
)
