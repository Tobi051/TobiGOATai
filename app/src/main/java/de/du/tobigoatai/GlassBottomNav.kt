package de.du.tobigoatai

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun GlassBottomNav(
    selected: String,
    onSelect: (String) -> Unit
) {
    val tabs = listOf("AI", "MUSIC", "PLUS", "CHAT", "PROFILE")
    val index = tabs.indexOf(selected).coerceAtLeast(0)
    val position by animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 380f
        )
    )

    Column(
        Modifier
            .fillMaxWidth()
            .background(ThemeStore.tc("nav_bg"))
            .navigationBarsPadding()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.10f))
        )

        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            val cellWidth = maxWidth / tabs.size
            val shape = RoundedCornerShape(16.dp)

            Box(
                Modifier
                    .offset(x = cellWidth * position + 6.dp)
                    .width(cellWidth - 12.dp)
                    .height(42.dp)
                    .align(Alignment.CenterStart)
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color(0xFFCBDCF5).copy(alpha = 0.10f),
                                Color.White.copy(alpha = 0.05f),
                                Color.White.copy(alpha = 0.18f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.72f),
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.30f)
                            )
                        ),
                        shape = shape
                    )
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.55f))
                )
            }

            Row(
                Modifier
                    .fillMaxSize()
                    .selectableGroup()
            ) {
                tabs.forEach { tab ->
                    val active = tab == selected
                    val tint = if (active) {
                        ThemeStore.tc("nav_active")
                    } else {
                        ThemeStore.tc("nav_inactive")
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = active,
interactionSource = remember { MutableInteractionSource() },
indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(tab) }
                            )
                    ) {
                        when (tab) {
                            "AI" -> androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
                                val w = size.width
                                val h = size.height
                                val barW = w * 0.24f
                                val gap = (w - 3 * barW) / 2f
                                listOf(0.5f, 1f, 0.72f).forEachIndexed { i, f ->
                                    drawRoundRect(
                                        color = tint,
                                        topLeft = androidx.compose.ui.geometry.Offset(
                                            i * (barW + gap),
                                            h * (1f - f)
                                        ),
                                        size = androidx.compose.ui.geometry.Size(barW, h * f),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 3f)
                                    )
                                }
                            }
                            "MUSIC" -> Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = tr("Musik"),
                                tint = tint
                            )
                            "PLUS" -> Icon(
                                Icons.Default.Add,
                                contentDescription = "Plus",
                                tint = tint
                            )
                            "CHAT" -> Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Chat,
                                    contentDescription = "Chat",
                                    tint = tint
                                )
                                if (UnreadBadge.total > 0) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 8.dp, y = (-6).dp)
                                            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                            .background(ThemeStore.tc("nav_badge"), CircleShape)
                                            .padding(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = if (UnreadBadge.total > 9) "9+" else UnreadBadge.total.toString(),
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            "PROFILE" -> Icon(
                                Icons.Default.PersonOutline,
                                contentDescription = tr("Profil"),
                                tint = tint
                            )
                        }
                    }
                }
            }
        }
    }
}
