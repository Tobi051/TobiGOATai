package de.du.tobigoatai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val viewModel: ChatViewModel = viewModel()
            val state by viewModel.state.collectAsState()

            if (state.darkMode) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    TobiGOATaiApp(viewModel)
                }
            } else {
                MaterialTheme {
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("TobiGOATai – Login") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Benutzername") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Passwort") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = state.rememberLogin,
                    onCheckedChange = viewModel::setRememberLogin
                )
                Text("Anmeldedaten speichern")
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    viewModel.login(username, password, state.rememberLogin)
                },
                enabled = username.isNotBlank() && password.isNotBlank() && !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Einloggen")
            }

            Spacer(Modifier.height(8.dp))

            TextButton(
                onClick = {
                    viewModel.register(username, password, state.rememberLogin)
                },
                enabled = username.isNotBlank() && password.isNotBlank() && !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Neues Konto erstellen")
            }

            state.error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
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
                    Text("Verbinde …")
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
                title = { Text("TobiGOATai") },
                actions = {
                    IconButton(onClick = viewModel::openSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Einstellungen")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    Text("AI")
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
                    Text("Musik")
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einstellungen") },
                navigationIcon = {
                    IconButton(onClick = viewModel::closeSettings) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            val context = LocalContext.current
            val versionName = remember(context) {
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName
                }.getOrNull() ?: "1.1"
            }

            Text("TobiGOAT-v $versionName", style = MaterialTheme.typography.titleMedium)

            Text("Sprache", style = MaterialTheme.typography.titleMedium)

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.setLanguage("de") },
                    colors = if (state.language == "de") {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) {
                    Text("Deutsch")
                }

                Button(
                    onClick = { viewModel.setLanguage("en") },
                    colors = if (state.language == "en") {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) {
                    Text("English")
                }
            }

            Text("Dunkelmodus", style = MaterialTheme.typography.titleMedium)

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = state.darkMode,
                    onCheckedChange = viewModel::setDarkMode
                )
                Spacer(Modifier.width(12.dp))
                Text(if (state.darkMode) "An" else "Aus")
            }

            Text("Anstößige Videos filtern", style = MaterialTheme.typography.titleMedium)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = SafeSearchStore.enabled.value,
                    onCheckedChange = { SafeSearchStore.setEnabled(it) }
                )
                Spacer(Modifier.width(12.dp))
                Text(if (SafeSearchStore.enabled.value) "An" else "Aus")
            }

            Spacer(Modifier.height(20.dp))
            Text("Hintergrundfarbe AI-Chat", style = MaterialTheme.typography.titleMedium)

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "#FFFFFF" to "Weiß",
                    "#000000" to "Schwarz",
                    "#E3F2FD" to "Blau",
                    "#F3E5F5" to "Lila",
                    "#E8F5E9" to "Grün"
                ).forEach { (hex, label) ->
                    Button(
                        onClick = { viewModel.setChatBgColor(hex) },
                        colors = if (state.chatBgColor == hex) {
                            ButtonDefaults.buttonColors()
                        } else {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    ) {
                        Text(label)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = viewModel::logout,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Abmelden")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()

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
            .background(chatBackground)
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(onClick = {
                filePicker.launch(arrayOf("text/*", "application/pdf"))
            }) {
                Text("Datei")
            }

            Spacer(Modifier.width(8.dp))

            Button(onClick = {
                videoPicker.launch(arrayOf("video/*"))
            }) {
                Text("Video")
            }
        }

        state.attachedFileName?.let {
            AssistChip(
                onClick = viewModel::clearAttachment,
                label = { Text("Anhang: $it ✕") }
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
                "Video-Frames: ${state.videoFrames.size}",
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
                Text("Video analysieren")
            }

            Spacer(Modifier.height(8.dp))

            Text("Zuschnitt: ${startSeconds.toInt()} s bis ${endSeconds.toInt()} s")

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
                Text("Zuschnitt exportieren")
            }
        }

        state.exportedVideoPath?.let {
            Text(
                "Exportiert: $it",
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
                placeholder = { Text("Frage stellen …") },
                enabled = !state.isLoading
            )

            Spacer(Modifier.width(8.dp))

            Button(
                onClick = viewModel::send,
                enabled = !state.isLoading
            ) {
                Text("Senden")
            }
        }
    }
}
