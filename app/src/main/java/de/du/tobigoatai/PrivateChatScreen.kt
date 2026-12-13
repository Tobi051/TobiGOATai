package de.du.tobigoatai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

data class PrivateChatMessage(
    val id: String,
    val text: String,
    val isMine: Boolean,
    val timeLabel: String = "",
    val dayLabel: String = ""
)

@Composable
private fun ChatAvatar(
    name: String,
    photoUrl: String?,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    token: String = ""
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF2A2A2A)),
        contentAlignment = Alignment.Center
    ) {
        if (photoUrl.isNullOrBlank()) {
            Text(
                text = name.take(1).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        } else {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val model = if (token.isNotBlank()) {
                coil.request.ImageRequest.Builder(ctx)
                    .data(photoUrl)
                    .addHeader("Authorization", "Bearer " + token)
                    .crossfade(true)
                    .build()
            } else {
                photoUrl
            }
            AsyncImage(
                model = model,
                contentDescription = tr("Profilbild von") + " $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun PrivateChatScreen(
    name: String,
    peerId: String,
    photoUrl: String?,
    token: String = "",
    messages: List<PrivateChatMessage>,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    clearDraftSignal: Int = 0,
    sending: Boolean = false,
    loading: Boolean = false,
    errorMessage: String = "",
    onBackgroundSync: (ChatBackground) -> Unit
) {
    var draft by rememberSaveableChatDraft(name)
    LaunchedEffect(clearDraftSignal) {
        if (clearDraftSignal > 0) draft = String()
    }

    val chatListState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            chatListState.animateScrollToItem(messages.lastIndex)
        }
    }

    var showBackgroundSettings by remember { mutableStateOf(false) }
    val bgContext = LocalContext.current
    val bgVersion = ChatBackgroundSignal.version.value
    val chatBackground = remember(bgVersion, peerId) { ChatBackgroundStore.load(bgContext, peerId) }
    val backgroundBrush = ChatBackgroundPresets.brushFor(bgContext, chatBackground)

    if (showBackgroundSettings) {
        ChatBackgroundSettingsScreen(
            chatKey = peerId,
            onBack = { showBackgroundSettings = false },
            onApply = { selected ->
                ChatBackgroundStore.save(bgContext, peerId, selected)
                ChatBackgroundSignal.version.value++
                onBackgroundSync(selected)
                showBackgroundSettings = false
            }
        )
        return
    }

    val background = Color(0xFF000000)
    val receivedColor = Color(0xFF262626)
    val sentColor = themeColor("chat_out")
    val fieldColor = Color(0xFF1C1C1C)
    val muted = Color(0xFF9A9A9A)

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .navigationBarsPadding()
            .imePadding()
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
                    contentDescription = tr("Zurück"),
                    tint = Color.White
                )
            }
            ChatAvatar(name, photoUrl, 42.dp, token)
            Text(
                text = name,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            )
            Icon(
                Icons.Default.Call,
                contentDescription = tr("Anrufe noch nicht verfügbar"),
                tint = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp).size(22.dp)
            )
            Icon(
                Icons.Default.StarBorder,
                contentDescription = tr("Markieren noch nicht verfügbar"),
                tint = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp).size(22.dp)
            )
            IconButton(onClick = { showBackgroundSettings = true }) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = tr("Chat-Einstellungen"),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                trackColor = Color(0xFF262626)
            )
        }

        var showError by remember(errorMessage) {
            mutableStateOf(errorMessage.isNotBlank())
        }
        LaunchedEffect(errorMessage) {
            if (errorMessage.isNotBlank()) {
                showError = true
                kotlinx.coroutines.delay(4000L)
                showError = false
            }
        }
        if (showError && errorMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2A2320))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = errorMessage,
                    color = Color(0xFFD8C3A5),
                    fontSize = 13.sp
                )
            }
        }

        LazyColumn(
            state = chatListState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (messages.isEmpty() && !loading) {
                item {
                    Text(
                        text = "Hier beginnt eure Unterhaltung.",
                        color = muted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            itemsIndexed(messages, key = { _, m -> m.id }) { index, message ->
                val next = messages.getOrNull(index + 1)
                val lastOfGroup = next == null ||
                    next.isMine != message.isMine ||
                    next.dayLabel.isNotBlank()

                Column(Modifier.fillMaxWidth()) {
                    if (message.dayLabel.isNotBlank()) {
                        Text(
                            text = message.dayLabel,
                            color = muted,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(top = 14.dp, bottom = 12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            if (message.isMine) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (!message.isMine) {
                            if (lastOfGroup) {
                                ChatAvatar(name, photoUrl, 28.dp, token)
                            } else {
                                Spacer(Modifier.size(28.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                        }

                        Surface(
                            color = if (message.isMine) sentColor else receivedColor,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(
                                    horizontal = 12.dp,
                                    vertical = 5.dp
                                )
                            ) {
                                val sharedId = remember(message.text) { extractSharedVideoId(message.text) }
                                if (sharedId != null || message.text.contains("#song:")) {
                                    SharedMediaCard(
                                        videoId = sharedId.orEmpty(),
                                        caption = sharedCaption(message.text)
                                    )
                                } else {
                                    Text(
                                        text = message.text,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(
                                            end = if (message.timeLabel.isNotBlank()) 42.dp else 0.dp
                                        )
                                    )
                                    if (message.timeLabel.isNotBlank()) {
                                        Text(
                                            text = message.timeLabel,
                                            color = Color.White.copy(alpha = 0.45f),
                                            fontSize = 9.sp,
                                            modifier = Modifier.align(Alignment.BottomEnd)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(fieldColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.CameraAlt,
                    contentDescription = tr("Kamera noch nicht verfügbar"),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(fieldColor)
                    .border(1.dp, Color(0xFF4A4A4A), RoundedCornerShape(24.dp))
                    .padding(start = 6.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(tr("Schreib etwas"), color = muted) },
                    modifier = Modifier.weight(1f),
                    maxLines = 4,
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = Color.White
                    )
                )

                if (draft.isNotBlank()) {
                    IconButton(
                        enabled = !sending,
                        onClick = { onSend(draft.trim()) }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = tr("Senden"),
                            tint = if (sending) muted else Color.White
                        )
                    }
                } else {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = tr("Bildversand noch nicht verbunden"),
                        tint = muted,
                        modifier = Modifier.padding(horizontal = 6.dp).size(22.dp)
                    )
                    Icon(
                        Icons.Default.EmojiEmotions,
                        contentDescription = tr("Sticker noch nicht verfügbar"),
                        tint = muted,
                        modifier = Modifier.padding(horizontal = 6.dp).size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberSaveableChatDraft(
    conversationKey: String
): MutableState<String> {
    return androidx.compose.runtime.saveable.rememberSaveable(conversationKey) {
        mutableStateOf("")
    }
}
