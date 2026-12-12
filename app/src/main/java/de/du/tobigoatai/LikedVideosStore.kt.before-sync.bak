package de.du.tobigoatai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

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
        if (new.any { it.startsWith("${item.videoId}|") }) {
            new.removeAll { it.startsWith("${item.videoId}|") }
        } else {
            new.add(entry)
        }
        likedIds.value = new
        prefs.edit().putStringSet("likedIds", new).apply()
    }

    fun remove(id: String) {
        val new = likedIds.value.filterNot { it.startsWith("$id|") }.toSet()
        likedIds.value = new
        prefs.edit().putStringSet("likedIds", new).apply()
    }
}
