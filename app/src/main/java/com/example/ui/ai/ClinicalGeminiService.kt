package com.example.ui.ai

import android.util.Log
import com.example.BuildConfig
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiChatRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

data class AiStreamResult(
    val text: String,
    val modelUsed: String
)

/**
 * Firebase AI Logic inference service for RxSheet Clinical AI Chat.
 * Uses `gemini-4-hydrogen` (ThinkingLevel.LOW) with automatic split-timeout failover
 * to `gemini-3.5-flash-lite` (ThinkingLevel.MINIMAL) on transient availability errors.
 */
class ClinicalGeminiService {

    @Volatile
    private var cachedKey: String? = null

    @Volatile
    private var cachedModels: Pair<GenerativeModel, GenerativeModel>? = null

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.2f
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(systemInstructionText)
        }
    )

    private fun resolveModels(systemInstructionText: String): Pair<GenerativeModel, GenerativeModel> {
        val currentKey = cachedKey
        val currentModels = cachedModels
        if (currentKey == systemInstructionText && currentModels != null) {
            return currentModels
        }
        return synchronized(this) {
            val recheck = cachedModels
            if (cachedKey == systemInstructionText && recheck != null) {
                recheck
            } else {
                val primary = createModel(
                    modelName = PRIMARY_MODEL_NAME,
                    level = ThinkingLevel.LOW,
                    systemInstructionText = systemInstructionText
                )
                val fallback = createModel(
                    modelName = FALLBACK_MODEL_NAME,
                    level = ThinkingLevel.MINIMAL,
                    systemInstructionText = systemInstructionText
                )
                val pair = primary to fallback
                cachedKey = systemInstructionText
                cachedModels = pair
                pair
            }
        }
    }

    suspend fun streamReply(
        historyMessages: List<AiChatMessage>,
        userMessage: String,
        systemInstructionText: String,
        onAttemptStart: (modelLabel: String) -> Unit,
        onTextDelta: (accumulatedText: String) -> Unit
    ): AiStreamResult {
        val (primaryModel, fallbackModel) = resolveModels(systemInstructionText)
        val wireHistory = buildSanitizedHistory(historyMessages)

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                executeStreamAttempt(
                    model = primaryModel,
                    modelLabel = PRIMARY_MODEL_LABEL,
                    wireHistory = wireHistory,
                    userMessage = userMessage,
                    onAttemptStart = onAttemptStart,
                    onTextDelta = onTextDelta
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to fallback", e)
            runFallbackAttempt(
                fallbackModel = fallbackModel,
                wireHistory = wireHistory,
                userMessage = userMessage,
                onAttemptStart = onAttemptStart,
                onTextDelta = onTextDelta
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient availability error; failing over to fallback", e)
            runFallbackAttempt(
                fallbackModel = fallbackModel,
                wireHistory = wireHistory,
                userMessage = userMessage,
                onAttemptStart = onAttemptStart,
                onTextDelta = onTextDelta
            )
        }
    }

    private suspend fun runFallbackAttempt(
        fallbackModel: GenerativeModel,
        wireHistory: List<Content>,
        userMessage: String,
        onAttemptStart: (modelLabel: String) -> Unit,
        onTextDelta: (accumulatedText: String) -> Unit
    ): AiStreamResult = withTimeout(FALLBACK_TIMEOUT_MS) {
        executeStreamAttempt(
            model = fallbackModel,
            modelLabel = FALLBACK_MODEL_LABEL,
            wireHistory = wireHistory,
            userMessage = userMessage,
            onAttemptStart = onAttemptStart,
            onTextDelta = onTextDelta
        )
    }

    private suspend fun executeStreamAttempt(
        model: GenerativeModel,
        modelLabel: String,
        wireHistory: List<Content>,
        userMessage: String,
        onAttemptStart: (modelLabel: String) -> Unit,
        onTextDelta: (accumulatedText: String) -> Unit
    ): AiStreamResult {
        onAttemptStart(modelLabel)
        val chat = model.startChat(history = wireHistory)
        val accumulated = StringBuilder()
        chat.sendMessageStream(userMessage).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                onTextDelta(accumulated.toString())
            }
        }
        val finalText = accumulated.toString().trim()
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Completed stream via $modelLabel (${finalText.length} chars)")
        }
        return AiStreamResult(text = finalText, modelUsed = modelLabel)
    }

    private fun buildSanitizedHistory(messages: List<AiChatMessage>): List<Content> {
        val clean = messages
            .filter { !it.isError && it.content.isNotBlank() }
            .takeLast(MAX_HISTORY_MESSAGES)

        // Ensure strict alternating user/model history starting with user.
        val normalized = mutableListOf<AiChatMessage>()
        for (msg in clean) {
            if (normalized.isEmpty() && msg.role != AiChatRole.USER) continue
            val last = normalized.lastOrNull()
            if (last != null && last.role == msg.role) {
                normalized[normalized.lastIndex] = last.copy(
                    content = "${last.content}\n\n${msg.content}"
                )
            } else {
                normalized.add(msg)
            }
        }
        // History passed to startChat() before sendMessageStream(userMessage) must end on model turn.
        if (normalized.lastOrNull()?.role == AiChatRole.USER) {
            normalized.removeAt(normalized.lastIndex)
        }
        return normalized.map { msg ->
            content(role = msg.role.wireValue) { text(msg.content) }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    companion object {
        private const val TAG = "ClinicalGeminiService"
        private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        const val PRIMARY_MODEL_LABEL = "Gemini 4 Hydrogen"
        const val FALLBACK_MODEL_LABEL = "Gemini 3.5 Flash-Lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_HISTORY_MESSAGES = 12

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
