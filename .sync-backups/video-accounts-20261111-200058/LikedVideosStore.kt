package de.du.tobigoatai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

object LikedVideosStore {
    lateinit var prefs: SharedPreferences
    val likedIds = mutableStateOf<Set<String>>(emptySet())

    fun init(context: Context) {
        prefs = context.getSharedPreferences("tobigoatai", Context.MODE_PRIVATE)
        likedIds.value = prefs.getStringSet("likedIds", emptySet()) ?: emptySet()
    }

    fun isLiked(id: String): Boolean {
        return likedIds.value.any { it.startsWith("$id|") }
    }

    fun toggle(item: VideoItem) {
        val entry = "${item.videoId}|${item.artist}|${item.views}|${item.releaseDate}"
        val new = likedIds.value.toMutableSet()

        val isCurrentlyLiked = new.any { it.startsWith("${item.videoId}|") }

        if (isCurrentlyLiked) {
            new.removeAll { it.startsWith("${item.videoId}|") }
        } else {
            new.add(entry)
        }

        likedIds.value = new
        prefs.edit().putStringSet("likedIds", new).apply()

        val token = ServerApi.authToken
        if (token != null) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (isCurrentlyLiked) {
                        ServerApi.removeLike(token, "video", item.videoId)
                    } else {
                        ServerApi.addLike(
                            token = token,
                            type = "video",
                            id = item.videoId,
                            title = "",
                            thumbnail = "https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg",
                            artist = item.artist,
                            views = item.views,
                            releaseDate = item.releaseDate
                        )
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun remove(id: String) {
        val new = likedIds.value.filterNot { it.startsWith("$id|") }.toSet()
        likedIds.value = new
        prefs.edit().putStringSet("likedIds", new).apply()

        val token = ServerApi.authToken
        if (token != null) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    ServerApi.removeLike(token, "video", id)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun syncFromServer(token: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = ServerApi.getLikes(token)
                val videos = response.optJSONArray("videos") ?: return@launch

                val serverLikes = mutableSetOf<String>()

                for (i in 0 until videos.length()) {
                    val item = videos.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    if (id.isNotBlank()) {
                        val local = likedIds.value
                            .firstOrNull { it.startsWith("$id|") }
                            ?.split("|")

                        fun field(name: String, position: Int): String {
                            val remote = item.optString(name, "")
                            if (remote.isNotBlank() && remote != "null" && remote != "synced") {
                                return remote.replace("|", " ")
                            }

                            val cached = local?.getOrNull(position).orEmpty()
                            return if (cached == "synced") "" else cached
                        }

                        val artist = field("artist", 1)
                        val views = field("views", 2)
                        val releaseDate = field("releaseDate", 3)

                        serverLikes.add("$id|$artist|$views|$releaseDate")
                    }
                }

                if (ServerApi.authToken != token) return@launch
                likedIds.value = serverLikes
                prefs.edit().putStringSet("likedIds", serverLikes).apply()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
