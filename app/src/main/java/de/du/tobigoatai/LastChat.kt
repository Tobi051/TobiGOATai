package de.du.tobigoatai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object LastChat {
    var peerId by mutableStateOf("")
    var name by mutableStateOf("")
}
