package com.tobigoatai.ui.music

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class SavedSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?,
    val audioUrl: String? = null,
    val downloadUrl: String? = null,
    val source: String? = null,
    val youtubeVideoId: String? = null,
    val isDownloadable: Boolean = false
)

object MusicPrefs {
    private const val PREFS = "music_prefs"
    private val gson = Gson()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadLiked(context: Context): MutableList<SavedSong> {
        val json = prefs(context).getString("liked", null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<SavedSong>>() {}.type
        return gson.fromJson(json, type) ?: mutableListOf()
    }

    fun saveLiked(context: Context, list: List<SavedSong>) {
        prefs(context).edit().putString("liked", gson.toJson(list)).apply()
    }

    fun loadPlaylists(context: Context): MutableMap<String, MutableList<SavedSong>> {
        val json = prefs(context).getString("playlists", null) ?: return mutableMapOf()
        val type = object : TypeToken<MutableMap<String, MutableList<SavedSong>>>() {}.type
        return gson.fromJson(json, type) ?: mutableMapOf()
    }

    fun savePlaylists(context: Context, map: Map<String, List<SavedSong>>) {
        prefs(context).edit().putString("playlists", gson.toJson(map)).apply()
    }
}
