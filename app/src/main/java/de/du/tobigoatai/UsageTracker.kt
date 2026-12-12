package de.du.tobigoatai

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object UsageTracker {
    const val BREAK_AFTER_MS = 60 * 60 * 1000L
    private const val GAP_MS = 10 * 60 * 1000L

    data class Snapshot(
        val appToday: Long = 0,
        val appWeek: Long = 0,
        val musicToday: Long = 0,
        val musicWeek: Long = 0,
        val videosToday: Int = 0,
        val streak: Long = 0,
        val tracks: List<Pair<String, String>> = emptyList()
    )

    private var prefs: SharedPreferences? = null
    private var fgStart = 0L
    private var inMusicTab = false
    private var musicStart = 0L

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext
                .getSharedPreferences("usage", Context.MODE_PRIVATE)
        }
    }

    private fun day(offset: Int = 0): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -offset)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }

    private fun addMs(key: String, ms: Long) {
        val p = prefs ?: return
        if (ms <= 0) return
        p.edit().putLong(key, p.getLong(key, 0) + ms).apply()
    }

    private fun flushApp() {
        val p = prefs ?: return
        if (fgStart == 0L) return
        val now = System.currentTimeMillis()
        if (!inMusicTab) {
            val d = now - fgStart
            addMs("app_" + day(), d)
            p.edit()
                .putLong("streak", p.getLong("streak", 0) + d)
                .putLong("last_active", now)
                .apply()
        }
        fgStart = now
    }

    private fun flushMusic() {
        if (musicStart == 0L) return
        val now = System.currentTimeMillis()
        addMs("music_" + day(), now - musicStart)
        musicStart = now
    }

    fun enterForeground() {
        val p = prefs ?: return
        val now = System.currentTimeMillis()
        if (now - p.getLong("last_active", 0) > GAP_MS) {
            p.edit().putLong("streak", 0).apply()
        }
        fgStart = now
    }

    fun leaveForeground() {
        flushApp()
        prefs?.edit()?.putLong("last_active", System.currentTimeMillis())?.apply()
        fgStart = 0L
    }

    fun setInMusicTab(value: Boolean) {
        flushApp()
        inMusicTab = value
    }

    fun setMusicPlaying(playing: Boolean) {
        flushMusic()
        musicStart = if (playing) System.currentTimeMillis() else 0L
    }

    fun videoViewed(id: String) {
        val p = prefs ?: return
        val key = "videos_" + day()
        val set = p.getStringSet(key, emptySet())!!.toMutableSet()
        if (set.add(id)) p.edit().putStringSet(key, set).apply()
    }

    fun trackPlayed(title: String, artist: String) {
        val p = prefs ?: return
        val key = "tracks_" + day()
        val set = p.getStringSet(key, emptySet())!!.toMutableSet()
        if (set.add(title + "\u0001" + artist)) p.edit().putStringSet(key, set).apply()
    }

    fun snapshot(): Snapshot {
        val p = prefs ?: return Snapshot()
        flushApp()
        flushMusic()
        var appWeek = 0L
        var musicWeek = 0L
        for (i in 0..6) {
            appWeek += p.getLong("app_" + day(i), 0)
            musicWeek += p.getLong("music_" + day(i), 0)
        }
        val tracks = p.getStringSet("tracks_" + day(), emptySet())!!
            .map { it.split("\u0001") }
            .map { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
        return Snapshot(
            appToday = p.getLong("app_" + day(), 0),
            appWeek = appWeek,
            musicToday = p.getLong("music_" + day(), 0),
            musicWeek = musicWeek,
            videosToday = p.getStringSet("videos_" + day(), emptySet())!!.size,
            streak = p.getLong("streak", 0),
            tracks = tracks
        )
    }
}
