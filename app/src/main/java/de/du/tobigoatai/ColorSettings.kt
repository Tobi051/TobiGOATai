package de.du.tobigoatai
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val presets = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFF1A1A1A, 0xFF8A8A8A,
    0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047,
    0xFF00ACC1, 0xFF1E88E5, 0xFF8E24AA, 0xFFD81B60
)

private fun parseHex(s: String): Color? {
    val t = s.trim().removePrefix("#")
    if (t.length != 6) return null
    val v = t.toLongOrNull(16) ?: return null
    return Color((0xFF000000 or v).toInt())
}

private fun toHex(c: Color): String = "#%06X".format(c.toArgb() and 0xFFFFFF)

@Composable
private fun MenuCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(tr(title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    tr(subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Text("›", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
fun ColorSettingsSection(dark: Boolean) {
    var open by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MenuCard("Hintergrundfarbe AI-Chat", "Hintergrund, Karte, Text und Buttons") { open = "ai" }
        MenuCard("App-Farben", "Allgemein, Video-Feed und privater Chat") { open = "app" }
    }

    if (open == "ai") {
        ColorSettingsDialog(dark, "Hintergrundfarbe AI-Chat", listOf("ai")) { open = null }
    }
    if (open == "app") {
        ColorSettingsDialog(dark, "App-Farben", listOf("app", "feed", "chat")) { open = null }
    }
}

@Composable
private fun ColorTile(modifier: Modifier, slot: ThemeStore.Slot, dark: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val version = ThemeStore.version
    val color = remember(version) { ThemeStore.color(ctx, dark, slot) }
    val custom = remember(version) { ThemeStore.isCustom(ctx, dark, slot) }

    Card(
        modifier = modifier.clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(color, MaterialTheme.shapes.small)
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                tr(slot.label),
                style = MaterialTheme.typography.bodyMedium,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                toHex(color) + if (custom) tr(" · angepasst") else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ColorSettingsDialog(dark: Boolean, title: String, groupKeys: List<String>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var editing by remember { mutableStateOf<ThemeStore.Slot?>(null) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .padding(top = 40.dp, bottom = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(tr(title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(tr("Fertig")) }
                }

                groupKeys.forEach { gk ->
                    val groupTitle = ThemeStore.groups.first { it.first == gk }.second
                    val groupSlots = ThemeStore.slots.filter { it.group == gk }
                    val perMode = groupSlots.firstOrNull()?.perMode == true
                    val suffix = if (perMode) (if (dark) tr(" · Dunkelmodus") else tr(" · Hellmodus")) else ""

                    Spacer(Modifier.height(6.dp))
                    Text(groupIcon(gk) + "  " + tr(groupTitle) + suffix, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp, bottom = 2.dp))

                    groupSlots.forEach { slot ->
                        ColorRow(slot, dark) { editing = slot }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { ThemeStore.resetGroups(ctx, dark, groupKeys) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(tr("Alle Farben zurücksetzen"))
                }
            }
        }
    }

    val slot = editing
    if (slot != null) {
        val current = ThemeStore.color(ctx, dark, slot)
        var hex by remember(slot) { mutableStateOf(toHex(current)) }
        val preview = parseHex(hex) ?: current

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(tr(slot.label), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(preview, MaterialTheme.shapes.small)
                            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                    )
                    presets.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { v ->
                                val c = Color(v.toInt())
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(c, MaterialTheme.shapes.small)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                                        .clickable { hex = toHex(c) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { hex = it.take(7) },
                        label = { Text(tr("Hex (#RRGGBB)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    TextButton(
                        onClick = {
                            ThemeStore.reset(ctx, dark, slot)
                            editing = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Auf Standard zurücksetzen")) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    parseHex(hex)?.let { ThemeStore.set(ctx, dark, slot, it) }
                    editing = null
                }) { Text(tr("Übernehmen")) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text(tr("Abbrechen")) }
            }
        )
    }
}

@Composable
private fun ColorRowOld(slot: ThemeStore.Slot, dark: Boolean, onEdit: () -> Unit) {
    val ctx = LocalContext.current
    val version = ThemeStore.version
    val color = remember(version) { ThemeStore.color(ctx, dark, slot) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(color, androidx.compose.foundation.shape.CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(slot.icon, fontSize = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp))
            }
            Spacer(Modifier.width(12.dp))
            Text(tr(slot.label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Button(onClick = onEdit, shape = MaterialTheme.shapes.medium) { Text(tr("Anpassen")) }
        }
    }
}

private fun groupIcon(key: String): String = when (key) {
    "nav" -> "📱"
    "app" -> "🎨"
    "feed" -> "🎬"
    "chat" -> "💬"
    "ai" -> "⏱"
    else -> "•"
}

@Composable
private fun SlotPreview(slot: ThemeStore.Slot, dark: Boolean, color: Color) {
    val ctx = LocalContext.current
    val ver = ThemeStore.version
    fun c(key: String): Color = ThemeStore.color(ctx, dark, ThemeStore.slot(key))
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    val line = MaterialTheme.colorScheme.outline
    val base = Modifier.width(64.dp).height(44.dp)
    val ts = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp)
    val small = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)
    fun bgOf(key: String) = base.background(c(key), shape).border(1.dp, line, shape)
    when (slot.key) {
        "nav_bg" -> Box(base.background(color, shape).border(1.dp, line, shape), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp), tint = c("nav_inactive"))
                Icon(Icons.Default.Add, null, Modifier.size(16.dp), tint = c("nav_inactive"))
                Icon(Icons.Default.PersonOutline, null, Modifier.size(16.dp), tint = c("nav_inactive"))
            }
        }
        "nav_active" -> Box(bgOf("nav_bg"), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, null, Modifier.size(24.dp), tint = color)
        }
        "nav_inactive" -> Box(bgOf("nav_bg"), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Chat, null, Modifier.size(22.dp), tint = color)
        }
        "nav_badge" -> Box(base, contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(24.dp).background(color, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("3", color = Color.White, fontSize = small) }
        }
        "surface", "ai_card" -> Box(bgOf(if (slot.key == "surface") "background" else "ai_bg"), contentAlignment = Alignment.Center) {
            Box(Modifier.size(44.dp, 26.dp).background(color, androidx.compose.foundation.shape.RoundedCornerShape(8.dp)))
        }
        "text" -> Box(bgOf("background"), contentAlignment = Alignment.Center) { Text(tr("Aa"), color = color, fontSize = ts) }
        "muted" -> Box(bgOf("background"), contentAlignment = Alignment.Center) { Text(tr("abc"), color = color, fontSize = small) }
        "primary" -> Box(bgOf("background"), contentAlignment = Alignment.Center) {
            Box(Modifier.size(44.dp, 24.dp).background(color, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)))
        }
        "ai_accent" -> Box(bgOf("ai_bg"), contentAlignment = Alignment.Center) {
            Box(Modifier.size(44.dp, 24.dp).background(color, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)))
        }
        "outline" -> Box(base.background(c("background"), shape).border(2.dp, color, shape))
        "feed_text", "feed_muted" -> Box(bgOf("feed_bg"), contentAlignment = Alignment.Center) { Text(tr("Aa"), color = color, fontSize = ts) }
        "ai_text" -> Box(bgOf("ai_bg"), contentAlignment = Alignment.Center) { Text(tr("Aa"), color = color, fontSize = ts) }
        "chat_in" -> Box(bgOf("chat_bg"), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.padding(start = 8.dp).size(40.dp, 22.dp).background(color, androidx.compose.foundation.shape.RoundedCornerShape(10.dp, 10.dp, 10.dp, 2.dp)))
        }
        "chat_out" -> Box(bgOf("chat_bg"), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.padding(end = 8.dp).size(40.dp, 22.dp).background(color, androidx.compose.foundation.shape.RoundedCornerShape(10.dp, 10.dp, 2.dp, 10.dp)))
        }
        else -> Box(base.background(color, shape).border(1.dp, line, shape))
    }
}

@Composable
private fun ColorRow(slot: ThemeStore.Slot, dark: Boolean, onEdit: () -> Unit) {
    val ctx = LocalContext.current
    val version = ThemeStore.version
    val color = remember(version) { ThemeStore.color(ctx, dark, slot) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            SlotPreview(slot, dark, color)
            Spacer(Modifier.width(14.dp))
            Text(tr(slot.label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Button(onClick = onEdit, shape = MaterialTheme.shapes.medium) { Text(tr("Anpassen")) }
        }
    }
}
