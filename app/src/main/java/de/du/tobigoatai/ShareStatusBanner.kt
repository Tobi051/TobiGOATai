package de.du.tobigoatai

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup

@Composable
fun ShareStatusBanner(text: String?, onDone: () -> Unit) {
    if (text == null) return
    LaunchedEffect(text) {
        kotlinx.coroutines.delay(2200)
        onDone()
    }
    Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, -140)) {
        Surface(
            color = Color(0xEE1E1E1E),
            shape = RoundedCornerShape(22.dp)
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
    }
}
