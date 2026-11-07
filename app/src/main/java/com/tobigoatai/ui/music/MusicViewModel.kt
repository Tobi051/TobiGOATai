package com.tobigoatai.ui.music

import android.app.Application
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
import kotlin.random.Random

data class SearchResult(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?,
    val audioUrl: String? = null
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
    val queueIndex: Int = -1,
    val shuffle: Boolean = false
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val exoPlayer = ExoPlayer.Builder(application).build()
    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState

    private val gson = Gson()
    private val jamendoApi = "https://api.jamendo.com/v3.0/tracks/"
    private val jamendoClientId = "709fa152"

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
                val encoded = URLEncoder.encode(q, "UTF-8")
                val url = "$jamendoApi?client_id=$jamendoClientId&format=json&limit=30&search=$encoded"

                val json = withContext(Dispatchers.IO) {
                    URL(url).openStream().bufferedReader().readText()
                }

                val response = gson.fromJson(json, JamendoResponse::class.java)

                val songs = response.results?.map { track ->
                    SearchResult(
                        id = track.id ?: "",
                        title = track.name ?: "Unbekannter Titel",
                        artist = track.artistName ?: "Unbekannter Künstler",
                        thumbnail = track.albumImage,
                        audioUrl = track.audio
                    )
                }?.filter { it.audioUrl != null } ?: emptyList()

                _uiState.value = _uiState.value.copy(
                    results = songs,
                    isSearching = false,
                    error = if (songs.isEmpty()) "Keine Songs gefunden" else null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSearching = false,
                    error = e.message ?: "Suche fehlgeschlagen"
                )
            }
        }
    }

    fun play(song: SearchResult) {
        val results = _uiState.value.results
        if (results.isEmpty()) return

        var queue = results
        var index = queue.indexOfFirst { it.id == song.id }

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

        startPlayback(song)
    }

    private fun startPlayback(song: SearchResult) {
        val audioUrl = song.audioUrl

        if (audioUrl.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                error = "Dieser Song kann momentan nicht abgespielt werden."
            )
            return
        }

        try {
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(audioUrl)))
            exoPlayer.prepare()
            exoPlayer.play()
            _uiState.value = _uiState.value.copy(isPlaying = true)
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                error = e.message ?: "Wiedergabe fehlgeschlagen"
            )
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
        val state = _uiState.value
        if (state.queueIndex + 1 < state.queue.size) {
            play(state.queue[state.queueIndex + 1])
        }
    }

    fun playPrevious() {
        val state = _uiState.value
        if (state.queueIndex - 1 >= 0) {
            play(state.queue[state.queueIndex - 1])
        }
    }

    fun toggleShuffle() {
        val state = _uiState.value
        val newShuffle = !state.shuffle

        _uiState.value = state.copy(shuffle = newShuffle)

        if (newShuffle && state.queue.isNotEmpty()) {
            val current = state.queue.getOrNull(state.queueIndex) ?: return
            val rest = state.queue.filter { it.id != current.id }.shuffled(Random(System.currentTimeMillis()))
            val newQueue = listOf(current) + rest

            _uiState.value = _uiState.value.copy(
                queue = newQueue,
                queueIndex = 0
            )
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

data class JamendoResponse(
    val results: List<JamendoTrack>? = null
)

data class JamendoTrack(
    val id: String? = null,
    val name: String? = null,
    val artistName: String? = null,
    val albumImage: String? = null,
    val audio: String? = null
)
