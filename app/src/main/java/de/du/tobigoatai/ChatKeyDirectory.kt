package de.du.tobigoatai

import android.content.Context
import com.google.crypto.tink.TinkJsonProtoKeysetFormat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ChatKeyDirectory {

    fun register(
        context: Context,
        ownerId: String,
        token: String
    ): String {
        require(token.isNotBlank()) { "Anmeldung fehlt." }

        val identity = ChatIdentityStore.loadOrCreate(context, ownerId)
        val deviceId = DeviceIdStore.get(context)

        val encryptionKey =
            TinkJsonProtoKeysetFormat.serializeKeysetWithoutSecret(
                identity.decryptionKey.publicKeysetHandle
            )

        val signingKey =
            TinkJsonProtoKeysetFormat.serializeKeysetWithoutSecret(
                identity.signingKey.publicKeysetHandle
            )

        val body = JSONObject()
            .put("encryptionKey", encryptionKey)
            .put("signingKey", signingKey)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val connection = URL(
            ServerApi.baseUrl.trimEnd('/') + "/api/devices/register"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty(
                "X-Device-Id",
                deviceId
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=utf-8"
            )
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(body.size)

            connection.outputStream.use { it.write(body) }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }.orEmpty()

            if (code == 409) {
                throw IllegalStateException(
                    "Für dieses Gerät sind andere Schlüssel registriert. Versand bleibt gesperrt."
                )
            }

            if (code !in 200..299) {
                throw IllegalStateException(
                    "Geräteregistrierung fehlgeschlagen (HTTP $code)."
                )
            }

            val json = JSONObject(response)

            check(json.optString("userId") == ownerId) {
                "Geräteantwort gehört zu einem anderen Konto."
            }

            check(json.optString("status") == "registered") {
                "Geräteregistrierung wurde nicht bestätigt."
            }

            check(json.optString("deviceId") == deviceId) {
                "Der Server hat eine andere Gerät-ID bestätigt."
            }

            val fingerprint = json.getString("fingerprint")
            check(
                fingerprint.length == 64 &&
                    fingerprint.all { it in '0'..'9' || it in 'a'..'f' }
            ) {
                "Ungültiger Schlüsselfingerabdruck."
            }

            return fingerprint
        } finally {
            connection.disconnect()
        }
    }
}
