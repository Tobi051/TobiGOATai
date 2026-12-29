package de.du.tobigoatai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val SheetBg: androidx.compose.ui.graphics.Color get() = lc(0xFF16161D)
private val FieldBg: androidx.compose.ui.graphics.Color get() = lc(0xFF0B0B10)
private val Line: androidx.compose.ui.graphics.Color get() = lc(0xFF262633)
private val AvatarBg: androidx.compose.ui.graphics.Color get() = lc(0xFF22222C)
private val TextMain: androidx.compose.ui.graphics.Color get() = lc(0xFFF4F4F8)
private val TextSoft: androidx.compose.ui.graphics.Color get() = lc(0xFFD0D0DA)
private val TextMuted: androidx.compose.ui.graphics.Color get() = lc(0xFF9A9AA8)

data class ShareFriend(
    val id: String,
    val name: String,
    val avatarUrl: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(
    friends: List<ShareFriend>,
    shareTitle: String,
    shareTypeLabel: String,
    thumbnailUrl: String?,
    onDismiss: () -> Unit,
    onSend: (friendIds: List<String>, message: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }

    val visibleFriends = friends.filter { it.name.contains(query.trim(), ignoreCase = true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBg,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 14.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(lc(0xFF3A3A4A))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "An Freunde senden",
                    color = TextMain,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Outlined.Close, "Schließen", tint = TextMuted, modifier = Modifier.size(22.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 64.dp, height = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AvatarBg)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        shareTitle, color = TextMain, fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(shareTypeLabel, color = TextMuted, fontSize = 12.sp)
                }
            }

            ShareField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Freund suchen",
                showSearchIcon = true,
                modifier = Modifier.padding(top = 14.dp)
            )

            if (friends.isEmpty()) {
                Text(
                    text = "Du hast noch keine Freunde.",
                    color = TextMuted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleFriends, key = { it.id }) { friend ->
                        FriendCell(
                            friend = friend,
                            selected = friend.id in selected,
                            onClick = {
                                selected = if (friend.id in selected) selected - friend.id
                                else selected + friend.id
                            }
                        )
                    }
                }
            }

            ShareField(
                value = message,
                onValueChange = { message = it },
                placeholder = "Nachricht hinzufügen (optional)",
                showSearchIcon = false,
                modifier = Modifier.padding(top = 16.dp)
            )

            val count = selected.size
            Button(
                onClick = { onSend(selected.toList(), message.trim()) },
                enabled = count > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TextMain,
                    contentColor = FieldBg,
                    disabledContainerColor = TextMain.copy(alpha = 0.25f),
                    disabledContentColor = FieldBg.copy(alpha = 0.7f)
                )
            ) {
                Text(
                    text = when (count) {
                        0 -> "Freunde auswählen"
                        1 -> "An 1 Freund senden"
                        else -> "An $count Freunde senden"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FriendCell(friend: ShareFriend, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Box(
                    Modifier
                        .matchParentSize()
                        .border(2.dp, TextMain, CircleShape)
                )
            }
            if (friend.avatarUrl != null) {
                AsyncImage(
                    model = friend.avatarUrl,
                    contentDescription = friend.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(AvatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = friend.name.take(1).uppercase(),
                        color = TextMain,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .border(2.dp, SheetBg, CircleShape)
                        .clip(CircleShape)
                        .background(TextMain),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, null, tint = FieldBg, modifier = Modifier.size(13.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = friend.name,
            color = TextSoft,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    showSearchIcon: Boolean,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = TextMain, fontSize = 14.sp),
        cursorBrush = SolidColor(TextMain),
        modifier = modifier.fillMaxWidth().height(46.dp),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(FieldBg)
                    .border(1.dp, Line, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSearchIcon) {
                    Icon(Icons.Outlined.Search, null, tint = TextMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = TextMuted, fontSize = 14.sp)
                    }
                    inner()
                }
            }
        }
    )
}
