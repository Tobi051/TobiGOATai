package de.du.tobigoatai

import android.util.Base64
import com.google.crypto.tink.HybridDecrypt
import com.google.crypto.tink.HybridEncrypt
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.PublicKeySign
import com.google.crypto.tink.PublicKeyVerify
import com.google.crypto.tink.hybrid.HybridConfig
import com.google.crypto.tink.signature.SignatureConfig
import org.json.JSONArray
import org.json.JSONObject
import java.security.GeneralSecurityException

object ChatCrypto {
    private const val VERSION = 1
    private const val MAX_ENVELOPE_BYTES = 32768

    init {
        HybridConfig.register()
        SignatureConfig.register()
    }

    data class Identity(
        val decryptionKey: KeysetHandle,
        val signingKey: KeysetHandle
    )

    fun generateIdentity(): Identity {
        return Identity(
            decryptionKey = KeysetHandle.generateNew(
                KeyTemplates.get(
                    "DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM"
                )
            ),
            signingKey = KeysetHandle.generateNew(
                KeyTemplates.get("ECDSA_P256")
            )
        )
    }

    private fun encode(bytes: ByteArray): String {
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun decode(value: String): ByteArray {
        return Base64.decode(value, Base64.NO_WRAP)
    }

    private fun context(
        senderId: String,
        recipientId: String,
        clientId: String
    ): ByteArray {
        require(senderId.isNotBlank())
        require(recipientId.isNotBlank())
        require(clientId.isNotBlank())

        return JSONArray()
            .put("TobiGOATai.Chat")
            .put(VERSION)
            .put(senderId)
            .put(recipientId)
            .put(clientId)
            .toString()
            .toByteArray(Charsets.UTF_8)
    }

    private fun signatureInput(
        context: ByteArray,
        ciphertext: ByteArray
    ): ByteArray {
        return JSONArray()
            .put(encode(context))
            .put(encode(ciphertext))
            .toString()
            .toByteArray(Charsets.UTF_8)
    }

    fun encrypt(
        text: String,
        senderId: String,
        recipientId: String,
        clientId: String,
        recipientPublicKey: KeysetHandle,
        senderSigningKey: KeysetHandle
    ): String {
        require(text.isNotBlank()) { "Nachricht ist leer." }

        val binding = context(senderId, recipientId, clientId)

        val encryptor = recipientPublicKey.getPrimitive(
            HybridEncrypt::class.java
        )

        val ciphertext = encryptor.encrypt(
            text.toByteArray(Charsets.UTF_8),
            binding
        )

        val signer = senderSigningKey.getPrimitive(
            PublicKeySign::class.java
        )

        val signature = signer.sign(
            signatureInput(binding, ciphertext)
        )

        val envelope = JSONObject()
            .put("v", VERSION)
            .put("body", encode(ciphertext))
            .put("signature", encode(signature))
            .toString()

        require(
            envelope.toByteArray(Charsets.UTF_8).size <= MAX_ENVELOPE_BYTES
        ) {
            "Nachricht ist für ein Versandpaket zu groß."
        }

        return envelope
    }

    fun decrypt(
        envelope: String,
        senderId: String,
        recipientId: String,
        clientId: String,
        recipientPrivateKey: KeysetHandle,
        trustedSenderPublicKey: KeysetHandle
    ): String {
        require(
            envelope.toByteArray(Charsets.UTF_8).size <= MAX_ENVELOPE_BYTES
        ) {
            "Nachrichtenpaket ist zu groß."
        }

        val json = JSONObject(envelope)

        if (json.getInt("v") != VERSION) {
            throw GeneralSecurityException(
                "Unbekannte Nachrichtenverschlüsselung."
            )
        }

        val ciphertext = decode(json.getString("body"))
        val signature = decode(json.getString("signature"))
        val binding = context(senderId, recipientId, clientId)

        val verifier = trustedSenderPublicKey.getPrimitive(
            PublicKeyVerify::class.java
        )

        verifier.verify(
            signature,
            signatureInput(binding, ciphertext)
        )

        val decryptor = recipientPrivateKey.getPrimitive(
            HybridDecrypt::class.java
        )

        return String(
            decryptor.decrypt(ciphertext, binding),
            Charsets.UTF_8
        )
    }
}
