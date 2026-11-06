package de.du.tobigoatai

import android.content.Context
import android.net.Uri
import com.google.common.util.concurrent.MoreExecutors
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object LlmEngine {

    private var context: Context? = null
    private var llm: LlmInference? = null
    private var session: LlmInferenceSession? = null

    val isReady: Boolean
        get() = llm != null

    fun init(appContext: Context) {
        context = appContext.applicationContext
    }

    fun loadFromUri(uri: Uri): String {
        val appContext = context ?: error("App-Kontext ist nicht initialisiert.")

        val modelFile = File(appContext.filesDir, "tobigoatai-model.litertlm")

        appContext.contentResolver.openInputStream(uri)?.use { input ->
            modelFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        val header = modelFile.inputStream().use { stream ->
            val bytes = ByteArray(16)
            val count = stream.read(bytes)
            bytes.take(count.coerceAtLeast(0)).joinToString(" ") {
                "%02X".format(it.toInt() and 255)
            }
        }
        try {
            load(modelFile.absolutePath)
        } catch (e: Exception) {
            error("Bytes: ${modelFile.length()}; Header: $header; Fehler: ${e.message}")
        }
        return uri.lastPathSegment ?: "Lokales Modell"
    }

    fun load(modelPath: String, contextWindowTokens: Int = 4096) {
        val appContext = context ?: error("App-Kontext ist nicht initialisiert.")

        close()

        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(modelPath)
            .setMaxTokens(contextWindowTokens)
            .setPreferredBackend(LlmInference.Backend.GPU)
            .build()

        llm = LlmInference.createFromOptions(appContext, options)
        recreateSession()
    }

    private fun recreateSession() {
        val currentLlm = llm ?: error("Kein Modell geladen.")

        val sessionOptions = LlmInferenceSession.LlmInferenceSessionOptions.builder()
            .setTemperature(0.7f)
            .setTopK(40)
            .setTopP(0.95f)
            .build()

        session = LlmInferenceSession.createFromOptions(currentLlm, sessionOptions)
    }

    suspend fun generate(prompt: String): String {
        val currentSession = session ?: error("Kein Modell geladen.")

        return suspendCancellableCoroutine { continuation ->
            try {
                currentSession.addQueryChunk(prompt)

                val future = currentSession.generateResponseAsync()

                future.addListener(
                    {
                        try {
                            continuation.resume(future.get())
                        } catch (t: Throwable) {
                            continuation.resumeWithException(t)
                        }
                    },
                    MoreExecutors.directExecutor()
                )
            } catch (t: Throwable) {
                continuation.resumeWithException(t)
            }
        }
    }

    fun resetConversation() {
        if (llm != null) {
            recreateSession()
        }
    }

    fun close() {
        session?.close()
        llm?.close()
        session = null
        llm = null
    }
}
