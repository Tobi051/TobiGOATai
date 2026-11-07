package de.du.tobigoatai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

object SafeSearchStore {
    lateinit var prefs: SharedPreferences
    val enabled = mutableStateOf(true)

    fun init(context: Context) {
        prefs = context.getSharedPreferences("tobigoatai", Context.MODE_PRIVATE)
        enabled.value = prefs.getBoolean("safeSearch", true)
    }

    fun setEnabled(value: Boolean) {
        enabled.value = value
        prefs.edit().putBoolean("safeSearch", value).apply()
    }
}
