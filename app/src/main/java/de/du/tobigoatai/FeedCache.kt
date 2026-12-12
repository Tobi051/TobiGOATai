package de.du.tobigoatai

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

object FeedCache {

    private val db = FirebaseFirestore.getInstance()

    private fun docName(mode: String): String =
        if (mode == "all") "feed_all" else "feed_foryou"

    suspend fun getCachedVideos(mode: String): List<VideoItem> {
        return try {
            val snapshot = db.collection("feedCache")
                .document(docName(mode))
                .get()
                .await()

            val raw = snapshot.get("videos") as? List<Map<String, Any?>> ?: emptyList()

            raw.mapNotNull { map ->
                val videoId = map["videoId"] as? String ?: return@mapNotNull null
                val artist = map["artist"] as? String ?: ""
                val releaseDate = map["releaseDate"] as? String ?: ""
                val views = map["views"] as? String ?: ""

                VideoItem(
                    videoId = videoId,
                    artist = artist,
                    releaseDate = releaseDate,
                    views = views
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveVideos(mode: String, videos: List<VideoItem>) {
        try {
            val data = mapOf(
                "videos" to videos.map {
                    mapOf(
                        "videoId" to it.videoId,
                        "artist" to it.artist,
                        "releaseDate" to it.releaseDate,
                        "views" to it.views
                    )
                },
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection("feedCache")
                .document(docName(mode))
                .set(data, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            // Der Cache darf den Feed nicht blockieren.
        }
    }

    suspend fun isCacheFresh(
        mode: String,
        maxAgeMillis: Long = 6 * 60 * 60 * 1000L
    ): Boolean {
        return try {
            val snapshot = db.collection("feedCache")
                .document(docName(mode))
                .get()
                .await()

            val updated = snapshot.getLong("updatedAt") ?: return false
            val age = System.currentTimeMillis() - updated
            age < maxAgeMillis
        } catch (e: Exception) {
            false
        }
    }
}
