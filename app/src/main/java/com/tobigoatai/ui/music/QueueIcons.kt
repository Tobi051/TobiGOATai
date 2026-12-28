package com.tobigoatai.ui.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object QueueIcons {
    val List: ImageVector by lazy {
        ImageVector.Builder(
            name = "QueueList",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(3f, 6f); horizontalLineToRelative(3f); verticalLineToRelative(2.4f); horizontalLineToRelative(-3f); close()
                moveTo(8f, 6f); horizontalLineToRelative(13f); verticalLineToRelative(2.4f); horizontalLineToRelative(-13f); close()
                moveTo(3f, 10.8f); horizontalLineToRelative(3f); verticalLineToRelative(2.4f); horizontalLineToRelative(-3f); close()
                moveTo(8f, 10.8f); horizontalLineToRelative(13f); verticalLineToRelative(2.4f); horizontalLineToRelative(-13f); close()
                moveTo(3f, 15.6f); horizontalLineToRelative(3f); verticalLineToRelative(2.4f); horizontalLineToRelative(-3f); close()
                moveTo(8f, 15.6f); horizontalLineToRelative(13f); verticalLineToRelative(2.4f); horizontalLineToRelative(-13f); close()
            }
        }.build()
    }
}
