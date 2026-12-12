package de.du.tobigoatai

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
                        val imageUrl = ServerApi.baseUrl.trimEnd('/') +
                            "/api/users/" +
                            java.net.URLEncoder.encode(targetUserId, "UTF-8") +
                            "/photo"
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

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (message.isNotBlank()) {
            Text(message, Modifier.padding(16.dp))
        }

        profile?.let { data ->
            val user = data.optJSONObject("user")
            val videos = data.optJSONArray("likedVideos")
            val songs = data.optJSONArray("likedSongs")

            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                OutlinedButton(
                    onClick = {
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
                    },
                    enabled = !blockBusy,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) { Text(if (blockBusy) "Bitte warten..." else if (blockedDone) "Entsperren" else "Person sperren") }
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
                        dismissButton = { TextButton(enabled = !blockBusy, onClick = { showBlockConfirm = false }) { Text("Abbrechen") } }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        photoBitmap?.let { bitmap ->
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = tr("Profilbild"),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } ?: Icon(
                            Icons.Default.Person,
                            contentDescription = tr("Kein Profilbild"),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Box(Modifier.weight(1f)) {
                        FriendRequestButton(
                            viewModel = viewModel,
                            userId = targetUserId
                        )
                    }
                }

                Text(
                    user?.optString("displayName") ?: "Profil",
                    modifier = Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.titleLarge
                )

                val counts = data.optJSONObject("counts")
                fun countText(key: String): String {
                    val value = counts?.opt(key)
                    return if (value is Number) value.toString() else "—"
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileNumber(countText("friends"), tr("Freund*innen"))
                    ProfileNumber(countText("likes"), "Likes")
                    ProfileNumber(countText("playlists"), "Playlists")
                }

                if (!data.optBoolean("contentAccess", false)) {
                    Text(
                        text = data.optString("message")
                            .takeUnless { it.isBlank() || it == "null" }
                            ?: "Diese Inhalte sind privat.",
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                val bio = user?.optString("bio").orEmpty()
                if (bio.isNotBlank()) {
                    Text(
                        bio,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                var pubTab by remember(targetUserId) { mutableStateOf(0) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 8.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Videos", tr("Musik"), "Playlists").forEachIndexed { index, label ->
                        Box(modifier = Modifier.weight(1f)) {
                            PublicTabButton(
                                label = label,
                                selected = pubTab == index,
                                onClick = { pubTab = index }
                            )
                        }
                    }
                }

                when (pubTab) {
                    0 -> {
                        if (videos == null || videos.length() == 0) {
                            Text(
                                tr("Keine sichtbaren Videos."),
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        } else {
                            val rowCount = (videos.length() + 2) / 3
                            for (r in 0 until rowCount) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                                ) {
                                    for (c in 0 until 3) {
                                        val idx = r * 3 + c
                                        val item = if (idx < videos.length()) videos.optJSONObject(idx) else null
                                        if (item == null) {
                                            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                                        } else {
                                            val videoId = item.optString("id")
                                            val title = "Video"
                                            val thumbnail = ""
                                            AsyncImage(
                                                model = thumbnail.ifBlank {
                                                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                                },
                                                contentDescription = title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(150.dp)
                                                    .clickable {
                                                        if (videoId.isNotBlank()) {
                                                            ProfilePlaylistState.open(
                                                                (0 until videos.length()).mapNotNull { i -> videos.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() } },
                                                                videoId
                                                            )
                                                        }
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (songs == null || songs.length() == 0) {
                            Text(
                                tr("Keine sichtbaren Songs."),
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        } else {
                            for (i in 0 until songs.length()) {
                                val item = songs.optJSONObject(i) ?: continue
                                val title = item.optString("title").ifBlank { "Song" }
                                val artist = item.optString("artist")
                                val thumbnail = item.optString("thumbnail")
                                val videoId = item.optString("youtubeVideoId")
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = videoId.isNotBlank()) {
                                            ProfilePlaylistState.open(
                                                (0 until songs.length()).mapNotNull { i -> songs.optJSONObject(i)?.optString("youtubeVideoId")?.takeIf { it.isNotBlank() } },
                                                videoId
                                            )
                                        }
                                        .padding(vertical = 6.dp)
                                ) {
                                    com.tobigoatai.ui.music.VinylCover(
                                        model = thumbnail,
                                        modifier = Modifier.padding(end = 10.dp)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            title,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        if (artist.isNotBlank()) {
                                            Text(
                                                artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                                            )
                                        }
                                    }
                                    if (videoId.isNotBlank()) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Play",
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val playlists = data.optJSONArray("playlists")
                        if (playlists == null || playlists.length() == 0) {
                            Text(
                                tr("Keine sichtbaren Playlists."),
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        } else {
                            for (i in 0 until playlists.length()) {
                                val item = playlists.optJSONObject(i) ?: continue
                                val name = item.optString("name").ifBlank {
                                    item.optString("title").ifBlank { "Playlist" }
                                }
                                val songArr = item.optJSONArray("songs")
                                val songs = buildList {
                                    if (songArr != null) for (j in 0 until songArr.length()) {
                                        val so = songArr.optJSONObject(j) ?: continue
                                        add(
                                            com.tobigoatai.ui.music.SavedSong(
                                                id = so.optString("id").ifBlank { so.optString("youtubeVideoId") },
                                                title = so.optString("title").ifBlank { "Song" },
                                                artist = so.optString("artist"),
                                                thumbnail = so.optString("thumbnail").ifBlank { null },
                                                audioUrl = so.optString("audioUrl").ifBlank { null },
                                                downloadUrl = so.optString("downloadUrl").ifBlank { null },
                                                source = so.optString("source").ifBlank { null },
                                                youtubeVideoId = so.optString("youtubeVideoId").ifBlank { null }
                                            )
                                        )
                                    }
                                }
                                Text(
                                    name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { PlaylistViewerState.open(name, songs) }
                                        .padding(vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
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
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        profile?.optString("displayName")?.ifBlank { "Profil" } ?: "Profil",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.clickable(enabled = profile != null && !loading) {
                            draft = profile?.optString("displayName").orEmpty()
                            editor = "displayName"
                        }
                    )
                    val handle = profile?.optJSONArray("handles")?.optString(0).orEmpty()
                    if (handle.isNotBlank()) Text("@$handle")
                }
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
                        Icon(Icons.Default.Settings, contentDescription = tr("Einstellungen"))
                    }
                    if (updateAvail) {
                        Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp)
                            .size(10.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileNumber("—", tr("Freund*innen"))
                    ProfileNumber((liked.size + music.likedSongs.size).toString(), "Likes")
                    ProfileNumber(music.playlists.size.toString(), "Playlists")
                }
                Box(
                    Modifier.padding(start = 12.dp).size(80.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(enabled = userId.isNotEmpty()) {
                            picker.launch(arrayOf("image/*"))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    photoBitmap?.let { bitmap ->
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = tr("Profilfoto"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: Icon(Icons.Default.Person, "Profilfoto auswählen", Modifier.size(44.dp))
                }
            }
            TextButton(onClick = { showPublicProfile = true }) {
                Text(tr("Öffentliches Profil ansehen"))
            }

            Text(
                profile?.optString("bio")?.ifBlank { "Biografie hinzufügen" }
                    ?: "Biografie hinzufügen",
                modifier = Modifier.fillMaxWidth().clickable(
                    enabled = profile != null && !loading
                ) {
                    draft = profile?.optString("bio").orEmpty()
                    editor = "bio"
                }
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        }
        TabRow(selectedTabIndex = tab) {
            val icons = listOf(
                Icons.Default.VideoLibrary,
                Icons.Default.MusicNote,
                Icons.Default.QueueMusic
            )
            val labels = listOf(tr("Gelikte Videos"), tr("Gelikte Songs"), "Playlists")
            labels.forEachIndexed { index, label ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    icon = { Icon(icons[index], label) },
                    text = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> LikedVideosProfileScreen(viewModel)
                1 -> com.tobigoatai.ui.music.LibraryTab(music, musicViewModel)
                2 -> com.tobigoatai.ui.music.PlaylistsTab(music, musicViewModel)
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
