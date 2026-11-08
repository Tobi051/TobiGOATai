package de.du.tobigoatai

import androidx.compose.runtime.mutableStateOf

object FeedRefresh {
    val counter = mutableStateOf(0)
    val pendingRefresh = mutableStateOf(false)
    var emptyRetryCount = 0
}
