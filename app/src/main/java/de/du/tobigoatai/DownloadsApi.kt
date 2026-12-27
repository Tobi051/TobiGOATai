package de.du.tobigoatai

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object DownloadsApi {
    private fun call(token: String, method: String, path: String, body: JSONObject? = null): JSONObject {
        val conn = URL(ServerApi.baseUrl + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.setRequestProperty("Authorization", "Bearer " + token)
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        if (body != null) {
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) throw Exception("HTTP " + code)
        return JSONObject(text)
    }

    fun list(token: String): List<JSONObject> {
        val arr = call(token, "GET", "/api/downloads").optJSONArray("songs") ?: JSONArray()
        return (0 until arr.length()).map { arr.getJSONObject(it) }
    }

    fun add(token: String, id: String, title: String, artist: String, thumbnail: String?, source: String?, youtubeVideoId: String?) {
        val body = JSONObject()
        body.put("id", id)
        body.put("title", title)
        body.put("artist", artist)
        if (thumbnail != null) body.put("thumbnail", thumbnail)
        if (source != null) body.put("source", source)
        if (youtubeVideoId != null) body.put("youtubeVideoId", youtubeVideoId)
        call(token, "POST", "/api/downloads", body)
    }

    fun remove(token: String, id: String) {
        call(token, "DELETE", "/api/downloads/" + URLEncoder.encode(id, "UTF-8"))
    }
}
