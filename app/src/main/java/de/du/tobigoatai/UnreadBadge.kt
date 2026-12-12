package de.du.tobigoatai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

object UnreadBadge {
    var total by mutableIntStateOf(0)
    fun setFrom(counts: Map<String, Int>) { total = counts.values.sum() }
}
