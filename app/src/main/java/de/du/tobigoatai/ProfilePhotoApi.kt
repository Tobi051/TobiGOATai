package de.du.tobigoatai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import coil.request.CachePolicy
import coil.request.ImageRequest
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

object ProfilePhotoApi {
    private const val IMAGE_PATH = "/api/profile/photo/image"

    private fun resolvePhoto(value: String?): String? {
        if (value == null) return null
        if (value != IMAGE_PATH && !value.startsWith("$IMAGE_PATH?")) {
            return null
        }
        return ServerApi.baseUrl.trimEnd('/') + value
    }

    private fun request(
        token: String,
        method: String,
        path: String,
        bytes: ByteArray? = null
    ): JSONObject {
        val conn = URL(ServerApi.baseUrl.trimEnd('/') + path)
            .openConnection() as HttpURLConnection

        try {
            conn.requestMethod = method
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.setRequestProperty("Authorization", "Bearer $token")

            if (bytes != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "image/jpeg")
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
            }

            val status = conn.responseCode
            val stream = if (status in 200..299) {
                conn.inputStream
            } else {
                conn.errorStream
            }
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()

            val result = runCatching { JSONObject(text) }
                .getOrElse { JSONObject() }

            check(status in 200..299) {
                result.optString("error", "Bildserver: HTTP $status")
            }

            return result
        } finally {
            conn.disconnect()
        }
    }

    fun load(token: String): String? {
        val result = request(token, "GET", "/api/profile/photo")
        return resolvePhoto(result.optString("photoUrl", ""))
    }

    fun upload(context: Context, token: String, uri: Uri): String {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        val boundsStream = resolver.openInputStream(uri)
            ?: error("Bild konnte nicht geoeffnet werden.")

        boundsStream.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }

        check(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "Dieses Bildformat konnte nicht gelesen werden."
        }

        var sample = 1
        while (
            bounds.outWidth / sample > 1536 ||
            bounds.outHeight / sample > 1536
        ) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
        }

        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: error("Bild konnte nicht geladen werden.")

        val largest = maxOf(bitmap.width, bitmap.height)
        val scaled = if (largest > 768) {
            val factor = 768f / largest
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * factor).toInt().coerceAtLeast(1),
                (bitmap.height * factor).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }

        val bytes = try {
            var quality = 85
            var encoded: ByteArray

            do {
                encoded = ByteArrayOutputStream().use {
                    check(scaled.compress(Bitmap.CompressFormat.JPEG, quality, it)) {
                        "Bild konnte nicht komprimiert werden."
                    }
                    it.toByteArray()
                }
                quality -= 10
            } while (encoded.size > 950000 && quality >= 45)

            check(encoded.size <= 950000) {
                "Bild ist nach dem Verkleinern noch zu gross."
            }
            encoded
        } finally {
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
        }

        val result = request(
            token,
            "POST",
            "/api/profile/photo/upload",
            bytes
        )

        return resolvePhoto(result.optString("photoUrl", ""))
            ?: error("Server lieferte keine gueltige Bildadresse.")
    }

    fun loadBitmap(token: String, photoUrl: String): Bitmap {
        val expected = ServerApi.baseUrl.trimEnd('/') + IMAGE_PATH
        require(photoUrl == expected || photoUrl.startsWith("$expected?")) {
            "Ungueltige Profilbildadresse."
        }

        val conn = URL(photoUrl).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("Authorization", "Bearer $token")

            val status = conn.responseCode
            check(status == 200) {
                "Profilbild konnte nicht geladen werden: HTTP $status"
            }

            val bitmap = conn.inputStream.use {
                BitmapFactory.decodeStream(it)
            }

            checkNotNull(bitmap) { "Profilbild konnte nicht dekodiert werden." }
            return bitmap
        } finally {
            conn.disconnect()
        }
    }

    fun imageRequest(
        context: Context,
        photoUrl: String,
        token: String
    ): ImageRequest {
        val expected = ServerApi.baseUrl.trimEnd('/') + IMAGE_PATH
        require(photoUrl == expected || photoUrl.startsWith("$expected?")) {
            "Ungueltige Profilbildadresse."
        }

        return ImageRequest.Builder(context)
            .data(photoUrl)
            .addHeader("Authorization", "Bearer $token")
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .networkCachePolicy(CachePolicy.DISABLED)
            .build()
    }

    fun peerImageRequest(
        context: Context,
        photoUrl: String,
        token: String
    ): ImageRequest {
        val expected = ServerApi.baseUrl.trimEnd('/') + "/api/users/"
        require(photoUrl.startsWith(expected)) {
            "Ungueltige Profilbildadresse."
        }

        return ImageRequest.Builder(context)
            .data(photoUrl)
            .addHeader("Authorization", "Bearer $token")
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .networkCachePolicy(CachePolicy.DISABLED)
            .build()
    }

}
