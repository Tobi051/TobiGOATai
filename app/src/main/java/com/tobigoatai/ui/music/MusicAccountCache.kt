package com.tobigoatai.ui.music

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object MusicAccountCache {
    private val gson = Gson()

    private fun prefs(context: Context, userId: String) =
        context.getSharedPreferences(
            "music_account_$userId",
            Context.MODE_PRIVATE
        )

    fun loadLiked(context: Context, userId: String): List<SavedSong> {
        val json = prefs(context, userId).getString("liked", null)
            ?: return emptyList()
        val type = object : TypeToken<List<SavedSong>>() {}.type
        return gson.fromJson<List<SavedSong>>(json, type) ?: emptyList()
    }

    fun loadPlaylists(
        context: Context,
        userId: String
    ): Map<String, List<SavedSong>> {
        val json = prefs(context, userId).getString("playlists", null)
            ?: return emptyMap()
        val type = object : TypeToken<Map<String, List<SavedSong>>>() {}.type
        return gson.fromJson<Map<String, List<SavedSong>>>(json, type)
            ?: emptyMap()
    }

    fun save(
        context: Context,
        userId: String,
        liked: List<SavedSong>,
        playlists: Map<String, List<SavedSong>>
    ) {
        prefs(context, userId).edit()
            .putString("liked", gson.toJson(liked))
            .putString("playlists", gson.toJson(playlists))
            .apply()
    }
    fun isLegacyMigrated(context: Context, userId: String): Boolean {
        return prefs(context, userId).getBoolean("legacyMigrated", false)
    }

    fun markLegacyMigrated(context: Context, userId: String) {
        prefs(context, userId).edit()
            .putBoolean("legacyMigrated", true)
            .apply()
    }

}
