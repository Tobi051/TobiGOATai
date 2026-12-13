package de.du.tobigoatai

import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

object ServerApi {

    var baseUrl: String = "https://tobigoatai-server.onrender.com"
    private val tokenState = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val authChanges: kotlinx.coroutines.flow.StateFlow<String?> = tokenState

    var authToken: String?
        get() = tokenState.value
        set(value) {
            tokenState.value = value
        }

    class ApiException(val code: Int, message: String) : Exception(message)

    fun login(username: String, password: String): String {
        val url = URL(baseUrl + "/api/login")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val json = JSONObject()
        json.put("username", username)
        json.put("password", password)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }

        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 200) throw ApiException(code, parseError(response))
        return extractToken(response)
    }

    fun register(username: String, password: String): String {
        val url = URL(baseUrl + "/api/register")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val json = JSONObject()
        json.put("username", username)
        json.put("password", password)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()

        if (code != 201) throw ApiException(code, parseError(response))
        return extractToken(response)
    }

    fun chat(token: String, message: String): String {
        val url = URL(baseUrl + "/api/chat")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 120000

        val json = JSONObject()
        json.put("message", message)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }

        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 200) throw Exception(parseError(response))
        return extractAnswer(response)
    }

    fun getProfile(token: String): JSONObject {
        val url = URL(baseUrl + "/api/me")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun updateDisplayName(token: String, displayName: String): JSONObject {
        val url = URL(baseUrl + "/api/profile")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "PATCH"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val json = JSONObject()
        json.put("displayName", displayName)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }

        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun getLikes(token: String): JSONObject {
        val url = URL(baseUrl + "/api/likes")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun addLike(
        token: String,
        type: String,
        id: String,
        title: String,
        thumbnail: String?,
        artist: String? = null,
        views: String? = null,
        releaseDate: String? = null
    ): JSONObject {
        val url = URL(baseUrl + "/api/likes")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val json = JSONObject()
        json.put("type", type)
        json.put("id", id)
        json.put("title", title)
        if (thumbnail != null) json.put("thumbnail", thumbnail)
        if (artist != null) json.put("artist", artist)
        if (views != null) json.put("views", views)
        if (releaseDate != null) json.put("releaseDate", releaseDate)

        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }

        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun removeLike(token: String, type: String, id: String): JSONObject {
        val url = URL(baseUrl + "/api/likes/" + type + "/" + id)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "DELETE"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun getPublicProfile(token: String, userId: String): JSONObject {
        val url = URL(baseUrl + "/api/users/" + userId)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()

        if (code !in 200..299) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun changePassword(token: String, oldPassword: String, newPassword: String): JSONObject {
        val url = URL(baseUrl + "/api/change-password")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val json = JSONObject()
        json.put("oldPassword", oldPassword)
        json.put("newPassword", newPassword)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw ApiException(code, parseError(response))
        return JSONObject(response)
    }

    fun deleteAccount(token: String, password: String): JSONObject {
        val url = URL(baseUrl + "/api/delete-account")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val json = JSONObject()
        json.put("password", password)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw ApiException(code, parseError(response))
        return JSONObject(response)
    }

    fun blockUser(token: String, userId: String): JSONObject {
        val url = URL(baseUrl + "/api/block")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val json = JSONObject()
        json.put("userId", userId)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw ApiException(code, parseError(response))
        return JSONObject(response)
    }

    fun unblockUser(token: String, userId: String): JSONObject {
        val url = URL(baseUrl + "/api/unblock")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val json = JSONObject()
        json.put("userId", userId)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw ApiException(code, parseError(response))
        return JSONObject(response)
    }

    fun getBlocked(token: String): JSONObject {
        val url = URL(baseUrl + "/api/blocked")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw ApiException(code, parseError(response))
        return JSONObject(response)
    }

    fun setPrivateAccount(token: String, isPrivate: Boolean): JSONObject {
        val url = URL(baseUrl + "/api/private")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val json = JSONObject()
        json.put("private", isPrivate)
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw ApiException(code, parseError(response))
        return JSONObject(response)
    }

    fun getVideoPlaylists(token: String): org.json.JSONArray {
        val url = URL(baseUrl + "/api/video-playlists")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw Exception(parseError(response))
        return org.json.JSONArray(response)
    }

    fun addVideoToPlaylist(token: String, name: String, videoId: String, title: String, thumbnail: String?): JSONObject {
        val url = URL(baseUrl + "/api/video-playlists")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val json = JSONObject()
        json.put("name", name)
        if (videoId.isNotBlank()) {
            val video = JSONObject()
            video.put("videoId", videoId)
            video.put("title", title)
            if (thumbnail != null) video.put("thumbnail", thumbnail)
            json.put("video", video)
        }
        OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun removeVideoFromPlaylist(token: String, playlistId: String, videoId: String): JSONObject {
        val url = URL(baseUrl + "/api/video-playlists/" + playlistId + "/" + videoId)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "DELETE"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    fun deleteVideoPlaylist(token: String, playlistId: String): JSONObject {
        val url = URL(baseUrl + "/api/video-playlists/" + playlistId)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "DELETE"
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val code = conn.responseCode
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code != 200) throw Exception(parseError(response))
        return JSONObject(response)
    }

    private fun parseError(response: String): String {
        return try {
            JSONObject(response).optString("error", "Unbekannter Fehler")
        } catch (e: Exception) {
            if (response.isBlank()) "Serverfehler" else "Serverfehler: " + response.take(150)
        }
    }

    private fun extractToken(response: String): String {
        return JSONObject(response).getString("token")
    }

    private fun extractAnswer(response: String): String {
        return JSONObject(response).getString("reply")
    }
}
