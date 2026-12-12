package de.du.tobigoatai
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

                val photoUrl = data.optString("photoUrl")
                if (photoUrl.isNotBlank()) {
                    photoBitmap = withContext(Dispatchers.IO) {
                        ProfilePhotoApi.loadBitmap(token, photoUrl)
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
                            contentDescription = "Profilbild",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: Icon(
                        Icons.Default.Person,
                        contentDescription = "Kein Profilbild",
                        modifier = Modifier.size(48.dp)
                    )
                }

                Text(
                    user?.optString("displayName") ?: "Profil",
                    modifier = Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.titleLarge
                )

                val bio = user?.optString("bio").orEmpty()
                if (bio.isNotBlank()) {
                    Text(
                        bio,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Text(
                    "Gelikte Videos",
                    modifier = Modifier.padding(top = 20.dp),
                    style = MaterialTheme.typography.titleMedium
                )

                if (videos == null || videos.length() == 0) {
                    Text("Keine sichtbaren Videos.")
                } else {
                    for (i in 0 until videos.length()) {
                        val item = videos.optJSONObject(i) ?: continue
                        val videoId = item.optString("id")
                        val title = item.optString("title").ifBlank { "Video" }
                        val thumbnail = item.optString("thumbnail")

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clickable {
                                    if (videoId.isNotBlank()) {
                                        com.tobigoatai.ui.music.YouTubePlayerBridge
                                            .requestedVideoId.value = videoId
                                        viewModel.setTab("MUSIC")
                                    }
                                }
                        ) {
                            AsyncImage(
                                model = thumbnail.ifBlank {
                                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                },
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = 120.dp, height = 68.dp)
                            )

                            Text(
                                title,
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .weight(1f)
                            )
                        }
                    }
                }

                Text(
                    "Gelikte Songs",
                    modifier = Modifier.padding(top = 20.dp),
                    style = MaterialTheme.typography.titleMedium
                )

                if (songs == null || songs.length() == 0) {
                    Text("Keine sichtbaren Songs.")
                } else {
                    for (i in 0 until songs.length()) {
                        val item = songs.optJSONObject(i) ?: continue
                        val title = item.optString("title").ifBlank { "Song" }
                        val artist = item.optString("artist")

                        Text(
                            if (artist.isNotBlank()) "$title — $artist" else title,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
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
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.Menu, contentDescription = "Einstellungen")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf(
                            "private" to "Privat / nur ich",
                            "friends" to "Freund*innen",
                            "public" to "Öffentlich / alle"
                        ).forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text("Gelikte Inhalte: " + label) },
                                leadingIcon = {
                                    RadioButton(
                                        selected = (profile?.optString("likesVisibility", "private") ?: "private") == value,
                                        onClick = null
                                    )
                                },
                                enabled = profile != null && !loading,
                                onClick = {
                                    menu = false
                                    save(JSONObject().put("likesVisibility", value))
                                }
                        )
                        }
                        DropdownMenuItem(
                            text = { Text("Weitere Einstellungen") },
                            onClick = {
                                menu = false
                                viewModel.openSettings()
                            }
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileNumber("—", "Freund*innen")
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
                            contentDescription = "Profilfoto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: Icon(Icons.Default.Person, "Profilfoto auswählen", Modifier.size(44.dp))
                }
            }
            TextButton(onClick = { showPublicProfile = true }) {
                Text("Öffentliches Profil ansehen")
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
            val labels = listOf("Gelikte Videos", "Gelikte Songs", "Playlists")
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
                        Text("Wieder änderbar in ${hours / 24} Tagen und ${hours % 24} Stunden.")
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
                ) { Text("Speichern") }
            },
            dismissButton = {
                TextButton(enabled = !loading, onClick = { editor = null }) {
                    Text("Abbrechen")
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
            Text("Noch keine Videos gelikt.")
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
                            com.tobigoatai.ui.music.YouTubePlayerBridge
                                .requestedVideoId.value = id
                            viewModel.setTab("MUSIC")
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
                            contentDescription = "Video-Optionen",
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
            title = { Text("Like entfernen?") },
            text = { Text("Das Video wird aus deinen gelikten Videos entfernt.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        LikedVideosStore.remove(id)
                        removeId = null
                    }
                ) {
                    Text("Entfernen")
                }
            },
            dismissButton = {
                TextButton(onClick = { removeId = null }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}
@Composable
fun AccountTab(viewModel: ChatViewModel) {
    ProfileScreen(viewModel)
}
