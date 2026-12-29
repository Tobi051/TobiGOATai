package de.du.tobigoatai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

object UiMode {
    var light by mutableStateOf(false)
}

fun lc(v: Long): Color {
    val c = Color(v)
    if (!UiMode.light) return c
    val r = c.red
    val g = c.green
    val b = c.blue
    val a = c.alpha
    val mx = maxOf(r, g, b)
    val mn = minOf(r, g, b)
    val l = (mx + mn) / 2f
    if (l < 0.02f || l > 0.98f) return c
    val d = mx - mn
    val s = if (d == 0f) 0f else d / (1f - abs(2f * l - 1f))
    if (s > 0.3f && l in 0.3f..0.7f) return c
    var h = when {
        d == 0f -> 0f
        mx == r -> ((g - b) / d) % 6f
        mx == g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    }
    if (h < 0f) h += 6f
    val nl = 1f - l
    val q = (1f - abs(2f * nl - 1f)) * s
    val x = q * (1f - abs(h % 2f - 1f))
    val m = nl - q / 2f
    val (r1, g1, b1) = when (h.toInt()) {
        0 -> Triple(q, x, 0f)
        1 -> Triple(x, q, 0f)
        2 -> Triple(0f, q, x)
        3 -> Triple(0f, x, q)
        4 -> Triple(x, 0f, q)
        else -> Triple(q, 0f, x)
    }
    return Color(
        (r1 + m).coerceIn(0f, 1f), (g1 + m).coerceIn(0f, 1f), (b1 + m).coerceIn(0f, 1f), a
    )
}

fun fg(): Color = if (UiMode.light) Color(0xFF14141A) else Color.White
fun inv(): Color = if (UiMode.light) Color.White else Color.Black
