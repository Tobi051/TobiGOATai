package de.du.tobigoatai

import android.content.Context
import android.util.AtomicFile
import com.google.crypto.tink.HybridEncrypt
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.PublicKeyVerify
import com.google.crypto.tink.TinkJsonProtoKeysetFormat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class ContactPublicKeys(
    val deviceId: String,
    val userId: String,
    val encryptionJson: String,
    val signingJson: String,
    val fingerprint: String,
    val encryptionKey: KeysetHandle,
    val signingKey: KeysetHandle
)

data class ContactDeviceKeys(
    val userId: String,
    val devices: List<ContactPublicKeys>,
    val fingerprint: String
)

object ContactKeyStore {
    private fun hash(value: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    private fun fingerprint(
        encryptionJson: String,
        signingJson: String
    ): String {
        return hash(
            JSONArray()
                .put("TobiGOATai.Contact.v1")
                .put(encryptionJson)
                .put(signingJson)
                .toString()
        )
    }

    private fun parse(
        deviceId: String,
        userId: String,
        encryptionJson: String,
        signingJson: String
    ): ContactPublicKeys {
        val encryption = TinkJsonProtoKeysetFormat
            .parseKeysetWithoutSecret(encryptionJson)
        val signing = TinkJsonProtoKeysetFormat
            .parseKeysetWithoutSecret(signingJson)

        encryption.getPrimitive(HybridEncrypt::class.java)
        signing.getPrimitive(PublicKeyVerify::class.java)

        val canonicalEncryption = TinkJsonProtoKeysetFormat
            .serializeKeysetWithoutSecret(encryption)
        val canonicalSigning = TinkJsonProtoKeysetFormat
            .serializeKeysetWithoutSecret(signing)

        return ContactPublicKeys(
            deviceId = deviceId,
            userId = userId,
            encryptionJson = canonicalEncryption,
            signingJson = canonicalSigning,
            fingerprint = fingerprint(
                canonicalEncryption,
                canonicalSigning
            ),
            encryptionKey = encryption,
            signingKey = signing
        )
    }

    fun ownFingerprint(
        context: Context,
        ownerId: String
    ): String {
        val identity = ChatIdentityStore.loadOrCreate(context, ownerId)
        return parse(
            DeviceIdStore.get(context),
            ownerId,
            TinkJsonProtoKeysetFormat.serializeKeysetWithoutSecret(
                identity.decryptionKey.publicKeysetHandle
            ),
            TinkJsonProtoKeysetFormat.serializeKeysetWithoutSecret(
                identity.signingKey.publicKeysetHandle
            )
        ).fingerprint
    }

    fun fetch(
        context: Context,
        token: String,
        peerId: String
    ): ContactDeviceKeys {
        val encodedId = URLEncoder.encode(peerId, "UTF-8")
        val connection = URL(
            ServerApi.baseUrl.trimEnd('/') +
                "/api/devices/" + encodedId
        ).openConnection() as HttpURLConnection

        try {
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty(
                "X-Device-Id",
                DeviceIdStore.get(context)
            )

            val code = connection.responseCode

            if (code == 404) {
                error("Der Freund hat noch keine Geräteschlüssel registriert. Er muss mit seinem Konto einen Chat öffnen.")
            }

            check(code == 200) {
                "Geräteschlüssel nicht abrufbar (HTTP $code)."
            }

            val text = connection.inputStream
                .bufferedReader(Charsets.UTF_8).use { reader ->
                    val buffer = CharArray(4096)
                    val result = StringBuilder()
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        check(result.length + count <= 262144) {
                            "Schlüsselantwort ist zu groß."
                        }
                        result.append(buffer, 0, count)
                    }
                    result.toString()
                }

            val json = JSONObject(text)
            check(json.getString("userId") == peerId) {
                "Geräteschlüssel gehören zum falschen Kontakt."
            }

            val devicesJson = json.getJSONArray("devices")
            check(devicesJson.length() > 0) {
                "Der Freund hat keine aktiven Geräteschlüssel."
            }

            val devices = mutableListOf<ContactPublicKeys>()
            val fingerprints = JSONArray()

            for (i in 0 until devicesJson.length()) {
                val item = devicesJson.getJSONObject(i)
                val keys = parse(
                    deviceId = item.getString("deviceId"),
                    userId = peerId,
                    encryptionJson = item.getString("encryptionKey"),
                    signingJson = item.getString("signingKey")
                )
                devices.add(keys)
                fingerprints.put(keys.fingerprint)
            }

            val combined = hash(
                JSONArray()
                    .put("TobiGOATai.ContactDevices.v1")
                    .put(fingerprints)
                    .toString()
            )

            return ContactDeviceKeys(
                userId = peerId,
                devices = devices,
                fingerprint = combined
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun pinFile(
        context: Context,
        ownerId: String,
        peerId: String
    ): AtomicFile {
        val directory = File(
            context.applicationContext.noBackupFilesDir,
            "chat-contact-keys"
        )
        check(directory.isDirectory || directory.mkdirs()) {
            "Kontaktschlüsselordner konnte nicht erstellt werden."
        }

        val name = hash(
            JSONArray().put(ownerId).put(peerId).toString()
        )
        return AtomicFile(File(directory, "$name.json"))
    }

    @Synchronized
    fun pinned(
        context: Context,
        ownerId: String,
        peerId: String
    ): ContactDeviceKeys? {
        val file = pinFile(context, ownerId, peerId)
        if (
            !file.baseFile.exists() &&
            !File(file.baseFile.path + ".bak").exists()
        ) {
            return null
        }

        val json = file.openRead().bufferedReader(Charsets.UTF_8)
            .use { JSONObject(it.readText()) }

        check(json.getString("userId") == peerId) {
            "Gespeicherte Kontaktschlüssel passen nicht."
        }

        val storedFingerprint = if (json.has("fingerprint") && !json.isNull("fingerprint")) {
            json.getString("fingerprint")
        } else {
            null
        }
val devicesJson = if (json.has("devices")) json.getJSONArray("devices") else JSONArray()
        val devices = mutableListOf<ContactPublicKeys>()

        for (i in 0 until devicesJson.length()) {
            val item = devicesJson.getJSONObject(i)
            devices.add(
                parse(
                    deviceId = item.getString("deviceId"),
                    userId = peerId,
                    encryptionJson = item.getString("encryptionKey"),
                    signingJson = item.getString("signingKey")
                )
            )
        }

        if (devices.isEmpty()) {
            return null
        }

        return ContactDeviceKeys(
            userId = peerId,
            devices = devices,
            fingerprint = storedFingerprint ?: run {
                check(devices.isNotEmpty()) {
                    "Gespeicherte Kontaktschlüsseldatei enthält keine verwendbaren Schlüssel."
                }

                val fingerprints = JSONArray()
                devices.forEach { fingerprints.put(it.fingerprint) }

                hash(
                    JSONArray()
                        .put("TobiGOATai.ContactDevices.v1")
                        .put(fingerprints)
                        .toString()
                )
            }
        )
    }

    fun requireSame(
        previous: ContactDeviceKeys,
        current: ContactDeviceKeys
    ) {
        check(
            previous.userId == current.userId &&
                previous.fingerprint == current.fingerprint
        ) {
            "WARNUNG: Kontaktschlüssel haben sich geändert. Keine automatische Übernahme."
        }
    }

    @Synchronized
    fun reset(
        context: Context,
        ownerId: String,
        peerId: String
    ) {
        pinFile(context, ownerId, peerId).delete()
    }

    fun remember(
        context: Context,
        ownerId: String,
        keys: ContactDeviceKeys
    ) {
        val previous = pinned(context, ownerId, keys.userId)
        if (previous != null) {
            requireSame(previous, keys)
if (previous.devices.isNotEmpty()) return
        }

        val devicesJson = JSONArray()

        for (device in keys.devices) {
            devicesJson.put(
                JSONObject()
                    .put("deviceId", device.deviceId)
                    .put("encryptionKey", device.encryptionJson)
                    .put("signingKey", device.signingJson)
            )
        }

        val json = JSONObject()
            .put("userId", keys.userId)
            .put("fingerprint", keys.fingerprint)
            .put("devices", devicesJson)

        val file = pinFile(context, ownerId, keys.userId)
        val stream = file.startWrite()
        try {
            stream.write(
                json.toString().toByteArray(Charsets.UTF_8)
            )
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }
}
