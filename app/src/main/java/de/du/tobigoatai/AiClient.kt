package de.du.tobigoatai

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

object AiClient {

    private const val ENDPOINT = "https://text.pollinations.ai/"

    private const val SYSTEM_PROMPT =
        "Du bist TobiGOAT AI. Beantworte die Frage des Nutzers direkt, " +
        "klar, hilfreich und aktuell. Fasse keine Webseiten vor. " +
        "Erkläre kurz und verständlich, außer der Nutzer verlangt ausdrücklich " +
        "mehr Details. Antworte immer in der Sprache der Frage."

    fun ask(question: String): String {
        val payload = JSONObject().apply {
            put(
                "messages",
                JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("role", "system")
                            put("content", SYSTEM_PROMPT)
                        }
                    )
                    put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", question)
                        }
                    )
                }
            )
            put("model", "openai")
            put("private", true)
        }

        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection

        return try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "text/plain")
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 60000

            connection.outputStream.use { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""

            if (code !in 200..299) {
                throw IllegalStateException("KI-Antwort fehlgeschlagen (HTTP $code).")
            }

            text.trim().ifEmpty {
                throw IllegalStateException("Keine Antwort erhalten.")
            }
        } finally {
            connection.disconnect()
        }
    }
}
