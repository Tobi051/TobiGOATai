package de.du.tobigoatai

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

data class VideoFrameUi(
    val path: String,
    val timeSeconds: Double
)

data class UiState(
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val attachedFileName: String? = null,
    val attachedText: String? = null,
    val videoFrames: List<VideoFrameUi> = emptyList(),
    val isExporting: Boolean = false,
    val exportedVideoPath: String? = null,
    val isLoggedIn: Boolean = false,
    val authToken: String? = null,
    val username: String = "",
    val selectedTab: String = "AI",
    val showSettings: Boolean = false,
    val language: String = "de",
    val darkMode: Boolean = true,
    val chatBgColor: String = "#FFFFFF",
    val rememberLogin: Boolean = false,
    val offlineMode: Boolean = false
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(
        "tobigoatai",
        Application.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(
        UiState(
            language = prefs.getString("language", "de") ?: "de",
            darkMode = prefs.getBoolean("darkMode", true),
            chatBgColor = prefs.getString("chatBgColor", "#FFFFFF") ?: "#FFFFFF",
            rememberLogin = prefs.getBoolean("rememberLogin", false)
        )
    )

    val state: StateFlow<UiState> = _state

    private var selectedVideoUri: Uri? = null

    init {
        val savedUser = prefs.getString("username", "") ?: ""
        val savedPass = prefs.getString("password", "") ?: ""
        val savedToken = prefs.getString("authToken", null)
        val remember = prefs.getBoolean("rememberLogin", false)

        if (remember && savedUser.isNotBlank() && savedPass.isNotBlank()) {
            if (savedToken.isNullOrBlank()) {
                login(savedUser, savedPass, remember = true)
            } else {
                ServerApi.authToken = savedToken

                _state.value = _state.value.copy(
                    isLoggedIn = true,
                    authToken = savedToken,
                    username = savedUser,
                    rememberLogin = true,
                    offlineMode = true,
                    error = null
                )

                trySilentLogin(savedUser, savedPass)
            }
        }
    }

    private fun trySilentLogin(
        username: String,
        password: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val token = ServerApi.login(username, password)

                prefs.edit()
                    .putString("authToken", token)
                    .apply()

                ServerApi.authToken = token

                LikedVideosStore.init(getApplication<Application>())

                try {
                    LikedVideosStore.syncFromServer(token)
                } catch (_: Throwable) {
                }

                _state.value = _state.value.copy(
                    isLoggedIn = true,
                    authToken = token,
                    username = username,
                    offlineMode = false,
                    error = null
                )
            } catch (_: Throwable) {
                _state.value = _state.value.copy(
                    isLoggedIn = true,
                    offlineMode = true,
                    error = "Offline angemeldet. Server ist derzeit nicht erreichbar."
                )
            }
        }
    }

    fun login(
        username: String,
        password: String,
        remember: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isLoading = true,
                error = null
            )

            try {
                val token = ServerApi.login(username, password)

                ServerApi.authToken = token

                prefs.edit()
                    .putString("authToken", token)
                    .apply()

                if (remember) {
                    prefs.edit()
                        .putString("username", username)
                        .putString("password", password)
                        .putBoolean("rememberLogin", true)
                        .apply()
                }

                LikedVideosStore.init(getApplication<Application>())

                try {
                    LikedVideosStore.syncFromServer(token)
                } catch (_: Throwable) {
                }

                _state.value = _state.value.copy(
                    isLoggedIn = true,
                    authToken = token,
                    username = username,
                    isLoading = false,
                    rememberLogin = remember,
                    offlineMode = false,
                    error = null
                )
            } catch (t: Throwable) {
                val savedUser = prefs.getString("username", "") ?: ""
                val savedPass = prefs.getString("password", "") ?: ""
                val savedToken = prefs.getString("authToken", null)
                val remember = prefs.getBoolean("rememberLogin", false)

                val canUseOfflineLogin =
                    remember &&
                    savedToken.isNullOrBlank().not() &&
                    username == savedUser &&
                    password == savedPass

                if (canUseOfflineLogin) {
                    ServerApi.authToken = savedToken

                    _state.value = _state.value.copy(
                        isLoggedIn = true,
                        authToken = savedToken,
                        username = savedUser,
                        isLoading = false,
                        rememberLogin = true,
                        offlineMode = true,
                        error = "Offline angemeldet. Server ist derzeit nicht erreichbar."
                    )
                } else {
                    val apiCode = (t as? ServerApi.ApiException)?.code
                    val msg = t.message.orEmpty()
                    val notFound = apiCode == 404 ||
                        msg.contains("nicht gefunden", true) ||
                        msg.contains("existiert nicht", true) ||
                        msg.contains("not found", true) ||
                        msg.contains("unbekannt", true)
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = if (notFound) {
                            "Für diesen Benutzernamen existiert noch kein Konto. Bitte registriere dich zuerst."
                        } else {
                            "Login fehlgeschlagen: $msg"
                        }
                    )
                }
            }
        }
    }

    fun register(
        username: String,
        password: String,
        remember: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isLoading = true,
                error = null
            )

            try {
                val token = ServerApi.register(username, password)

                ServerApi.authToken = token

                prefs.edit()
                    .putString("authToken", token)
                    .apply()

                if (remember) {
                    prefs.edit()
                        .putString("username", username)
                        .putString("password", password)
                        .putBoolean("rememberLogin", true)
                        .apply()
                }

                LikedVideosStore.init(getApplication<Application>())

                try {
                    LikedVideosStore.syncFromServer(token)
                } catch (_: Throwable) {
                }

                _state.value = _state.value.copy(
                    isLoggedIn = true,
                    authToken = token,
                    username = username,
                    isLoading = false,
                    rememberLogin = remember,
                    offlineMode = false,
                    error = null
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = "Registrierung fehlgeschlagen: ${t.message}"
                )
            }
        }
    }

    fun logout() {
        ServerApi.authToken = null
        LikedVideosStore.clearSession()

        prefs.edit()
            .remove("authToken")
            .apply()

        if (!_state.value.rememberLogin) {
            prefs.edit()
                .remove("username")
                .remove("password")
                .putBoolean("rememberLogin", false)
                .apply()
        }

        _state.value = _state.value.copy(
            isLoggedIn = false,
            authToken = null,
            username = "",
            messages = emptyList(),
            input = "",
            showSettings = false,
            selectedTab = "AI",
            offlineMode = false
        )
    }

    fun setTab(tab: String) {
        _state.value = _state.value.copy(selectedTab = tab)
    }

    fun openSettings() {
        _state.value = _state.value.copy(showSettings = true)
    }

    fun closeSettings() {
        _state.value = _state.value.copy(showSettings = false)
    }

    fun setLanguage(language: String) {
        prefs.edit().putString("language", language).apply()
        _state.value = _state.value.copy(language = language)
    }

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean("darkMode", enabled).apply()
        _state.value = _state.value.copy(darkMode = enabled)
    }

    fun setChatBgColor(color: String) {
        prefs.edit().putString("chatBgColor", color).apply()
        _state.value = _state.value.copy(chatBgColor = color)
    }

    fun setRememberLogin(enabled: Boolean) {
        _state.value = _state.value.copy(rememberLogin = enabled)
    }

    fun updateInput(value: String) {
        _state.value = _state.value.copy(input = value)
    }

    fun attachTextFile(uri: Uri, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()

                val text = if (fileName.endsWith(".pdf", ignoreCase = true)) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        PDDocument.load(stream).use { document ->
                            PDFTextStripper().getText(document)
                        }
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()
                        ?.use { it.readText() }
                }

                _state.value = _state.value.copy(
                    attachedFileName = fileName,
                    attachedText = text?.take(120_000)
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    error = tr("Datei konnte nicht gelesen werden:") + " ${t.message}"
                )
            }
        }
    }

    fun clearAttachment() {
        _state.value = _state.value.copy(
            attachedFileName = null,
            attachedText = null
        )
    }

    fun attachVideo(uri: Uri) {
        selectedVideoUri = uri

        viewModelScope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isLoading = true,
                error = null
            )

            try {
                val context = getApplication<Application>()

                val frames = VideoFrameExtractor.extractFrames(
                    context = context,
                    videoUri = uri,
                    frameCount = 6,
                    maxSide = 896
                )

                _state.value = _state.value.copy(
                    isLoading = false,
                    videoFrames = frames.map {
                        VideoFrameUi(it.file.absolutePath, it.timeSeconds)
                    }
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = tr("Video konnte nicht gelesen werden:") + " ${t.message}"
                )
            }
        }
    }

    fun analyzeVideo(question: String) {
        val current = _state.value
        val frames = current.videoFrames

        if (frames.isEmpty() || !current.isLoggedIn || current.isLoading) return

        val prompt = buildString {
            appendLine("Ich habe aus einem Video ${frames.size} Bilder extrahiert.")
            appendLine("Die Bilder stammen von diesen Zeitpunkten:")

            frames.forEachIndexed { index, frame ->
                appendLine(
                    "Bild ${index + 1}: ${"%.1f".format(frame.timeSeconds)} Sekunden"
                )
            }

            appendLine()
            appendLine("Aufgabe: $question")
            appendLine()
            append("Antworte präzise auf Basis der Bildfolge.")
        }

        _state.value = current.copy(
            isLoading = true,
            messages = current.messages + ChatMessage(question, true)
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val answer = ServerApi.chat(current.authToken!!, prompt)

                _state.value = _state.value.copy(
                    isLoading = false,
                    messages = _state.value.messages + ChatMessage(answer, false)
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = "Video-Analyse fehlgeschlagen: ${t.message}"
                )
            }
        }
    }

    fun trimVideo(startMs: Long, endMs: Long) {
        val context = getApplication<Application>()
        val uri = selectedVideoUri ?: return

        _state.value = _state.value.copy(
            isExporting = true,
            error = null
        )

        VideoTrimmer.trim(
            context = context,
            inputUri = uri,
            startMs = startMs,
            endMs = endMs,
            onSuccess = { file ->
                _state.value = _state.value.copy(
                    isExporting = false,
                    exportedVideoPath = file.absolutePath
                )
            },
            onError = { message ->
                _state.value = _state.value.copy(
                    isExporting = false,
                    error = message
                )
            }
        )
    }

        fun send() {
        val current = _state.value
        val question = current.input.trim()

        if (question.isEmpty() || current.isLoading) return

        _state.value = current.copy(
            input = "",
            isLoading = true,
            messages = current.messages + ChatMessage(question, true)
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val web = de.du.tobigoatai.WebSearch.search(question)

                val answer = if (web.answer.isNotBlank()) {
                    buildString {
                        appendLine(web.answer)
                        appendLine()
                        appendLine("Quelle: ${web.sourceName}")
                    }
                } else {
                    "Keine Antwort gefunden. Formuliere die Frage bitte anders."
                }

                _state.value = _state.value.copy(
                    isLoading = false,
                    error = null,
                    messages = _state.value.messages + ChatMessage(answer, false)
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = "Google-Suche fehlgeschlagen: ${t.message}"
                )
            }
        }
    }
}
