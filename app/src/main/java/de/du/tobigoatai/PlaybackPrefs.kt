package de.du.tobigoatai

import android.content.Context

object PlaybackPrefs {
    fun autoplayEnabled(context: Context): Boolean {
        val p = context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val on = p.getBoolean("autoplay", true)
        val saver = p.getBoolean("data_saver", false) || p.getBoolean("datensparmodus", false)
        return on && !saver
    }

    fun autoplayParam(context: Context): Int = if (autoplayEnabled(context)) 1 else 0
}
