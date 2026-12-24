package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiEngineBase"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Provider-agnostic AI runner so alternate providers can be plugged in later
 * without changing ViewModels or UI screens.
 */
interface AiRunner {
    suspend fun generateJson(
        prompt: Content,
        schema: Schema,
        systemText: String,
        maxTokens: Int = 8192
    ): String

    suspend fun streamText(
        prompt: Content,
        systemText: String,
        onChunk: (String) -> Unit
    ): String

    suspend fun streamChat(
        history: List<Content>,
        userMessage: String,
        systemText: String,
        onChunk: (String) -> Unit
    ): String
}

object FirebaseGeminiRunner : AiRunner {

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        systemText: String,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemText) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemText) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun generateJson(
        prompt: Content,
        schema: Schema,
        systemText: String,
        maxTokens: Int
    ): String {
        val primary by lazy {
            createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, schema, systemText, maxTokens)
        }
        val fallback by lazy {
            createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema, systemText, maxTokens)
        }
        return runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            val result = buffer.toString()
            if (result.isBlank()) throw IllegalStateException("AI returned an empty response.")
            result
        }
    }

    override suspend fun streamText(
        prompt: Content,
        systemText: String,
        onChunk: (String) -> Unit
    ): String {
        val primary by lazy {
            createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemText)
        }
        val fallback by lazy {
            createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemText)
        }
        return runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            val result = buffer.toString()
            if (result.isBlank()) throw IllegalStateException("AI returned an empty response.")
            result
        }
    }

    override suspend fun streamChat(
        history: List<Content>,
        userMessage: String,
        systemText: String,
        onChunk: (String) -> Unit
    ): String {
        val primary by lazy {
            createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemText)
        }
        val fallback by lazy {
            createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemText)
        }
        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            val result = buffer.toString()
            if (result.isBlank()) throw IllegalStateException("AI returned an empty response.")
            result
        }
    }
}
