package de.du.tobigoatai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                TobiGOATaiScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TobiGOATaiScreen(viewModel: ChatViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()

    if (!state.isLoggedIn) {
        LoginScreen(viewModel)
        return
    }

    ChatScreen(viewModel)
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

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { viewModel.login(username, password) },
                enabled = username.isNotBlank() && password.isNotBlank() && !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Einloggen")
            }

            Spacer(Modifier.height(8.dp))

            TextButton(
                onClick = { viewModel.register(username, password) },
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("TobiGOATai") },
                actions = {
                    IconButton(onClick = viewModel::logout) {
                        Icon(Icons.Filled.Settings, contentDescription = "Einstellungen")
                    }
                    TextButton(onClick = viewModel::logout) {
                        Text("Abmelden")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
}
