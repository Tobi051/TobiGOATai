package com.tobigoatai.ui.music

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.YouTubeClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class MusicUiState(
    val query: String = "",
    val results: List<SongItem> = emptyList(),
    val isSearching: Boolean = false,
    val currentPlayingId: String? = null,
    val isPlaying: Boolean = false,
    val error: String? = null,
    val likedIds: Set<String> = emptySet(),
    val playlists: Map<String, List<SavedSong>> = emptyMap(),
    val queue: List<SongItem> = emptyList(),
    val queueIndex: Int = -1
)

class MusicViewModel(application: android.app.Application) : AndroidViewModel(application) {

    private val exoPlayer = ExoPlayer.Builder(application).build()
    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState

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
            YouTube.search(q, YouTube.SearchFilter.FILTER_SONG)
                .onSuccess { result ->
                    val songs = result.items.filterIsInstance<SongItem>()
                    _uiState.value = _uiState.value.copy(results = songs, isSearching = false)
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(
                        isSearching = false,
                        error = e.message ?: "Suche fehlgeschlagen"
                    )
                }
        }
    }

    fun play(song: SongItem) {
        val queue = _uiState.value.results
        val index = queue.indexOfFirst { it.id == song.id }
        _uiState.value = _uiState.value.copy(
            queue = queue,
            queueIndex = index,
            currentPlayingId = song.id,
            isPlaying = false
        )
        startPlayback(song)
    }

    private fun startPlayback(song: SongItem) {
        viewModelScope.launch {
            YouTube.player(song.id, client = YouTubeClient.WEB_REMIX)
                .onSuccess { resp ->
                    val format = resp.streamingData?.adaptiveFormats
                        ?.filter { it.isAudio }
                        ?.maxByOrNull { it.bitrate }
                    val url = format?.url
                    if (url != null) {
                        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                        exoPlayer.prepare()
                        exoPlayer.play()
                        _uiState.value = _uiState.value.copy(isPlaying = true)
                    } else {
                        _uiState.value = _uiState.value.copy(
                            error = "Kein Audio-Stream gefunden",
                            currentPlayingId = null
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(
                        error = e.message ?: "Playback fehlgeschlagen",
                        currentPlayingId = null
                    )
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
            val next = s.queue[s.queueIndex + 1]
            _uiState.value = s.copy(queueIndex = s.queueIndex + 1, currentPlayingId = next.id)
            startPlayback(next)
        }
    }

    fun playPrevious() {
        val s = _uiState.value
        if (s.queueIndex - 1 >= 0) {
            val prev = s.queue[s.queueIndex - 1]
            _uiState.value = s.copy(queueIndex = s.queueIndex - 1, currentPlayingId = prev.id)
            startPlayback(prev)
        }
    }

    fun toggleLike(song: SongItem) {
        val app = getApplication<Application>()
        val saved = SavedSong(song.id, song.title, song.artists.firstOrNull()?.name ?: "", song.thumbnail)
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

    fun addToPlaylist(playlist: String, song: SongItem) {
        val app = getApplication<Application>()
        val saved = SavedSong(song.id, song.title, song.artists.firstOrNull()?.name ?: "", song.thumbnail)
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

    fun download(song: SongItem) {
        viewModelScope.launch {
            YouTube.player(song.id, client = YouTubeClient.WEB_REMIX)
                .onSuccess { resp ->
                    val format = resp.streamingData?.adaptiveFormats
                        ?.filter { it.isAudio }
                        ?.maxByOrNull { it.bitrate }
                    val url = format?.url ?: return@onSuccess
                    val context = getApplication<Application>()
                    val request = DownloadManager.Request(Uri.parse(url))
                        .setTitle(song.title)
                        .setDescription("TobiGOATai Music Download")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_MUSIC,
                            "TobiGOATai/${song.title}.m4a"
                        )
                    (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                }
        }
    }

    override fun onCleared() {
        exoPlayer.release()
        super.onCleared()
    }
}
