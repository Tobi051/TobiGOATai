package de.du.tobigoatai

import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

object ServerApi {

    var baseUrl: String = "http://127.0.0.1:3000"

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

        if (code != 200) throw Exception(parseError(response))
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
        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        if (code != 201) throw Exception(parseError(response))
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

    private fun parseError(response: String): String {
        return try {
            JSONObject(response).optString("error", "Unbekannter Fehler")
        } catch (e: Exception) {
            "Serverfehler"
        }
    }

    private fun extractToken(response: String): String {
        return JSONObject(response).getString("token")
    }

    private fun extractAnswer(response: String): String {
        return JSONObject(response).getString("answer")
    }
}
