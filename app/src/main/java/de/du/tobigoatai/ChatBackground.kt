package de.du.tobigoatai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Shader
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

data class ChatBackground(
    val presetId: String = "default",
    val imageFile: String = "",
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val zoom: Float = 1f
) {
    val isImage: Boolean get() = presetId == "image" && imageFile.isNotBlank()
}

data class BackgroundPreset(
    val id: String,
    val label: String,
    val colors: List<Color>
) {
    val brush: Brush get() = Brush.verticalGradient(colors)
}

object ChatBackgroundPresets {
    val all = listOf(
        BackgroundPreset("default", "Standard", listOf(Color(0xFF0E0E0E), Color(0xFF1A1A1A))),
        BackgroundPreset("sunset", "Sonnenuntergang", listOf(Color(0xFFFF512F), Color(0xFFDD2476), Color(0xFF1A1A2E))),
        BackgroundPreset("ocean", "Ozean", listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))),
        BackgroundPreset("midnight", "Mitternacht", listOf(Color(0xFF000000), Color(0xFF141E30), Color(0xFF243B55))),
        BackgroundPreset("forest", "Wald", listOf(Color(0xFF0B3D2E), Color(0xFF1E5631), Color(0xFF0A2A20))),
        BackgroundPreset("violet", "Violett", listOf(Color(0xFF42275A), Color(0xFF734B6D))),
        BackgroundPreset("sky", "Himmel", listOf(Color(0xFF1E3C72), Color(0xFF2A5298))),
        BackgroundPreset("ember", "Glut", listOf(Color(0xFF1F1C18), Color(0xFF8E0E00)))
    )

    fun find(id: String): BackgroundPreset = all.firstOrNull { it.id == id } ?: all.first()

    fun brushFor(context: Context, background: ChatBackground): Brush {
        if (background.isImage) {
            val file = File(context.filesDir, background.imageFile)
            val bitmap = if (file.exists()) BitmapFactory.decodeFile(file.path) else null
            if (bitmap != null) {
                return ChatImageBrush(bitmap, background.offsetX, background.offsetY, background.zoom)
            }
        }
        return find(background.presetId).brush
    }
}

class ChatImageBrush(
    private val bitmap: Bitmap,
    private val offsetX: Float,
    private val offsetY: Float,
    private val zoom: Float
) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val base = max(size.width / bitmap.width, size.height / bitmap.height)
        val scale = base * zoom
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        val extraX = (bitmap.width * scale - size.width) / 2f
        val extraY = (bitmap.height * scale - size.height) / 2f
        matrix.postTranslate(
            (size.width - bitmap.width * scale) / 2f - offsetX * extraX,
            (size.height - bitmap.height * scale) / 2f - offsetY * extraY
        )
        shader.setLocalMatrix(matrix)
        return shader
    }
}

object ChatBackgroundStore {
    private fun prefs(context: Context) =
        context.getSharedPreferences("chat_backgrounds_v1", Context.MODE_PRIVATE)

    fun load(context: Context, chatKey: String): ChatBackground {
        val raw = prefs(context).getString("bg_$chatKey", null) ?: return ChatBackground()
        return try {
            val json = JSONObject(raw)
            ChatBackground(
                presetId = json.optString("presetId", "default"),
                imageFile = json.optString("imageFile", ""),
                offsetX = json.optDouble("offsetX", 0.0).toFloat(),
                offsetY = json.optDouble("offsetY", 0.0).toFloat(),
                zoom = json.optDouble("zoom", 1.0).toFloat()
            )
        } catch (_: Exception) {
            ChatBackground()
        }
    }

    fun save(context: Context, chatKey: String, background: ChatBackground) {
        val json = JSONObject().apply {
            put("presetId", background.presetId)
            put("imageFile", background.imageFile)
            put("offsetX", background.offsetX.toDouble())
            put("offsetY", background.offsetY.toDouble())
            put("zoom", background.zoom.toDouble())
        }
        prefs(context).edit().putString("bg_$chatKey", json.toString()).apply()
    }

    fun importImage(context: Context, uri: Uri): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(input) ?: return null
            input.close()
            val maxSide = 1440
            val factor = min(1f, maxSide.toFloat() / max(bitmap.width, bitmap.height))
            val scaled = if (factor < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * factor).toInt().coerceAtLeast(1),
                    (bitmap.height * factor).toInt().coerceAtLeast(1),
                    true
                )
            } else bitmap
            val file = File(context.filesDir, "chatbg_" + System.currentTimeMillis() + ".jpg")
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            file.name
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
fun ChatBackgroundSettingsScreen(
    chatKey: String,
    onBack: () -> Unit,
    onApply: (ChatBackground) -> Unit
) {
    val context = LocalContext.current
    val current = remember { ChatBackgroundStore.load(context, chatKey) }
    var selectedPreset by remember { mutableStateOf(current.presetId) }
    var pendingImage by remember { mutableStateOf(if (current.isImage) current.imageFile else "") }
    var offsetX by remember { mutableStateOf(current.offsetX) }
    var offsetY by remember { mutableStateOf(current.offsetY) }
    var zoom by remember { mutableStateOf(current.zoom) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val name = ChatBackgroundStore.importImage(context, uri)
            if (name != null) {
                pendingImage = name
                selectedPreset = "image"
                offsetX = 0f
                offsetY = 0f
                zoom = 1f
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Zurück",
                    tint = Color.White
                )
            }
            Text(
                text = "Chat Hintergrund",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = "Farbverläufe",
            color = Color(0xFF9A9A9A),
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp)
        )

        ChatBackgroundPresets.all.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { preset ->
                    val active = selectedPreset == preset.id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedPreset = preset.id }
                            .background(preset.brush)
                            .border(
                                width = if (active) 2.dp else 0.dp,
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp)
                            )
                    ) {
                        Text(
                            text = preset.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        )
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Text(
            text = "Eigenes Bild",
            color = Color(0xFF9A9A9A),
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
        )

        OutlinedButton(
            onClick = { picker.launch("image/*") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(tr("Bild aus Galerie wählen"))
        }

        if (pendingImage.isNotBlank()) {
            val file = File(context.filesDir, pendingImage)
            val bitmap = remember(pendingImage) {
                if (file.exists()) BitmapFactory.decodeFile(file.path) else null
            }
            if (bitmap != null) {
                Text(
                    text = "Ausschnitt wählen",
                    color = Color(0xFF9A9A9A),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Vorschau",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = offsetX * size.width / 2f
                                translationY = offsetY * size.height / 2f
                            }
                    )
                }
                Text(
                    text = "Horizontal",
                    color = Color(0xFF9A9A9A),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp)
                )
                Slider(
                    value = offsetX,
                    onValueChange = { offsetX = it },
                    valueRange = -1f..1f,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Text(
                    text = "Vertikal",
                    color = Color(0xFF9A9A9A),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                Slider(
                    value = offsetY,
                    onValueChange = { offsetY = it },
                    valueRange = -1f..1f,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Text(
                    text = "Zoom",
                    color = Color(0xFF9A9A9A),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                Slider(
                    value = zoom,
                    onValueChange = { zoom = it },
                    valueRange = 1f..3f,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        Button(
            onClick = {
                onApply(
                    ChatBackground(
                        presetId = selectedPreset,
                        imageFile = if (selectedPreset == "image") pendingImage else "",
                        offsetX = offsetX,
                        offsetY = offsetY,
                        zoom = zoom
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Text(tr("Übernehmen"))
        }
    }
}

object ChatBackgroundSync {
    const val PREFIX = "\u0001BGSYNC\u0001"

    fun encode(background: ChatBackground): String {
        val json = JSONObject().apply {
            put("presetId", background.presetId)
            put("imageFile", background.imageFile)
            put("offsetX", background.offsetX.toDouble())
            put("offsetY", background.offsetY.toDouble())
            put("zoom", background.zoom.toDouble())
        }
        return PREFIX + json.toString()
    }

    fun decode(text: String): ChatBackground? {
        if (!text.startsWith(PREFIX)) return null
        return try {
            val json = JSONObject(text.substring(PREFIX.length))
            ChatBackground(
                presetId = json.optString("presetId", "default"),
                imageFile = json.optString("imageFile", ""),
                offsetX = json.optDouble("offsetX", 0.0).toFloat(),
                offsetY = json.optDouble("offsetY", 0.0).toFloat(),
                zoom = json.optDouble("zoom", 1.0).toFloat()
            )
        } catch (_: Exception) {
            null
        }
    }
}

object ChatBackgroundSignal {
    val version = androidx.compose.runtime.mutableIntStateOf(0)
}
