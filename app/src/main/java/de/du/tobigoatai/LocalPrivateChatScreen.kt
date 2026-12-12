package de.du.tobigoatai

import android.util.Base64
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LocalPrivateChatScreen(
    viewModel: ChatViewModel,
    peerId: String,
    name: String,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val token = state.authToken.orEmpty()

    val ownerId = remember(token) {
        try {
            val payload = token.split(".").getOrNull(1).orEmpty()
            val decoded = Base64.decode(
                payload,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            JSONObject(String(decoded, Charsets.UTF_8)).optString("id")
        } catch (_: Exception) {
            ""
        }
    }

    if (ownerId.isBlank()) {
        Text(tr("Lokaler Chat nicht verfügbar. Bitte erneut anmelden."))
        androidx.activity.compose.BackHandler(onBack = onBack)
        return
    }

    key(ownerId, peerId) {
        LocalPrivateChatContent(
            ownerId = ownerId,
            authToken = token,
            peerId = peerId,
            name = name,
            onBack = onBack
        )
    }
}

@Composable
private fun LocalPrivateChatContent(
    ownerId: String,
    authToken: String,
    peerId: String,
    name: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()

    var messages by remember {
        mutableStateOf(emptyList<PrivateChatMessage>())
    }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var notice by remember {
        mutableStateOf("Nur lokal: Die Übertragung ist noch nicht angeschlossen.")
    }
    var clearDraftSignal by remember { mutableIntStateOf(0) }

    fun toDisplay(rows: List<StoredChatMessage>): List<PrivateChatMessage> {
        val timeFormat = SimpleDateFormat("HH:mm", Locale.GERMAN)
        val dayFormat = SimpleDateFormat("dd.MM.yyyy", Locale.GERMAN)
        var lastDay: String? = null
        return rows.filter { !it.text.startsWith(ChatBackgroundSync.PREFIX) }.map { row ->
            val date = Date(row.createdAt)
            val day = dayFormat.format(date)
            val showDay = day != lastDay
            lastDay = day
            PrivateChatMessage(
                id = row.id,
                text = row.text,
                isMine = row.isMine,
                timeLabel = timeFormat.format(date),
                dayLabel = if (showDay) day else ""
            )
        }
    }

    LaunchedEffect(ownerId, peerId) {
        loading = true
        try {
            try {
                withContext(Dispatchers.IO) {
                    ChatKeyDirectory.register(context, ownerId, authToken)
                }
                notice = "Geräteschlüssel registriert. Nachrichtenübertragung noch nicht angeschlossen."
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                notice = error.message ?: "Schlüsselregistrierung nicht möglich. Nur lokaler Chat."
            }
            val rows = withContext(Dispatchers.IO) {
                ChatIdentityStore.loadOrCreate(context, ownerId)
                LocalChatStore(context, ownerId).use { store ->
                    store.loadLatest(peerId)
                }
            }
            messages = toDisplay(rows)

            withContext(Dispatchers.IO) {
                LocalChatStore(context, ownerId).use { store ->
                    store.clearUnread(peerId)
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            notice = "Lokaler Verlauf konnte nicht geladen werden."
        } finally {
            loading = false
        }
    }


    LaunchedEffect(ownerId, peerId, authToken) {
        while (isActive) {
            try {
                val syncResult = withContext(Dispatchers.IO) {
                    ChatTransport.sync(context, ownerId, peerId, authToken, activePeerId = peerId)
                }
                val rows = withContext(Dispatchers.IO) {
                    LocalChatStore(context, ownerId).use { store ->
                        store.loadLatest(peerId)
                    }
                }
                messages = toDisplay(rows)
                if ((syncResult.received ?: 0) > 0) {
                    notice = "${syncResult.received} neue Nachricht(en) empfangen."
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Hintergrund-Sync fehlgeschlagen; nächster Versuch folgt.
            }
            delay(3000L)
        }
    }

    PrivateChatScreen(
        name = name,
        peerId = peerId,
        photoUrl = ServerApi.baseUrl.trimEnd('/') + "/api/users/" + peerId + "/photo",
        token = authToken,
        messages = messages,
        onBack = onBack,
        onBackgroundSync = { bg ->
            scope.launch(Dispatchers.IO) {
                LocalChatStore(context, ownerId).use { it.queueOutgoing(peerId, ChatBackgroundSync.encode(bg)) }
                try {
                    ChatTransport.sync(context, ownerId, peerId, authToken, activePeerId = peerId)
                } catch (_: Exception) {
                }
            }
        },
        sending = busy || loading,
        loading = loading,
        clearDraftSignal = clearDraftSignal,
        errorMessage = notice,
        onSend = { text ->
            if (!busy && !loading) {
                busy = true
                scope.launch {
                    try {
                        var syncResult: ChatSyncResult? = null
                        var syncError: String? = null

                        withContext(Dispatchers.IO) {
                            LocalChatStore(context, ownerId).use { store ->
                                store.queueOutgoing(peerId, text)
                            }

                            try {
                                syncResult = ChatTransport.sync(
                                    context,
                                    ownerId,
                                    peerId,
                                    authToken,
                                    activePeerId = peerId
                                )
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                syncError = error.message
                                    ?: "Nachrichtenversand fehlgeschlagen."
                            }
                        }

                        clearDraftSignal++
                        notice = when {
                            syncError != null -> "Versand fehlgeschlagen: $syncError"
                            syncResult?.sent ?: 0 > 0 -> "Gesendet (${syncResult?.sent})."
                            else -> "Lokal gespeichert. Keine Nachricht zum Versenden."
                        }

                        try {
                            val rows = withContext(Dispatchers.IO) {
                                LocalChatStore(context, ownerId).use { store ->
                                    store.loadLatest(peerId)
                                }
                            }
                            messages = toDisplay(rows)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            notice = "Gespeichert, aber Anzeige konnte nicht aktualisiert werden. Chat erneut öffnen."
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        notice = "Nicht gespeichert. Dein Entwurf bleibt erhalten."
                    } finally {
                        busy = false
                    }
                }
            }
        }
    )
}
