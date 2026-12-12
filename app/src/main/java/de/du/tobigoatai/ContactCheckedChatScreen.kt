package de.du.tobigoatai

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun ContactCheckedChatScreen(
    viewModel: ChatViewModel,
    peerId: String,
    name: String,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val token = state.authToken.orEmpty()
    val context = LocalContext.current.applicationContext

    val ownerId = remember(token) {
        try {
            val payload = token.split(".").getOrNull(1).orEmpty()
            val bytes = Base64.decode(
                payload,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            JSONObject(String(bytes, Charsets.UTF_8)).optString("id")
        } catch (_: Exception) {
            ""
        }
    }

    key(ownerId, peerId) {
        val scope = rememberCoroutineScope()
        var busy by remember { mutableStateOf(true) }
        var approved by remember { mutableStateOf(false) }
        var candidate by remember {
            mutableStateOf<ContactDeviceKeys?>(null)
        }
        var ownFingerprint by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var retry by remember { mutableIntStateOf(0) }

        LaunchedEffect(ownerId, peerId, token, retry) {
            busy = true
            approved = false
            candidate = null
            message = ""

            try {
                check(ownerId.isNotBlank()) {
                    tr("Bitte erneut anmelden.")
                }

                val result = withContext(Dispatchers.IO) {
                    ChatKeyDirectory.register(context, ownerId, token)
                    val current = ContactKeyStore.fetch(context, token, peerId)
                    val previous = ContactKeyStore.pinned(
                        context, ownerId, peerId
                    )
                    if (previous != null) {
                        ContactKeyStore.requireSame(previous, current)
                    }
                    Triple(
                        current,
                        previous != null,
                        ContactKeyStore.ownFingerprint(context, ownerId)
                    )
                }

                candidate = result.first
                approved = result.second
                ownFingerprint = result.third
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                message = error.message ?: tr("Kontaktschlüsselprüfung fehlgeschlagen.")
            } finally {
                busy = false
            }
        }

        if (approved) {
            LocalPrivateChatScreen(
                viewModel = viewModel,
                peerId = peerId,
                name = name,
                onBack = onBack
            )
        } else {
            BackHandler(onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    tr("Kontaktschlüssel:") + " $name",
                    style = MaterialTheme.typography.titleLarge
                )

                if (busy) {
                    CircularProgressIndicator()
                    Text(tr("Geräteschlüssel werden geprüft …"))
                }

                if (message.isNotBlank()) {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                val keys = candidate
                if (keys != null) {
                    Text(
                        tr("Erster Kontakt auf diesem Gerät. Vergleicht die Fingerabdrücke über einen anderen vertrauenswürdigen Kanal. Merken allein ist keine Identitätsprüfung.")
                    )

                    SelectionContainer {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(tr("Dein Fingerabdruck:"))
                            Text(ownFingerprint.chunked(8).joinToString(" "))
                            Text(tr("Fingerabdruck von") + " $name:")
                            Text(keys.fingerprint.chunked(8).joinToString(" "))
                        }
                    }

                    Text(
                        tr("Dein Freund muss für dich denselben Fingerabdruck sehen wie deinen eigenen hier — und umgekehrt.")
                    )

                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        ContactKeyStore.remember(
                                            context, ownerId, keys
                                        )
                                    }
                                    approved = true
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    message = error.message
                                        ?: tr("Schlüssel konnten nicht gemerkt werden.")
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    ) {
                        Text(tr("Diese Kontaktschlüssel merken"))
                    }
                }

        if (message.contains("Kontaktschlüssel haben sich geändert")) {
            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                ContactKeyStore.reset(context, ownerId, peerId)
                            }
                        } finally {
                            retry++
                        }
                    }
                }
            ) {
                Text(tr("Lokale Schlüssel zurücksetzen und neu prüfen"))
            }
        }

                if (!busy && candidate == null) {
                    Button(onClick = { retry++ }) {
                        Text(tr("Erneut prüfen"))
                    }
                }

                TextButton(onClick = onBack) {
                    Text(tr("Zurück"))
                }
            }
        }
    }
}
