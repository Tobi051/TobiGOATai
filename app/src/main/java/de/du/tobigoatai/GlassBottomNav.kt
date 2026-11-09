package de.du.tobigoatai

import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun GlassBottomNav(
    selected: String,
    onSelect: (String) -> Unit
) {
    val tabs = listOf("AI", "MUSIC", "PLUS", "CHAT", "PROFILE")
    val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
    val barShape = RoundedCornerShape(32.dp)
    val bubbleShape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(barShape)
                .background(Color.Black)
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.22f),
                    barShape
                )
                .padding(5.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val bubbleOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.8f,
                    stiffness = 350f
                )
            )

            Box(
                modifier = Modifier
                    .offset(x = bubbleOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(bubbleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.30f),
                                Color.White.copy(alpha = 0.10f),
                                Color.White.copy(alpha = 0.18f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.40f)
                            )
                        ),
                        bubbleShape
                    )
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.65f))
                )
            }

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
                            .clip(bubbleShape)
                            .selectable(
                                selected = selected == tab,
                                role = Role.Tab,
                                onClick = { onSelect(tab) }
                            )
                    ) {
                        when (tab) {
                            "AI" -> Text(
                                text = "AI",
                                color = Color.White
                            )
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
            center = Offset(
                size.width * 0.5f,
                size.height * 0.27f
            ),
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

        drawPath(
            path = shoulders,
            color = Color.White,
            style = stroke
        )
    }
}
