package de.du.tobigoatai

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val PBg: androidx.compose.ui.graphics.Color get() = lc(0xFF0B0B10)
private val PTextMain: androidx.compose.ui.graphics.Color get() = lc(0xFFF4F4F8)
private val PTextMuted: androidx.compose.ui.graphics.Color get() = lc(0xFF9A9AA8)
private val PLine: androidx.compose.ui.graphics.Color get() = lc(0xFF262633)
private val PButtonBg: androidx.compose.ui.graphics.Color get() = lc(0xFF22222C)
private val PTitleBar: androidx.compose.ui.graphics.Color get() = lc(0xB80B0B10)

enum class PublicProfileTab(val label: String, val icon: ImageVector) {
    Videos("Videos", Icons.Outlined.VideoLibrary),
    Music("Musik", Icons.Outlined.MusicNote),
    Playlists("Playlists", Icons.Outlined.LibraryMusic)
}

data class PublicProfileItem(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String
)

@Composable
fun PublicProfileScreenClean(
    name: String,
    handle: String,
    bio: String,
    avatar: ImageBitmap?,
    friends: Int?,
    likes: Int,
    playlists: Int,
    selectedTab: PublicProfileTab,
    onTabSelected: (PublicProfileTab) -> Unit,
    items: List<PublicProfileItem>,
    friendButton: @Composable () -> Unit,
    blockLabel: String,
    onBlockClick: () -> Unit,
    onItemClick: (PublicProfileItem) -> Unit,
    onItemMenuClick: (PublicProfileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier.fillMaxSize().background(PBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (avatar != null) {
                    Image(
                        bitmap = avatar,
                        contentDescription = "Profilbild",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(96.dp).clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier.size(96.dp).clip(CircleShape).background(PButtonBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Person, null, tint = PTextMuted, modifier = Modifier.size(48.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(name, color = PTextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (handle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(handle, color = PTextMuted, fontSize = 14.sp)
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                PublicStat(friends?.toString() ?: "–", "Freund*innen", Modifier.weight(1f))
                PublicStat(likes.toString(), "Likes", Modifier.weight(1f))
                PublicStat(playlists.toString(), "Playlists", Modifier.weight(1f))
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { friendButton() }
                    Button(
                        onClick = onBlockClick,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PButtonBg, contentColor = PTextMain)
                    ) {
                        Text(blockLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (bio.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = bio,
                        color = lc(0xFFD0D0DA),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    PublicProfileTab.values().forEach { tab ->
                        PublicTabItem(
                            tab = tab,
                            selected = tab == selectedTab,
                            onClick = { onTabSelected(tab) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(PLine))
                Spacer(Modifier.height(4.dp))
            }
        }

        items(items, key = { it.id }) { item ->
            PublicItemTile(
                item = item,
                onClick = { onItemClick(item) },
                onMenuClick = { onItemMenuClick(item) }
            )
        }
    }
}

@Composable
private fun PublicStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = PTextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = PTextMuted, fontSize = 13.sp)
    }
}

@Composable
private fun PublicTabItem(
    tab: PublicProfileTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (selected) fg() else PTextMuted
    Column(
        modifier = modifier.heightIn(min = 60.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(10.dp))
        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(5.dp))
        Text(tab.label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.fillMaxWidth().height(2.dp)
                .background(if (selected) fg() else Color.Transparent)
        )
    }
}

@Composable
fun PublicItemTile(
    item: PublicProfileItem,
    onClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(12.dp)).background(PButtonBg)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(PTitleBar).padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = item.title,
                color = fg(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.artist.isNotBlank()) {
                Text(
                    text = item.artist,
                    color = lc(0xFFC8C8D2),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onMenuClick,
            modifier = Modifier.align(Alignment.TopEnd).size(40.dp)
        ) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = "Mehr zu ${item.title}",
                tint = fg(),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
