package de.du.tobigoatai

import androidx.compose.foundation.layout.fillMaxSize
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

object ThemeStore {
    class Slot(
        val key: String,
        val label: String,
        val group: String,
        val dark: Long,
        val light: Long,
        val perMode: Boolean = true,
        val icon: String = ""
    )



    val groups = listOf(
        "nav" to "Leiste unten",
        "app" to "Überall in der App",
        "feed" to "Video-Feed",
        "chat" to "Nachrichten",
        "ai" to "Nutzungszeit"
    )

    val slots = listOf(
        Slot("nav_bg", "Leiste ganz unten", "nav", 0xFF08090B, 0xFFF1F2F5, true, "📱"),
        Slot("nav_active", "Symbol, das gerade offen ist", "nav", 0xFFFFFFFF, 0xFF111111, true, "✅"),
        Slot("nav_inactive", "Die anderen Symbole", "nav", 0xFFB6BAC3, 0xFF6B7080, true, "⚪"),
        Slot("nav_badge", "Roter Punkt für Neues", "nav", 0xFFE53935, 0xFFE53935, true, "🔴"),
        Slot("background", "Hintergrund", "app", 0xFF000000, 0xFFFFFFFF, true, "🖼"),
        Slot("surface", "Kästchen und Felder", "app", 0xFF1A1A1A, 0xFFEDEDED, true, "🗂"),
        Slot("text", "Schrift", "app", 0xFFFFFFFF, 0xFF000000, true, "🔤"),
        Slot("muted", "Kleine, graue Schrift", "app", 0xFFB0B0B0, 0xFF555555, true, "💬"),
        Slot("primary", "Knöpfe und Hervorhebungen", "app", 0xFFFFFFFF, 0xFF000000, true, "🔘"),
        Slot("outline", "Rahmen und Linien", "app", 0xFF555555, 0xFF8A8A8A, true, "▭"),
        Slot("feed_bg", "Hintergrund", "feed", 0xFF000000, 0xFF000000, false, "🎬"),
        Slot("feed_text", "Schrift und Symbole", "feed", 0xFFFFFFFF, 0xFFFFFFFF, false, "🔤"),
        Slot("feed_muted", "Reiter, der nicht offen ist", "feed", 0xFF888888, 0xFF888888, false, "⚪"),
        Slot("chat_bg", "Hintergrund", "chat", 0xFF121115, 0xFF121115, false, "💬"),
        Slot("chat_in", "Nachricht von anderen", "chat", 0xFF2B2A30, 0xFF2B2A30, false, "⬅"),
        Slot("chat_out", "Meine Nachricht", "chat", 0xFF2583F5, 0xFF2583F5, false, "➡"),
        Slot("ai_bg", "Hintergrund", "ai", 0xFF000000, 0xFF000000, false, "⏱"),
        Slot("ai_card", "Kästchen", "ai", 0xFF1A1A1A, 0xFF1A1A1A, false, "🗂"),
        Slot("ai_text", "Schrift", "ai", 0xFFFFFFFF, 0xFFFFFFFF, false, "🔤"),
        Slot("ai_accent", "Knöpfe", "ai", 0xFFFFFFFF, 0xFFFFFFFF, false, "🔘")
    )

    private var appCtx: Context? = null

    fun tc(key: String): Color {
        val ver = version
        val s = slot(key)
        val x = appCtx ?: return Color((if (UiMode.light) s.light else s.dark).toInt())
        return color(x, !UiMode.light, s)
    }

    fun custom(key: String): Color? {
        val ver = version
        val s = slot(key)
        val x = appCtx ?: return null
        return if (isCustom(x, !UiMode.light, s)) color(x, !UiMode.light, s) else null
    }

    var version by mutableIntStateOf(0)
        private set

    fun slot(key: String): Slot = slots.first { it.key == key }

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences("theme_colors", Context.MODE_PRIVATE)

    private fun name(dark: Boolean, s: Slot) =
        if (s.perMode) (if (dark) "d_" else "l_") + s.key else "x_" + s.key

    fun color(c: Context, dark: Boolean, s: Slot): Color {
        val stored = prefs(c).getLong(name(dark, s), -1L)
        val v = if (stored >= 0) stored else if (dark) s.dark else s.light
        return Color(v.toInt())
    }

    fun isCustom(c: Context, dark: Boolean, s: Slot): Boolean =
        prefs(c).contains(name(dark, s))

    fun set(c: Context, dark: Boolean, s: Slot, color: Color) {
        prefs(c).edit().putLong(name(dark, s), color.toArgb().toLong() and 0xFFFFFFFFL).apply()
        version++
    }

    fun reset(c: Context, dark: Boolean, s: Slot) {
        prefs(c).edit().remove(name(dark, s)).apply()
        version++
    }

    fun resetGroups(c: Context, dark: Boolean, groupKeys: List<String>) {
        val e = prefs(c).edit()
        slots.filter { it.group in groupKeys }.forEach { e.remove(name(dark, it)) }
        e.apply()
        version++
    }

    fun scheme(c: Context, dark: Boolean): ColorScheme {
        appCtx = c.applicationContext
        val p = color(c, dark, slot("primary"))
        val bg = color(c, dark, slot("background"))
        val s = color(c, dark, slot("surface"))
        val t = color(c, dark, slot("text"))
        val m = color(c, dark, slot("muted"))
        val o = color(c, dark, slot("outline"))
        val onP = if (p.luminance() > 0.5f) Color.Black else Color.White
        return if (dark) {
            darkColorScheme(
                primary = p, onPrimary = onP, secondary = m, onSecondary = onP,
                background = bg, onBackground = t, surface = bg, onSurface = t,
                surfaceVariant = s, onSurfaceVariant = m, outline = o, outlineVariant = o,
                surfaceContainerLowest = bg, surfaceContainerLow = s, surfaceContainer = s,
                surfaceContainerHigh = s, surfaceContainerHighest = s
            )
        } else {
            lightColorScheme(
                primary = p, onPrimary = onP, secondary = m, onSecondary = onP,
                background = bg, onBackground = t, surface = bg, onSurface = t,
                surfaceVariant = s, onSurfaceVariant = m, outline = o, outlineVariant = o,
                surfaceContainerLowest = bg, surfaceContainerLow = s, surfaceContainer = s,
                surfaceContainerHigh = s, surfaceContainerHighest = s
            )
        }
    }
}

@Composable
fun themeColor(key: String): Color {
    val ctx = LocalContext.current
    val v = ThemeStore.version
    return remember(v, key) { ThemeStore.color(ctx, true, ThemeStore.slot(key)) }
}


@Composable
fun AiThemed(content: @Composable () -> Unit) {
    val bg = themeColor("ai_bg")
    val txt = themeColor("ai_text")
    val accent = themeColor("ai_accent")
    val card = themeColor("ai_card")
    val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
    val soft = txt.copy(alpha = 0.7f)
    val line = txt.copy(alpha = 0.3f)
    val scheme = if (bg.luminance() > 0.5f) {
        lightColorScheme(
            primary = accent, onPrimary = onAccent, secondary = soft,
            background = bg, onBackground = txt, surface = bg, onSurface = txt,
            surfaceVariant = card, onSurfaceVariant = soft, outline = line, outlineVariant = line,
            surfaceContainerLowest = bg, surfaceContainerLow = card, surfaceContainer = card,
            surfaceContainerHigh = card, surfaceContainerHighest = card
        )
    } else {
        darkColorScheme(
            primary = accent, onPrimary = onAccent, secondary = soft,
            background = bg, onBackground = txt, surface = bg, onSurface = txt,
            surfaceVariant = card, onSurfaceVariant = soft, outline = line, outlineVariant = line,
            surfaceContainerLowest = bg, surfaceContainerLow = card, surfaceContainer = card,
            surfaceContainerHigh = card, surfaceContainerHighest = card
        )
    }
    androidx.compose.material3.MaterialTheme(
        colorScheme = scheme,
        shapes = androidx.compose.material3.MaterialTheme.shapes
    ) {
        androidx.compose.material3.Surface(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            color = androidx.compose.material3.MaterialTheme.colorScheme.background
        ) {
            content()
        }
    }
}
