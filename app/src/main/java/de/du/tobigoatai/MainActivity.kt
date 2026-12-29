package de.du.tobigoatai
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.launch
import android.content.Intent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.tobigoatai.ui.music.MusicScreen
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    override fun onStart() {
        super.onStart()
        UsageTracker.enterForeground()
    }

    override fun onStop() {
        UsageTracker.leaveForeground()
        super.onStop()
    }



    private fun handleChatIntent(intent: Intent?) {
        val peer = intent?.getStringExtra("chatPeerId").orEmpty()
        if (peer.isNotBlank()) PendingChat.peerId.value = peer
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleChatIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.BLACK
        super.onCreate(savedInstanceState); CrashLog.showPrevious(this); CrashLog.install(this)
        UsageTracker.init(applicationContext)

        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        handleChatIntent(intent)
        com.google.firebase.messaging.FirebaseMessaging.getInstance().token
            .addOnCompleteListener { task ->
                if (task.isSuccessful && task.result != null) {
                    PushTokens.report(applicationContext, task.result!!)
                }
            }
        lifecycleScope.launch {
            ServerApi.authChanges.collect { token ->
                if (!token.isNullOrBlank()) {
                    MessageSyncer.start(applicationContext)
                    com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful && task.result != null) {
                                PushTokens.report(applicationContext, task.result!!)
                            }
                        }
                } else {
                    MessageSyncer.stop()
                }
            }
        }

        setContent {
            val viewModel: ChatViewModel = viewModel()
            val state by viewModel.state.collectAsState()

            AppLang.code = state.language
            val themeCtx = androidx.compose.ui.platform.LocalContext.current
            val themeVersion = ThemeStore.version
            val appShapes = androidx.compose.material3.Shapes(
                extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                medium = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
            )
            val dark = darkColorScheme(
                primary = androidx.compose.ui.graphics.Color.White,
                onPrimary = androidx.compose.ui.graphics.Color.Black,
                secondary = androidx.compose.ui.graphics.Color(0xFFB0B0B0),
                onSecondary = androidx.compose.ui.graphics.Color.Black,
                background = androidx.compose.ui.graphics.Color.Black,
                onBackground = androidx.compose.ui.graphics.Color.White,
                surface = androidx.compose.ui.graphics.Color(0xFF111111),
                onSurface = androidx.compose.ui.graphics.Color.White,
                surfaceVariant = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
                onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB0B0B0),
                outline = androidx.compose.ui.graphics.Color(0xFF555555)
            )
            val light = lightColorScheme(
                primary = androidx.compose.ui.graphics.Color.Black,
                onPrimary = androidx.compose.ui.graphics.Color.White,
                secondary = androidx.compose.ui.graphics.Color(0xFF555555),
                onSecondary = androidx.compose.ui.graphics.Color.White,
                background = androidx.compose.ui.graphics.Color.White,
                onBackground = androidx.compose.ui.graphics.Color.Black,
                surface = androidx.compose.ui.graphics.Color(0xFFF5F5F5),
                onSurface = androidx.compose.ui.graphics.Color.Black,
                surfaceVariant = androidx.compose.ui.graphics.Color(0xFFEDEDED),
                onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF555555),
                outline = androidx.compose.ui.graphics.Color(0xFF8A8A8A)
            )
            UiMode.light = !state.darkMode
            if (state.darkMode) {
                MaterialTheme(colorScheme = androidx.compose.runtime.remember(themeVersion) { ThemeStore.scheme(themeCtx, true) }, shapes = appShapes) {
                    TobiGOATaiApp(viewModel)
                }
            } else {
                MaterialTheme(colorScheme = androidx.compose.runtime.remember(themeVersion) { ThemeStore.scheme(themeCtx, false) }, shapes = appShapes) {
                    TobiGOATaiApp(viewModel)
                }
            }
        }
    }
}

@Composable
fun TobiGOATaiApp(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()

    if (!state.isLoggedIn) {
        LoginScreen(viewModel)
        return
    }

    if (state.showSettings) {
        SettingsScreen(viewModel)
        return
    }

    MainNav(viewModel)
    UpdateCheckHost()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()

    var mode by remember { mutableStateOf(0) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(tr("TobiGOATai")) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { mode = 0; localError = null },
                    modifier = Modifier.weight(1f),
                    colors = if (mode == 0) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) { Text(tr("Anmelden")) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { mode = 1; localError = null },
                    modifier = Modifier.weight(1f),
                    colors = if (mode == 1) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) { Text(tr("Registrieren")) }
            }

            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(tr("Benutzername")) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(tr("Passwort")) },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            if (mode == 1) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text(tr("Passwort wiederholen")) },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (mode == 0) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = state.rememberLogin,
                        onCheckedChange = viewModel::setRememberLogin
                    )
                    Text(tr("Anmeldedaten speichern"))
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    localError = null
                    if (mode == 0) {
                        viewModel.login(username, password, state.rememberLogin)
                    } else {
                        if (password != confirm) {
                            localError = "Die Passwörter stimmen nicht überein."
                        } else {
                            viewModel.register(username, password, state.rememberLogin)
                        }
                    }
                },
                enabled = username.isNotBlank() && password.isNotBlank() && !state.isLoading &&
                    (mode == 0 || confirm.isNotBlank()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (mode == 0) tr("Anmelden") else tr("Konto erstellen"))
            }

            Spacer(Modifier.height(8.dp))

            TextButton(
                onClick = {
                    mode = if (mode == 0) 1 else 0
                    localError = null
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (mode == 0) tr("Noch kein Konto? Jetzt registrieren")
                    else tr("Schon ein Konto? Anmelden")
                )
            }

            localError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
            }

            if (state.isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Verbinde …"))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTabs(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("TobiGOATai")) },
                actions = {
                    IconButton(onClick = viewModel::openSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = tr("Einstellungen"))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.setTab("AI") },
                    modifier = Modifier.weight(1f),
                    colors = if (state.selectedTab == "AI") {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) {
                    Text(tr("Zeit"))
                }

                Button(
                    onClick = { viewModel.setTab("MUSIC") },
                    modifier = Modifier.weight(1f),
                    colors = if (state.selectedTab == "MUSIC") {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) {
                    Text(tr("Musik"))
                }
            }

            if (state.selectedTab == "AI") {
                ChatScreen(viewModel)
            } else {
                MusicScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    BackHandler { viewModel.closeSettings() }
    var showFeedback by remember { mutableStateOf(false) }
    var showRequest by remember { mutableStateOf(false) }
    val pToken = state.authToken.orEmpty()
    val pScope = androidx.compose.runtime.rememberCoroutineScope()
    var pProfile by remember(pToken) { mutableStateOf<org.json.JSONObject?>(null) }
    var pBitmap by remember(pToken) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var pEdit by remember { mutableStateOf(false) }
    var pDraft by remember { mutableStateOf("") }
    var pBusy by remember { mutableStateOf(false) }
    var pMsg by remember { mutableStateOf("") }
    LaunchedEffect(pToken) {
        if (pToken.isBlank()) return@LaunchedEffect
        try {
            pProfile = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ServerApi.getProfile(pToken) }
        } catch (_: Exception) {}
        try {
            val u = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ProfilePhotoApi.load(pToken) }
            if (u != null) pBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ProfilePhotoApi.loadBitmap(pToken, u) }
        } catch (_: Exception) {}
    }
    if (pEdit) {
        val allowedAt = pProfile?.optString("displayNameChangeAllowedAt").orEmpty()
        val remaining = if (allowedAt.isBlank()) 0L else runCatching {
            java.time.Instant.parse(allowedAt).toEpochMilli() - System.currentTimeMillis()
        }.getOrDefault(0L).coerceAtLeast(0L)
        val hours = (remaining + 3599999L) / 3600000L
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { if (!pBusy) pEdit = false },
            title = { Text(tr("Anzeigename ändern")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (remaining > 0) Text(tr("Wieder änderbar in ${hours / 24} Tagen und ${hours % 24} Stunden."))
                    OutlinedTextField(
                        value = pDraft,
                        onValueChange = { v -> if (v.codePointCount(0, v.length) <= 30) pDraft = v },
                        enabled = !pBusy && remaining == 0L,
                        singleLine = true,
                        label = { Text(tr("Anzeigename")) },
                        supportingText = { Text(tr("${pDraft.codePointCount(0, pDraft.length)}/30")) }
                    )
                    if (pMsg.isNotBlank()) Text(pMsg)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !pBusy && remaining == 0L && pDraft.isNotBlank(),
                    onClick = {
                        pScope.launch {
                            pBusy = true
                            try {
                                pProfile = saveProfileFields(pToken, org.json.JSONObject().put("displayName", pDraft.trim()))
                                pEdit = false
                            } catch (e: Exception) {
                                pMsg = e.message.orEmpty()
                            } finally {
                                pBusy = false
                            }
                        }
                    }
                ) { Text(tr("Speichern")) }
            },
            dismissButton = { TextButton(enabled = !pBusy, onClick = { pEdit = false }) { Text(tr("Abbrechen")) } }
        )
    }

    NewSettingsScreen(
        userName = pProfile?.optString("displayName")?.ifBlank { null } ?: state.username,
        userHandle = "@" + (pProfile?.optJSONArray("handles")?.optString(0)?.ifBlank { null } ?: state.username),
        userPhoto = pBitmap?.asImageBitmap(),
        onEditProfile = { pDraft = pProfile?.optString("displayName").orEmpty(); pMsg = ""; pEdit = true },
        language = state.language,
        darkMode = state.darkMode,
        onBack = { viewModel.closeSettings() },
        onLanguageChange = { viewModel.setLanguage(it) },
        onDarkModeChange = { viewModel.setDarkMode(it) },
        onFeedback = { showFeedback = true },
        onLogout = { viewModel.logout() }
    )

    if (showFeedback) {
        FeedbackDialog(
            type = FeedbackType.FEEDBACK,
            username = state.username,
            onDismiss = { showFeedback = false }
        )
    }
    if (showRequest) {
        FeedbackDialog(
            type = FeedbackType.REQUEST,
            username = state.username,
            onDismiss = { showRequest = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    var showUserSearch by remember { mutableStateOf(false) }
    var userQuery by remember { mutableStateOf("") }
    var userResults by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var openUserId by remember { mutableStateOf("") }

    if (openUserId.isNotBlank()) {
        return PublicProfileScreen(viewModel, openUserId)
    }

    LaunchedEffect(userQuery, state.authToken) {
        val q = userQuery.trim()
        val token = state.authToken.orEmpty()
        if (q.isBlank() || token.isBlank()) {
            userResults = emptyList()
            return@LaunchedEffect
        }
        try {
            userResults = withContext(Dispatchers.IO) {
                val url = URL("https://bullion-crested-five.ngrok-free.dev/api/people/search?q=" + URLEncoder.encode(q, "UTF-8"))
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.setRequestProperty("Authorization", "Bearer $token")
                val text = conn.inputStream.bufferedReader().readText()
                val arr = JSONObject(text).optJSONArray("users")
                val out = mutableListOf<Pair<String, String>>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        out.add(item.optString("id") to item.optString("displayName"))
                    }
                }
                out
            }
        } catch (e: Exception) {
            userResults = emptyList()
        }
    }
    var startSeconds by remember { mutableFloatStateOf(0f) }
    var endSeconds by remember { mutableFloatStateOf(10f) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.attachTextFile(
                it,
                it.lastPathSegment ?: "datei"
            )
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let(viewModel::attachVideo)
    }

    val chatBackground = try {
        Color(android.graphics.Color.parseColor(state.chatBgColor))
    } catch (e: Exception) {
        Color.White
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent)
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(onClick = {
                filePicker.launch(arrayOf("text/*", "application/pdf"))
            }) {
                Text(tr("Datei"))
            }

            Spacer(Modifier.width(8.dp))

            Button(onClick = {
                videoPicker.launch(arrayOf("video/*"))
            }) {
                Text(tr("Video"))
            }
            Spacer(Modifier.weight(1f))

        }

        if (showUserSearch) {
            Dialog(onDismissRequest = { showUserSearch = false }) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(tr("Nutzer suchen"), style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = userQuery,
                            onValueChange = { userQuery = it },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            singleLine = true
                        )
                        if (userResults.isEmpty()) {
                            Text(tr("Keine Nutzer gefunden."), modifier = Modifier.padding(top = 8.dp))
                        } else {
                            for (user in userResults) {
                                TextButton(onClick = {
                                    openUserId = user.first
                                    showUserSearch = false
                                }) {
                                    Text(user.second)
                                }
                            }
                        }
                    }
                }
            }
        }
        state.attachedFileName?.let {
            AssistChip(
                onClick = viewModel::clearAttachment,
                label = { Text(tr("Anhang:") + " $it ✕") }
            )
        }

        state.error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        if (state.videoFrames.isNotEmpty()) {
            Text(
                tr("Video-Frames: ${state.videoFrames.size}"),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            Button(
                onClick = {
                    viewModel.analyzeVideo(
                        "Beschreibe, was auf den extrahierten Bildern wahrscheinlich passiert."
                    )
                },
                enabled = !state.isLoading
            ) {
                Text(tr("Video analysieren"))
            }

            Spacer(Modifier.height(8.dp))

            Text((if (AppLang.code == "en") "Trim: ${startSeconds.toInt()} s to ${endSeconds.toInt()} s" else "Zuschnitt: ${startSeconds.toInt()} s bis ${endSeconds.toInt()} s"))

            Slider(
                value = startSeconds,
                onValueChange = { startSeconds = it },
                valueRange = 0f..60f
            )

            Slider(
                value = endSeconds,
                onValueChange = { endSeconds = it },
                valueRange = 0f..60f
            )

            Button(
                onClick = {
                    viewModel.trimVideo(
                        startMs = (startSeconds * 1000).toLong(),
                        endMs = (endSeconds * 1000).toLong()
                    )
                },
                enabled = !state.isExporting
            ) {
                Text(tr("Zuschnitt exportieren"))
            }
        }

        state.exportedVideoPath?.let {
            Text(
                tr("Exportiert: $it"),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.messages) { message ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (message.isUser) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Text(
                        message.text,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (state.isLoading || state.isExporting) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            if (state.isExporting) {
                                "Video wird exportiert …"
                            } else {
                                "TobiGOATai denkt nach …"
                            }
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = state.input,
                onValueChange = viewModel::updateInput,
                modifier = Modifier.weight(1f),
                placeholder = { Text(tr("Frage stellen …")) },
                enabled = !state.isLoading
            )

            Spacer(Modifier.width(8.dp))

            Button(
                onClick = viewModel::send,
                enabled = !state.isLoading
            ) {
                Text(tr("Senden"))
            }
        }
    }
}
