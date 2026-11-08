package com.tobigoatai.data

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val uri: String
)

data class Playlist(
    val id: String,
    val name: String,
    val songs: List<Song> = emptyList()
)
