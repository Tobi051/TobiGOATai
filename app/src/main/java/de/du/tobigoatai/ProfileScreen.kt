package de.du.tobigoatai
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.style.TextAlign

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
private suspend fun saveProfileFields(token: String, fields: JSONObject): JSONObject =
    withContext(Dispatchers.IO) {
        val conn = URL(ServerApi.baseUrl + "/api/profile").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "PATCH"
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(fields.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (code !in 200..299) error(result.optString("error", "Serverfehler HTTP $code"))
            result.optJSONObject("user") ?: result
        } finally {
            conn.disconnect()
        }
    }
@Composable
fun PublicProfileScreen(viewModel: ChatViewModel, targetUserId: String) {
    val state by viewModel.state.collectAsState()
    val token = state.authToken.orEmpty()
    var profile by remember(targetUserId) { mutableStateOf<JSONObject?>(null) }
    var loading by remember(targetUserId) { mutableStateOf(false) }
    var message by remember(targetUserId) { mutableStateOf("") }
    var photoBitmap by remember(targetUserId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    val scope = rememberCoroutineScope()
    var showBlockConfirm by remember(targetUserId) { mutableStateOf(false) }
    var blockBusy by remember(targetUserId) { mutableStateOf(false) }
    var blockedDone by remember(targetUserId) { mutableStateOf(false) }
    var pubTab by remember(targetUserId) { mutableStateOf(PublicProfileTab.Videos) }

    LaunchedEffect(token, targetUserId) {
        profile = null
        photoBitmap = null
        message = ""
        if (token.isBlank() || targetUserId.isBlank()) {
            message = "Profil kann nicht geladen werden."
            return@LaunchedEffect
        }
        loading = true
        scope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    ServerApi.getPublicProfile(token, targetUserId)
                }
                profile = data
                blockedDone = data.optJSONObject("user")?.optBoolean("isBlocked", false) == true
                val photoUrl = data.optString("photoUrl")
                if (photoUrl.isNotBlank() && photoUrl != "null") {
                    photoBitmap = withContext(Dispatchers.IO) {
                        val imageUrl = ServerApi.baseUrl.trimEnd('/') + "/api/users/" +
                            java.net.URLEncoder.encode(targetUserId, "UTF-8") + "/photo"
                        val connection = URL(imageUrl).openConnection() as HttpURLConnection
                        try {
                            connection.instanceFollowRedirects = false
                            connection.connectTimeout = 15000
                            connection.readTimeout = 60000
                            connection.setRequestProperty("Authorization", "Bearer $token")
                            check(connection.responseCode == 200) {
                                "Profilbild konnte nicht geladen werden: HTTP ${connection.responseCode}"
                            }
                            connection.inputStream.use {
                                android.graphics.BitmapFactory.decodeStream(it)
                            } ?: error("Profilbild konnte nicht dekodiert werden.")
                        } finally {
                            connection.disconnect()
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Profil konnte nicht geladen werden."
            } finally {
                loading = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, Modifier.padding(16.dp))
        profile?.let { data ->
            val user = data.optJSONObject("user")
            val videos = data.optJSONArray("likedVideos")
            val songs = data.optJSONArray("likedSongs")
            val playlists = data.optJSONArray("playlists")
            val counts = data.optJSONObject("counts")
            fun countVal(key: String): Int? {
                val v = counts?.opt(key)
                return if (v is Number) v.toInt() else null
            }
            val items: List<PublicProfileItem> = when (pubTab) {
                PublicProfileTab.Videos -> (0 until (videos?.length() ?: 0)).mapNotNull { i ->
                    val o = videos?.optJSONObject(i) ?: return@mapNotNull null
                    val vid = o.optString("id")
                    PublicProfileItem("v$i", "Video", "", "https://i.ytimg.com/vi/$vid/hqdefault.jpg")
                }
                PublicProfileTab.Music -> (0 until (songs?.length() ?: 0)).mapNotNull { i ->
                    val o = songs?.optJSONObject(i) ?: return@mapNotNull null
                    PublicProfileItem("s$i", o.optString("title").ifBlank { "Song" }, o.optString("artist"), o.optString("thumbnail"))
                }
                PublicProfileTab.Playlists -> (0 until (playlists?.length() ?: 0)).mapNotNull { i ->
                    val o = playlists?.optJSONObject(i) ?: return@mapNotNull null
                    val nm = o.optString("name").ifBlank { o.optString("title").ifBlank { "Playlist" } }
                    val thumb = o.optJSONArray("songs")?.optJSONObject(0)?.optString("thumbnail").orEmpty()
                    PublicProfileItem("p$i", nm, "", thumb)
                }
            }
            val handle = user?.optJSONArray("handles")?.optString(0).orEmpty()
            PublicProfileScreenClean(
                name = user?.optString("displayName") ?: "Profil",
                handle = if (handle.isBlank()) "" else "@$handle",
                bio = user?.optString("bio").orEmpty(),
                avatar = photoBitmap?.asImageBitmap(),
                friends = countVal("friends"),
                likes = countVal("likes") ?: 0,
                playlists = countVal("playlists") ?: 0,
                selectedTab = pubTab,
                onTabSelected = { pubTab = it },
                items = items,
                friendButton = { FriendRequestButton(viewModel = viewModel, userId = targetUserId) },
                blockLabel = if (blockBusy) "Bitte warten..." else if (blockedDone) "Entsperren" else "Person sperren",
                onBlockClick = {
                    if (!blockBusy) {
                        if (blockedDone) {
                            blockBusy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { ServerApi.unblockUser(token, targetUserId) }
                                    blockedDone = false
                                    message = "Person entsperrt."
                                } catch (e: Exception) {
                                    message = e.message ?: "Entsperren fehlgeschlagen."
                                } finally {
                                    blockBusy = false
                                }
                            }
                        } else {
                            showBlockConfirm = true
                        }
                    }
                },
                onItemClick = { item ->
                    val idx = item.id.drop(1).toIntOrNull()
                    if (idx != null) {
                        when (item.id.firstOrNull()) {
                            'v' -> {
                                val vid = videos?.optJSONObject(idx)?.optString("id").orEmpty()
                                if (vid.isNotBlank()) {
                                    ProfilePlaylistState.open(
                                        (0 until (videos?.length() ?: 0)).mapNotNull { i ->
                                            videos?.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
                                        }, vid
                                    )
                                }
                            }
                            's' -> {
                                val vid = songs?.optJSONObject(idx)?.optString("youtubeVideoId").orEmpty()
                                if (vid.isNotBlank()) {
                                    ProfilePlaylistState.open(
                                        (0 until (songs?.length() ?: 0)).mapNotNull { i ->
                                            songs?.optJSONObject(i)?.optString("youtubeVideoId")?.takeIf { it.isNotBlank() }
                                        }, vid
                                    )
                                }
                            }
                            'p' -> {
                                val o = playlists?.optJSONObject(idx)
                                if (o != null) {
                                    val nm = o.optString("name").ifBlank { o.optString("title").ifBlank { "Playlist" } }
                                    val sa = o.optJSONArray("songs")
                                    val list = buildList {
                                        if (sa != null) for (j in 0 until sa.length()) {
                                            val so = sa.optJSONObject(j) ?: continue
                                            add(com.tobigoatai.ui.music.SavedSong(
                                                id = so.optString("id").ifBlank { so.optString("youtubeVideoId") },
                                                title = so.optString("title").ifBlank { "Song" },
                                                artist = so.optString("artist"),
                                                thumbnail = so.optString("thumbnail").ifBlank { null },
                                                audioUrl = so.optString("audioUrl").ifBlank { null },
                                                downloadUrl = so.optString("downloadUrl").ifBlank { null },
                                                source = so.optString("source").ifBlank { null },
                                                youtubeVideoId = so.optString("youtubeVideoId").ifBlank { null }
                                            ))
                                        }
                                    }
                                    PlaylistViewerState.open(nm, list)
                                }
                            }
                        }
                    }
                },
                onItemMenuClick = { }
            )
        }
    }

    if (showBlockConfirm) {
        AlertDialog(
            onDismissRequest = { if (!blockBusy) showBlockConfirm = false },
            title = { Text("Person sperren?") },
            text = { Text("Du siehst dann keine Inhalte dieser Person mehr und sie kann dir nicht mehr folgen.") },
            confirmButton = {
                TextButton(enabled = !blockBusy, onClick = {
                    blockBusy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { ServerApi.blockUser(token, targetUserId) }
                            blockedDone = true
                        } catch (e: Exception) {
                            message = e.message ?: "Sperren fehlgeschlagen."
                        } finally {
                            blockBusy = false
                            showBlockConfirm = false
                        }
                    }
                }) { Text("Sperren") }
            },
            dismissButton = {
                TextButton(enabled = !blockBusy, onClick = { showBlockConfirm = false }) { Text("Abbrechen") }
            }
        )
    }
}

@Composable
private fun ProfileNumber(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
@Composable
fun ProfileScreen(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    val token = state.authToken.orEmpty()
    val musicViewModel: com.tobigoatai.ui.music.MusicViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel()
    val music by musicViewModel.uiState.collectAsState()
    val liked by LikedVideosStore.likedIds
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val photoPrefs = remember { context.getSharedPreferences("profile_photos", 0) }
    var profile by remember(token) { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var photo by remember(token) { mutableStateOf<String?>(null) }
    var photoBitmap by remember(token) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var showPublicProfile by remember { mutableStateOf(false) }
    val userId = profile?.optString("id").orEmpty()
    if (showPublicProfile) {
        return PublicProfileScreen(viewModel, userId)
    }
    LaunchedEffect(token, userId) {
        photo = null
        if (token.isBlank() || userId.isBlank()) return@LaunchedEffect
        try {
            val loaded = withContext(Dispatchers.IO) {
                ProfilePhotoApi.load(token)
            }
            if (viewModel.state.value.authToken == token) {
                photo = loaded
                if (loaded != null) {
                    photoBitmap = withContext(Dispatchers.IO) {
                        ProfilePhotoApi.loadBitmap(token, loaded)
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (viewModel.state.value.authToken == token) {
                message = "Profilbild konnte nicht geladen werden: ${e.message}"
            }
        }
    }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && userId.isNotEmpty() && token.isNotBlank() && !loading) {
            val requestToken = token
            scope.launch {
                loading = true
                message = "Profilbild wird hochgeladen ..."
                try {
                    val uploaded = withContext(Dispatchers.IO) {
                        ProfilePhotoApi.upload(
                            context.applicationContext,
                            requestToken,
                            uri
                        )
                    }
                    if (viewModel.state.value.authToken == requestToken) {
                        photo = uploaded
                        photoBitmap = withContext(Dispatchers.IO) {
                            ProfilePhotoApi.loadBitmap(requestToken, uploaded)
                        }
                        message = "Profilbild auf dem Server gespeichert."
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (viewModel.state.value.authToken == requestToken) {
                        message = "Profilbild nicht bestaetigt: ${e.message}"
                    }
                } finally {
                    if (viewModel.state.value.authToken == requestToken) {
                        loading = false
                    }
                }
            }
        }
    }
    fun save(fields: JSONObject) {
        if (loading) return
        scope.launch {
            loading = true
            try {
                profile = saveProfileFields(token, fields)
                editor = null
                message = "Gespeichert"
            } catch (e: Exception) {
                message = "${e.javaClass.simpleName}: ${e.message.orEmpty()}"
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(token) {
        profile = null
        message = ""
        if (token.isBlank()) {
            message = "Bitte zuerst anmelden."
        } else {
            loading = true
            try {
                profile = withContext(Dispatchers.IO) { ServerApi.getProfile(token) }
            } catch (e: Exception) {
                message = "${e.javaClass.simpleName}: ${e.message.orEmpty()}"
            } finally {
                loading = false
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val updateCtx = LocalContext.current
            var updateAvail by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                try {
                    val l = UpdateChecker.fetchLatestThrottled(updateCtx)
                    updateAvail = l != null && UpdateChecker.isUpdateAvailable(updateCtx, l)
                } catch (_: Exception) {}
            }
            Box {
                IconButton(onClick = { viewModel.openSettings() }) {
                    Icon(Icons.Default.Settings, contentDescription = tr("Einstellungen"), tint = Color(0xFFF4F4F8))
                }
                if (updateAvail) {
                    Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp)
                        .size(10.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                }
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(96.dp).clip(CircleShape).background(Color(0xFF22222C))
                    .clickable(enabled = userId.isNotEmpty()) { picker.launch(arrayOf("image/*")) },
                contentAlignment = Alignment.Center
            ) {
                photoBitmap?.let { bitmap ->
                    Image(bitmap = bitmap.asImageBitmap(), contentDescription = tr("Profilfoto"),
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } ?: Icon(Icons.Default.Person, "Profilfoto auswählen", Modifier.size(44.dp), tint = Color(0xFF9A9AA8))
            }
            Text(
                profile?.optString("displayName")?.ifBlank { "Profil" } ?: "Profil",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF4F4F8),
                modifier = Modifier.padding(top = 12.dp).clickable(enabled = profile != null && !loading) {
                    draft = profile?.optString("displayName").orEmpty(); editor = "displayName"
                }
            )
            val handle = profile?.optJSONArray("handles")?.optString(0).orEmpty()
            if (handle.isNotBlank()) {
                Text("@$handle", style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF9A9AA8), modifier = Modifier.padding(top = 2.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatCell("—", tr("Freund*innen"), Modifier.weight(1f))
            StatCell((liked.size + music.likedSongs.size).toString(), "Likes", Modifier.weight(1f))
            StatCell(music.playlists.size.toString(), "Playlists", Modifier.weight(1f))
        }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)
                .height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF22222C))
                .clickable { showPublicProfile = true },
            contentAlignment = Alignment.Center
        ) {
            Text(tr("Öffentliches Profil ansehen"), color = Color(0xFFF4F4F8), fontWeight = FontWeight.SemiBold)
        }
        Text(
            profile?.optString("bio")?.ifBlank { "Biografie hinzufügen" } ?: "Biografie hinzufügen",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp)
                .clickable(enabled = profile != null && !loading) {
                    draft = profile?.optString("bio").orEmpty(); editor = "bio"
                },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFD0D0DA)
        )
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9A9AA8), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        val navIcons = listOf(Icons.Default.VideoLibrary, Icons.Default.MusicNote, Icons.Default.QueueMusic)
        val navLabels = listOf(tr("Gelikte Videos"), tr("Gelikte Songs"), "Playlists")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 20.dp)) {
            navLabels.forEachIndexed { index, label ->
                Column(Modifier.weight(1f).clickable { tab = index }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(navIcons[index], label,
                        tint = if (tab == index) Color(0xFFF4F4F8) else Color(0xFF9A9AA8),
                        modifier = Modifier.size(22.dp))
                    Text(label, style = MaterialTheme.typography.labelSmall,
                        color = if (tab == index) Color(0xFFF4F4F8) else Color(0xFF9A9AA8),
                        modifier = Modifier.padding(top = 5.dp), textAlign = TextAlign.Center)
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(2.dp)
                        .background(if (tab == index) Color(0xFFF4F4F8) else Color.Transparent))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF262633)))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            var showStats by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .zIndex(10f)
                    .padding(start = 16.dp, bottom = 16.dp)
                    .size(48.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0xFF262633))
                    .clickable { showStats = true },
                contentAlignment = Alignment.Center
            ) { Text("\uD83C\uDFA7") }
            if (showStats) {
                AlertDialog(
                    onDismissRequest = { showStats = false },
                    confirmButton = { TextButton(onClick = { showStats = false }) { Text(tr("Schließen")) } },
                    text = {
                        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                            com.tobigoatai.ui.music.ListeningStatsCards(musicViewModel)
                        }
                    }
                )
            }
            when (tab) {
                0 -> LikedVideosProfileScreen(viewModel)
                1 -> {
                    val errCtx = androidx.compose.ui.platform.LocalContext.current
                    androidx.compose.runtime.LaunchedEffect(music.error) {
                        music.error?.let { android.widget.Toast.makeText(errCtx, it, android.widget.Toast.LENGTH_LONG).show() }
                    }
                    val songRows = music.likedSongs.map { sg ->
                        ProfileSong(sg.id, sg.title, sg.artist, sg.thumbnail ?: "")
                    }
                    fun playSong(ps: ProfileSong) {
                        val idx = music.likedSongs.indexOfFirst { it.id == ps.id }
                        if (idx >= 0) {
                            musicViewModel.playPlaylistSongs(music.likedSongs, idx)
                        }
                    }
                    var shareSong by remember { mutableStateOf<ProfileSong?>(null) }
                    var shareStatus by remember { mutableStateOf<String?>(null) }
                    ShareStatusBanner(shareStatus) { shareStatus = null }
                    shareSong?.let { ps ->
                        ShareSongSheet(
                            titleSong = ps.title,
                            artistSong = ps.artist,
                            songId = ps.id,
                            songArt = ps.coverUrl,
                            token = token,
                            onDismiss = { shareSong = null },
                            onResult = { shareStatus = it }
                        )
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(1),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        profileSongRows(
                            songs = songRows,
                            onSongClick = { playSong(it) },
                            onPlayClick = { playSong(it) },
                            onShareClick = { shareSong = it },
                            onDownloadClick = { ps -> music.likedSongs.firstOrNull { it.id == ps.id }?.let { musicViewModel.downloadSaved(it) } },
                            downloadedIds = music.downloadedIds,
                            busyId = music.isDownloadingId,
                            onQueueNext = { ps -> music.likedSongs.firstOrNull { it.id == ps.id }?.let { musicViewModel.queueNextSaved(it) } },
                            onQueueEnd = { ps -> music.likedSongs.firstOrNull { it.id == ps.id }?.let { musicViewModel.queueEndSaved(it) } }
                        )
                    }
                }
                2 -> {
                    Column(Modifier.fillMaxSize()) {
                        if (false) {
                            var openVideoPlaylist by remember { mutableStateOf<String?>(null) }
                            val vEntries = VideoPlaylistStore.playlists.entries.toList()
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(vEntries, key = { it.key }) { e ->
                                    PublicItemTile(
                                        item = PublicProfileItem(
                                            "v" + e.key,
                                            e.key,
                                            "${e.value.size} Videos",
                                            e.value.firstOrNull()?.let { VideoPlaylistStore.thumbnail(it.videoId) } ?: ""
                                        ),
                                        onClick = { openVideoPlaylist = e.key },
                                        onMenuClick = { }
                                    )
                                }
                            }
                            openVideoPlaylist?.let { vpName ->
                                val vlist = VideoPlaylistStore.playlists[vpName] ?: emptyList()
                                androidx.compose.material3.AlertDialog(
                                    onDismissRequest = { openVideoPlaylist = null },
                                    confirmButton = {
                                        androidx.compose.material3.TextButton(onClick = { openVideoPlaylist = null }) {
                                            androidx.compose.material3.Text("Schließen")
                                        }
                                    },
                                    title = { androidx.compose.material3.Text(vpName) },
                                    text = {
                                        androidx.compose.foundation.lazy.LazyColumn {
                                            items(count = vlist.size) { idx ->
                                                val v = vlist[idx]
                                                androidx.compose.foundation.layout.Row(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    coil.compose.AsyncImage(
                                                        model = VideoPlaylistStore.thumbnail(v.videoId),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(56.dp)
                                                    )
                                                    androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
                                                    androidx.compose.material3.Text(
                                                        v.title.ifBlank { v.videoId },
                                                        maxLines = 2
                                                    )
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        } else {
                            val entries = music.playlists.entries.toList()
                            val dlSongs = music.downloadedSongs
                            val plItems = listOf(PlTile("dl", "Downloads", dlSongs.size.toString() + " Songs", dlSongs.firstOrNull()?.thumbnail ?: "")) +
                                entries.mapIndexed { i, e -> PlTile("p" + i, e.key, e.value.size.toString() + " Songs", e.value.firstOrNull()?.thumbnail ?: "") }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(plItems, key = { it.id }) { item ->
                                    MetrolistPlaylistTile(
                                        item = item,
                                        onClick = {
                                            val idx = item.id.drop(1).toIntOrNull()
                                            val e = idx?.let { entries.getOrNull(it) }
                                            if (item.id == "dl") PlaylistViewerState.open("Downloads", dlSongs) else if (e != null) PlaylistViewerState.open(e.key, e.value)
                                        },
                                        onMenuClick = { }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    editor?.let { field ->
        val bio = field == "bio"
        val limit = if (bio) 160 else 30
        val count = draft.codePointCount(0, draft.length)
        val allowedAt = profile?.optString("displayNameChangeAllowedAt").orEmpty()
        val remaining = if (bio || allowedAt.isBlank()) 0L else runCatching {
            java.time.Instant.parse(allowedAt).toEpochMilli() - System.currentTimeMillis()
        }.getOrDefault(0L).coerceAtLeast(0L)
        val hours = (remaining + 3599999L) / 3600000L
        AlertDialog(
            onDismissRequest = { if (!loading) editor = null },
            title = { Text(if (bio) "Biografie bearbeiten" else "Anzeigename ändern") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (remaining > 0) {
                        Text((if (AppLang.code == "en") "Can be changed again in ${hours / 24} days and ${hours % 24} hours." else "Wieder änderbar in ${hours / 24} Tagen und ${hours % 24} Stunden."))
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { value ->
                            if (value.codePointCount(0, value.length) <= limit) draft = value
                        },
                        enabled = !loading && remaining == 0L,
                        singleLine = !bio,
                        label = { Text(if (bio) "Über dich" else "Anzeigename") },
                        supportingText = { Text("$count/$limit") }
                    )
                    if (message.isNotBlank()) Text(message)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !loading && remaining == 0L && (bio || draft.isNotBlank()),
                    onClick = { save(JSONObject().put(field, if (bio) draft else draft.trim())) }
                ) { Text(tr("Speichern")) }
            },
            dismissButton = {
                TextButton(enabled = !loading, onClick = { editor = null }) {
                    Text(tr("Abbrechen"))
                }
            }
        )
    }
}
@Composable
fun LikedVideosProfileScreen(viewModel: ChatViewModel) {
    val liked by LikedVideosStore.likedIds
    val entries = liked.toList().reversed()
    var removeId by remember { mutableStateOf<String?>(null) }
    if (entries.isEmpty()) {
        Box(
            Modifier.fillMaxSize().padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(tr("Noch keine Videos gelikt."))
        }
    } else {
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(count = entries.size) { index ->
                val parts = entries[index].split("|")
                val id = parts.firstOrNull().orEmpty()
                val artist = parts.getOrNull(1)
                    ?.takeUnless { it.isBlank() || it == "synced" }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f)
                        .background(
                            androidx.compose.ui.graphics.Color(0xFF171717)
                        )
                        .clickable {
                            ProfilePlaylistState.open(
                                entries.mapNotNull { it.split("|").firstOrNull()?.takeIf { v -> v.isNotBlank() } },
                                id
                            )
                        }
                ) {
                    AsyncImage(
                        model = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                        contentDescription = artist ?: "Gespeichertes Video",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Color.Black
                                    .copy(alpha = 0.55f)
                            )
                            .padding(horizontal = 5.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = artist ?: "Video ansehen",
                            color = androidx.compose.ui.graphics.Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(30.dp)
                    )
                    IconButton(
                        onClick = { removeId = id },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = tr("Video-Optionen"),
                            tint = androidx.compose.ui.graphics.Color.White
                        )
                    }
                }
            }
        }
    }
    removeId?.let { id ->
        AlertDialog(
            onDismissRequest = { removeId = null },
            title = { Text(tr("Like entfernen?")) },
            text = { Text(tr("Das Video wird aus deinen gelikten Videos entfernt.")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        LikedVideosStore.remove(id)
                        removeId = null
                    }
                ) {
                    Text(tr("Entfernen"))
                }
            },
            dismissButton = {
                TextButton(onClick = { removeId = null }) {
                    Text(tr("Abbrechen"))
                }
            }
        )
    }
}
@Composable
fun AccountTab(viewModel: ChatViewModel) {
    ProfileScreen(viewModel)
}

@Composable
private fun PublicTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val base = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(base.copy(alpha = if (selected) 0.16f else 0.06f))
            .border(
                width = 1.dp,
                color = base.copy(alpha = if (selected) 0.45f else 0.18f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) base else base.copy(alpha = 0.75f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFFF4F4F8))
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFF9A9AA8), modifier = Modifier.padding(top = 2.dp))
    }
}
