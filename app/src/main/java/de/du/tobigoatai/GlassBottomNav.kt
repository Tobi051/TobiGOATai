package de.du.tobigoatai

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun GlassBottomNav(
    selected: String,
    onSelect: (String) -> Unit
) {
    val tabs = listOf("AI", "MUSIC", "PLUS", "CHAT", "PROFILE")
    val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
    val position = remember { Animatable(selectedIndex.toFloat()) }
    var stretch by remember { mutableStateOf(0f) }

    LaunchedEffect(selectedIndex) {
        position.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = spring(
                dampingRatio = 0.52f,
                stiffness = 240f
            )
        ) {
            stretch = (abs(velocity) * 0.018f).coerceIn(0f, 0.20f)
        }
        stretch = 0f
    }

    val barShape = RoundedCornerShape(34.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(barShape)
                .background(Color.Black)
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.20f),
                    barShape
                )
                .padding(horizontal = 7.dp, vertical = 6.dp)
        ) {
            val tabWidth = maxWidth / tabs.size

            WaterBubble(
                modifier = Modifier
                    .offset(x = tabWidth * position.value)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = 1f + stretch
                        scaleY = 1f - stretch * 0.55f
                    }
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .selectableGroup()
            ) {
                tabs.forEach { tab ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(28.dp))
                            .selectable(
                                selected = selected == tab,
                                role = Role.Tab,
                                onClick = { onSelect(tab) }
                            )
                    ) {
                        when (tab) {
                            "AI" -> Text("AI", color = Color.White)
                            "MUSIC" -> Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "Musik",
                                tint = Color.White
                            )
                            "PLUS" -> Icon(
                                Icons.Filled.Add,
                                contentDescription = "Plus",
                                tint = Color.White
                            )
                            "CHAT" -> Icon(
                                Icons.Filled.Chat,
                                contentDescription = "Chat",
                                tint = Color.White
                            )
                            "PROFILE" -> GlassProfileIcon()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassProfileIcon() {
    Canvas(
        modifier = Modifier
            .size(28.dp)
            .semantics { contentDescription = "Profil" }
    ) {
        val stroke = Stroke(width = 1.8.dp.toPx())
        drawCircle(
            color = Color.White,
            radius = size.width * 0.18f,
            center = Offset(size.width * 0.5f, size.height * 0.27f),
            style = stroke
        )
        val shoulders = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.90f)
            cubicTo(
                size.width * 0.18f, size.height * 0.45f,
                size.width * 0.82f, size.height * 0.45f,
                size.width * 0.84f, size.height * 0.90f
            )
        }
        drawPath(shoulders, Color.White, style = stroke)
    }
}
