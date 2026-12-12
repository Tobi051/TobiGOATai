package de.du.tobigoatai

import android.content.Context
import android.util.AtomicFile
import com.google.crypto.tink.TinkJsonProtoKeysetFormat
import com.google.crypto.tink.hybrid.HybridConfig
import com.google.crypto.tink.signature.SignatureConfig
import com.google.crypto.tink.integration.android.AndroidKeystoreKmsClient
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.GeneralSecurityException

object ChatIdentityStore {
    private fun ownerHash(ownerId: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(ownerId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    @Synchronized
    fun loadOrCreate(
        context: Context,
        ownerId: String
    ): ChatCrypto.Identity {
        require(ownerId.isNotBlank()) { "Benutzer-ID fehlt." }

        HybridConfig.register()
        SignatureConfig.register()

        val hash = ownerHash(ownerId)
        val alias = "tobigoatai.identity.v1.$hash"
        val uri = "android-keystore://$alias"

        val directory = File(
            context.applicationContext.noBackupFilesDir,
            "chat-identities"
        )

        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException(
                "Schlüsselordner konnte nicht erstellt werden."
            )
        }

        val file = File(directory, "$hash.json")
        val atomic = AtomicFile(file)
        val hasStoredIdentity =
            file.exists() || File(file.path + ".bak").exists()

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
        }

        if (!keyStore.containsAlias(alias)) {
            if (hasStoredIdentity) {
                throw GeneralSecurityException(
                    "Geräteschlüssel fehlt. Vorhandene Identität wird nicht ersetzt."
                )
            }

            AndroidKeystoreKmsClient.generateNewAeadKey(uri)
        }

        val wrappingKey = AndroidKeystoreKmsClient().getAead(uri)

        val encryptionBinding =
            "TobiGOATai.identity.v1:$ownerId:encryption"
                .toByteArray(Charsets.UTF_8)

        val signingBinding =
            "TobiGOATai.identity.v1:$ownerId:signing"
                .toByteArray(Charsets.UTF_8)

        fun readIdentity(): ChatCrypto.Identity {
            val content = atomic.openRead().use {
                String(it.readBytes(), Charsets.UTF_8)
            }
            val json = JSONObject(content)

            if (json.getInt("version") != 1) {
                throw GeneralSecurityException(
                    "Unbekanntes Schlüsselformat."
                )
            }

            return ChatCrypto.Identity(
                decryptionKey =
                    TinkJsonProtoKeysetFormat.parseEncryptedKeyset(
                        json.getString("encryption"),
                        wrappingKey,
                        encryptionBinding
                    ),
                signingKey =
                    TinkJsonProtoKeysetFormat.parseEncryptedKeyset(
                        json.getString("signing"),
                        wrappingKey,
                        signingBinding
                    )
            )
        }

        if (!hasStoredIdentity) {
            val identity = ChatCrypto.generateIdentity()

            val json = JSONObject()
                .put("version", 1)
                .put(
                    "encryption",
                    TinkJsonProtoKeysetFormat.serializeEncryptedKeyset(
                        identity.decryptionKey,
                        wrappingKey,
                        encryptionBinding
                    )
                )
                .put(
                    "signing",
                    TinkJsonProtoKeysetFormat.serializeEncryptedKeyset(
                        identity.signingKey,
                        wrappingKey,
                        signingBinding
                    )
                )

            val stream = atomic.startWrite()
            try {
                stream.write(
                    json.toString().toByteArray(Charsets.UTF_8)
                )
                atomic.finishWrite(stream)
            } catch (error: Exception) {
                atomic.failWrite(stream)
                throw error
            }
        }

        val restored = readIdentity()
        verifyLocally(restored, ownerId)
        return restored
    }

    private fun verifyLocally(
        identity: ChatCrypto.Identity,
        ownerId: String
    ) {
        val clientId = java.util.UUID.randomUUID().toString()
        val testText = "Lokaler Kryptografie-Test"

        val encrypted = ChatCrypto.encrypt(
            text = testText,
            senderId = ownerId,
            recipientId = ownerId,
            clientId = clientId,
            recipientPublicKey =
                identity.decryptionKey.publicKeysetHandle,
            senderSigningKey = identity.signingKey
        )

        val decrypted = ChatCrypto.decrypt(
            envelope = encrypted,
            senderId = ownerId,
            recipientId = ownerId,
            clientId = clientId,
            recipientPrivateKey = identity.decryptionKey,
            trustedSenderPublicKey =
                identity.signingKey.publicKeysetHandle
        )

        if (decrypted != testText) {
            throw GeneralSecurityException(
                "Lokaler Kryptografie-Test fehlgeschlagen."
            )
        }
    }
}
