package de.du.tobigoatai

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class StoredChatMessage(
    val id: String,
    val peerId: String,
    val text: String,
    val isMine: Boolean,
    val createdAt: Long
)

class LocalChatStore(
    context: Context,
    private val ownerId: String
) : Closeable {

    private val database: SQLiteDatabase

    init {
        require(ownerId.isNotBlank()) { "Benutzer-ID fehlt." }

        val file = File(
            context.applicationContext.noBackupFilesDir,
            "private-chats-v1.db"
        )

        database = SQLiteDatabase.openOrCreateDatabase(file, null)

        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS local_messages (
                owner_id TEXT NOT NULL,
                peer_id TEXT NOT NULL,
                message_id TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                iv BLOB NOT NULL,
                payload BLOB NOT NULL,
                PRIMARY KEY (owner_id, peer_id, message_id)
            )
            """.trimIndent()
        )

        database.execSQL(
            """
            CREATE INDEX IF NOT EXISTS local_messages_history
            ON local_messages(owner_id, peer_id, created_at, message_id)
            """.trimIndent()
        )

        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS unread_counts (
                owner_id TEXT NOT NULL,
                peer_id TEXT NOT NULL,
                unread_count INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (owner_id, peer_id)
            )
            """.trimIndent()
        )
    }

    @Synchronized
    fun addUnread(peerId: String, amount: Int = 1) {
        require(peerId.isNotBlank()) { "Empfänger fehlt." }

        database.execSQL(
            """
            INSERT INTO unread_counts (owner_id, peer_id, unread_count)
            VALUES (?, ?, ?)
            ON CONFLICT(owner_id, peer_id)
            DO UPDATE SET unread_count = unread_count + ?
            """.trimIndent(),
            arrayOf(ownerId, peerId, amount.toString(), amount.toString())
        )
        UnreadBadge.setFrom(unreadCounts())
    }

    @Synchronized
    fun clearUnread(peerId: String) {
        require(peerId.isNotBlank()) { "Empfänger fehlt." }

        database.execSQL(
            """
            INSERT INTO unread_counts (owner_id, peer_id, unread_count)
            VALUES (?, ?, 0)
            ON CONFLICT(owner_id, peer_id)
            DO UPDATE SET unread_count = 0
            """.trimIndent(),
            arrayOf(ownerId, peerId)
        )
        UnreadBadge.setFrom(unreadCounts())
    }

    @Synchronized
    fun unreadCounts(): Map<String, Int> {
        val result = mutableMapOf<String, Int>()

        database.rawQuery(
            """
            SELECT peer_id, unread_count
            FROM unread_counts
            WHERE owner_id = ? AND unread_count > 0
            """.trimIndent(),
            arrayOf(ownerId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result[cursor.getString(0)] = cursor.getInt(1)
            }
        }

        return result
    }

    private fun storageKey(): SecretKey = synchronized(keyLock) {
        val store = KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
        }

        val existing = store.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) {
            existing
        } else {
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )

            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or
                        KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(
                        KeyProperties.ENCRYPTION_PADDING_NONE
                    )
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )

            generator.generateKey()
        }
    }

    private fun associatedData(peerId: String, id: String): ByteArray {
        return JSONArray()
            .put(ownerId)
            .put(peerId)
            .put(id)
            .toString()
            .toByteArray(Charsets.UTF_8)
    }

    @Synchronized
    fun save(message: StoredChatMessage) {
        require(message.id.isNotBlank()) { "Nachrichten-ID fehlt." }
        require(message.peerId.isNotBlank()) { "Empfänger-ID fehlt." }

        val json = JSONObject()
            .put("text", message.text)
            .put("isMine", message.isMine)
            .put("createdAt", message.createdAt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, storageKey())
        cipher.updateAAD(associatedData(message.peerId, message.id))

        val encrypted = cipher.doFinal(
            json.toString().toByteArray(Charsets.UTF_8)
        )

        val values = ContentValues().apply {
            put("owner_id", ownerId)
            put("peer_id", message.peerId)
            put("message_id", message.id)
            put("created_at", message.createdAt)
            put("iv", cipher.iv)
            put("payload", encrypted)
        }

        database.beginTransaction()
        try {
            val exists = database.rawQuery(
                """
                SELECT 1 FROM local_messages
                WHERE owner_id = ? AND peer_id = ? AND message_id = ?
                """.trimIndent(),
                arrayOf(ownerId, message.peerId, message.id)
            ).use { it.moveToFirst() }

            if (!exists) {
                database.insertOrThrow("local_messages", null, values)
            }

            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    @Synchronized
    fun loadLatest(
        peerId: String,
        limit: Int = 100
    ): List<StoredChatMessage> {
        require(peerId.isNotBlank()) { "Gesprächspartner fehlt." }
        val result = mutableListOf<StoredChatMessage>()
        val pageSize = limit.coerceIn(1, 500)

        database.rawQuery(
            """
            SELECT message_id, iv, payload
            FROM local_messages
            WHERE owner_id = ? AND peer_id = ?
            ORDER BY created_at DESC, message_id DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(ownerId, peerId, pageSize.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")

                cipher.init(
                    Cipher.DECRYPT_MODE,
                    storageKey(),
                    GCMParameterSpec(128, cursor.getBlob(1))
                )

                cipher.updateAAD(associatedData(peerId, id))

                val decoded = cipher.doFinal(cursor.getBlob(2))
                val json = JSONObject(String(decoded, Charsets.UTF_8))

                result.add(
                    StoredChatMessage(
                        id = id,
                        peerId = peerId,
                        text = json.getString("text"),
                        isMine = json.getBoolean("isMine"),
                        createdAt = json.getLong("createdAt")
                    )
                )
            }
        }

        return result.asReversed()
    }

    @Synchronized
    override fun close() {
        database.close()
    }

    private fun ensureOutbox() {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS local_outbox (
                owner_id TEXT NOT NULL,
                peer_id TEXT NOT NULL,
                message_id TEXT NOT NULL,
                state TEXT NOT NULL DEFAULT 'pending',
                server_id TEXT,
                queued_at INTEGER,
                PRIMARY KEY (owner_id, peer_id, message_id)
            )
            """.trimIndent()
        )
    }

    @Synchronized
    fun queueOutgoing(
        peerId: String,
        text: String
    ): StoredChatMessage {
        require(peerId.isNotBlank()) { "Empfänger fehlt." }
        require(text.isNotBlank()) { "Nachricht ist leer." }

        val message = StoredChatMessage(
            id = java.util.UUID.randomUUID().toString(),
            peerId = peerId,
            text = text,
            isMine = true,
            createdAt = System.currentTimeMillis()
        )

        database.beginTransaction()
        try {
            ensureOutbox()
            save(message)

            val values = ContentValues().apply {
                put("owner_id", ownerId)
                put("peer_id", peerId)
                put("message_id", message.id)
                put("state", "pending")
            }

            database.insertOrThrow("local_outbox", null, values)
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }

        return message
    }

    @Synchronized
    fun pendingOutgoing(limit: Int = 50, peerFilter: String = ""): List<StoredChatMessage> {
        ensureOutbox()
        val result = mutableListOf<StoredChatMessage>()

        database.rawQuery(
            """
            SELECT
                m.message_id,
                m.peer_id,
                m.iv,
                m.payload
            FROM local_outbox o
            JOIN local_messages m
              ON m.owner_id = o.owner_id
             AND m.peer_id = o.peer_id
             AND m.message_id = o.message_id
            WHERE o.owner_id = ? AND o.state = 'pending'
              AND (? = '' OR o.peer_id = ?)
            ORDER BY m.created_at, m.message_id
            LIMIT ?
            """.trimIndent(),
            arrayOf(ownerId, peerFilter, peerFilter, limit.coerceIn(1, 500).toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val peerId = cursor.getString(1)

                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    storageKey(),
                    GCMParameterSpec(128, cursor.getBlob(2))
                )
                cipher.updateAAD(associatedData(peerId, id))

                val decoded = cipher.doFinal(cursor.getBlob(3))
                val json = JSONObject(String(decoded, Charsets.UTF_8))

                result.add(
                    StoredChatMessage(
                        id = id,
                        peerId = peerId,
                        text = json.getString("text"),
                        isMine = json.getBoolean("isMine"),
                        createdAt = json.getLong("createdAt")
                    )
                )
            }
        }

        return result
    }

    @Synchronized
    fun markServerAccepted(
        peerId: String,
        messageId: String,
        serverId: String
    ): Boolean {
        require(serverId.isNotBlank()) { "Server-ID fehlt." }
        ensureOutbox()

        val values = ContentValues().apply {
            put("state", "accepted")
            put("server_id", serverId)
            put("queued_at", System.currentTimeMillis())
        }

        return database.update(
            "local_outbox",
            values,
            "owner_id = ? AND peer_id = ? AND message_id = ? AND state = ?",
            arrayOf(ownerId, peerId, messageId, "pending")
        ) == 1
    }

    companion object {
        private const val KEY_ALIAS = "tobigoatai.localchat.v1"
        private val keyLock = Any()
    }
}
