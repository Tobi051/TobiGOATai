package de.du.tobigoatai

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class ChatSyncResult(
    val sent: Int,
    val received: Int
)

private class ChatWireCache(context: Context) : Closeable {
    private val database = SQLiteDatabase.openOrCreateDatabase(
        File(context.applicationContext.noBackupFilesDir, "chat-wire-v1.db"),
        null
    )

    init {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS outgoing_packets (
                owner_id TEXT NOT NULL,
                peer_id TEXT NOT NULL,
                cache_key TEXT NOT NULL,
                packet TEXT NOT NULL,
                PRIMARY KEY (owner_id, peer_id, cache_key)
            )
            """.trimIndent()
        )
    }

    fun packet(
        ownerId: String,
        peerId: String,
        cacheKey: String,
        create: () -> String
    ): String {
        database.beginTransaction()
        try {
            val existing = database.rawQuery(
                """
                SELECT packet FROM outgoing_packets
                WHERE owner_id = ? AND peer_id = ? AND cache_key = ?
                """.trimIndent(),
                arrayOf(ownerId, peerId, cacheKey)
            ).use {
                if (it.moveToFirst()) it.getString(0) else null
            }

            val result = existing ?: create().also { encrypted ->
                val values = ContentValues().apply {
                    put("owner_id", ownerId)
                    put("peer_id", peerId)
                    put("cache_key", cacheKey)
                    put("packet", encrypted)
                }
                database.insertOrThrow("outgoing_packets", null, values)
            }

            database.setTransactionSuccessful()
            return result
        } finally {
            database.endTransaction()
        }
    }

    override fun close() {
        database.close()
    }
}

object ChatTransport {
    private fun request(
        token: String,
        deviceId: String,
        path: String,
        body: JSONObject? = null
    ): JSONObject {
        val connection = URL(
            ServerApi.baseUrl.trimEnd('/') + path
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = if (body == null) "GET" else "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("X-Device-Id", deviceId)

            if (body != null) {
                val bytes = body.toString().toByteArray(Charsets.UTF_8)
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8"
                )
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream?.bufferedReader(Charsets.UTF_8)
                ?.use { reader ->
                    val buffer = CharArray(4096)
                    val result = StringBuilder()
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        check(result.length + count <= 4 * 1024 * 1024) {
                            "Serverantwort ist zu groß."
                        }
                        result.append(buffer, 0, count)
                    }
                    result.toString()
                }.orEmpty()

            if (code !in 200..299) {
                val detail = try {
                    JSONObject(response).optString("error")
                } catch (_: Exception) {
                    ""
                }
                error(
                    if (detail.isNotBlank()) detail
                    else "Nachrichtenverbindung fehlgeschlagen (HTTP $code)."
                )
            }

            return JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }

    @Synchronized
    fun sync(
        context: Context,
        ownerId: String,
        peerId: String,
        token: String,
        activePeerId: String? = null
    ): ChatSyncResult {
        require(ownerId.isNotBlank())
        require(peerId.isNotBlank())
        require(token.isNotBlank())

        val identity = ChatIdentityStore.loadOrCreate(context, ownerId)
        val ownDeviceId = DeviceIdStore.get(context)

        val pinned = ContactKeyStore.pinned(context, ownerId, peerId)
            ?: error("Kontaktschlüssel müssen zuerst gemerkt werden.")

        val current = ContactKeyStore.fetch(context, token, peerId)
        ContactKeyStore.requireSame(pinned, current)

        var received = 0
        var sent = 0

        LocalChatStore(context, ownerId).use { store ->
            val inbox = request(
                token,
                ownDeviceId,
                "/api/messages/device/inbox"
            ).getJSONArray("messages")

            val confirmations = JSONArray()

            for (i in 0 until inbox.length()) {
                val item = inbox.getJSONObject(i)

                check(item.getString("senderId") == peerId) {
                    "Postfachantwort enthält einen unerwarteten Absender."
                }

                val serverId = item.getString("id")
                val clientId = item.getString("clientId")
                val senderDeviceId = item.getString("senderDeviceId")

                val senderDevice = pinned.devices.firstOrNull {
                    it.deviceId == senderDeviceId
                } ?: error("Unbekanntes Absendergerät.")

                val text = ChatCrypto.decrypt(
                    envelope = item.getString("ciphertext"),
                    senderId = peerId,
                    recipientId = ownerId,
                    clientId = clientId,
                    recipientPrivateKey = identity.decryptionKey,
                    trustedSenderPublicKey = senderDevice.signingKey
                )

                val timestamp = try {
                    Instant.parse(item.getString("createdAt")).toEpochMilli()
                } catch (_: Exception) {
                    System.currentTimeMillis()
                }

                val incomingBackground = ChatBackgroundSync.decode(text)
                if (incomingBackground != null) {
                    ChatBackgroundStore.save(context, peerId, incomingBackground)
                    ChatBackgroundSignal.version.value++
                } else {
                    store.save(
                        StoredChatMessage(
                            id = clientId,
                            peerId = peerId,
                            text = text,
                            isMine = false,
                            createdAt = timestamp
                        )
                    )

                    if (peerId != activePeerId) {
                        store.addUnread(peerId, 1)
                    }
                }

                confirmations.put(serverId)
                received++
            }

            if (confirmations.length() > 0) {
                request(
                    token,
                    ownDeviceId,
                    "/api/messages/device/ack",
                    JSONObject().put("ids", confirmations)
                )
            }

            ChatWireCache(context).use { cache ->
                val pending = store.pendingOutgoing(
                    limit = 20,
                    peerFilter = peerId
                )

                for (message in pending) {
                    var firstServerId = ""

                    for (device in current.devices) {
                        val cacheKey = message.id + ":" + device.deviceId

                        val packet = cache.packet(
                            ownerId,
                            peerId,
                            cacheKey
                        ) {
                            ChatCrypto.encrypt(
                                text = message.text,
                                senderId = ownerId,
                                recipientId = peerId,
                                clientId = message.id,
                                recipientPublicKey = device.encryptionKey,
                                senderSigningKey = identity.signingKey
                            )
                        }

                        val response = request(
                            token,
                            ownDeviceId,
                            "/api/messages/device/send",
                            JSONObject()
                                .put("recipientId", peerId)
                                .put("recipientDeviceId", device.deviceId)
                                .put("clientId", message.id)
                                .put("ciphertext", packet)
                        )

                        check(response.getString("status") == "queued") {
                            "Server hat die Annahme nicht bestätigt."
                        }

                        if (firstServerId.isEmpty()) {
                            firstServerId = response.getString("id")
                        }

                        sent++
                    }

                    check(
                        store.markServerAccepted(
                            peerId,
                            message.id,
                            firstServerId
                        )
                    ) {
                        "Serverannahme konnte lokal nicht markiert werden."
                    }
                }
            }
        }

        return ChatSyncResult(sent = sent, received = received)
    }
}
