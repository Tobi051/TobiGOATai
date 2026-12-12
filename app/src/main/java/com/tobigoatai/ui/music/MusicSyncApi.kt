package com.tobigoatai.ui.music

import com.google.gson.Gson
import de.du.tobigoatai.ServerApi
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

data class ServerMusicPlaylist(
    val id: String,
    val name: String,
    val songs: List<SavedSong>
)

object MusicSyncApi {
    private val gson = Gson()

    private fun segment(value: String): String {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }

    private fun request(
        token: String,
        method: String,
        path: String,
        body: JSONObject? = null
    ): String {
        val connection = URL(ServerApi.baseUrl + path)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty("Accept", "application/json")

            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
                )
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use {
                    it.write(body.toString())
                }
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()

            if (status !in 200..299) {
                val message = runCatching {
                    JSONObject(response).optString(
                        "error",
                        "Serverfehler HTTP $status"
                    )
                }.getOrDefault("Serverfehler HTTP $status")
                throw IllegalStateException(message)
            }

            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun songJson(song: SavedSong): JSONObject {
        return JSONObject(gson.toJson(song))
    }

    private fun readSongs(array: JSONArray): List<SavedSong> {
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                require(item.optString("id").isNotBlank()) {
                    "Server lieferte einen Song ohne ID."
                }
                putDefault(item, "title", "")
                putDefault(item, "artist", "")
                add(gson.fromJson(item.toString(), SavedSong::class.java))
            }
        }
    }

    private fun putDefault(
        item: JSONObject,
        key: String,
        fallback: String
    ) {
        if (!item.has(key) || item.isNull(key)) {
            item.put(key, fallback)
        }
    }

    fun getLikedSongs(token: String): List<SavedSong> {
        val response = JSONObject(
            request(token, "GET", "/api/likes")
        )
        return readSongs(response.getJSONArray("songs"))
    }

    fun addLike(token: String, song: SavedSong) {
        val body = songJson(song).put("type", "song")
        request(token, "POST", "/api/likes", body)
    }

    fun removeLike(token: String, songId: String) {
        request(
            token,
            "DELETE",
            "/api/likes/song/" + segment(songId)
        )
    }

    fun getPlaylists(token: String): List<ServerMusicPlaylist> {
        val response = JSONArray(
            request(token, "GET", "/api/playlists")
        )

        return buildList {
            for (index in 0 until response.length()) {
                val playlist = response.getJSONObject(index)
                val id = playlist.getString("id")
                val name = playlist.getString("name")
                require(id.isNotBlank() && name.isNotBlank()) {
                    "Server lieferte eine ungueltige Playlist."
                }

                add(
                    ServerMusicPlaylist(
                        id = id,
                        name = name,
                        songs = readSongs(playlist.getJSONArray("songs"))
                    )
                )
            }
        }
    }

    fun createPlaylist(token: String, name: String) {
        request(
            token,
            "POST",
            "/api/playlists",
            JSONObject().put("name", name)
        )
    }

    fun addToPlaylist(token: String, name: String, song: SavedSong) {
        request(
            token,
            "POST",
            "/api/playlists",
            JSONObject()
                .put("name", name)
                .put("song", songJson(song))
        )
    }

    fun deletePlaylist(token: String, playlistId: String) {
        request(
            token,
            "DELETE",
            "/api/playlists/" + segment(playlistId)
        )
    }
}
