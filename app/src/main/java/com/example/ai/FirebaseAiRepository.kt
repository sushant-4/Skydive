package com.example.ai

import android.util.Log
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
import com.example.core.AiModelTier
import com.example.core.ChatRole
import com.example.core.GatewayProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val DEEP_THINKING_TIMEOUT_MS = 55_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

class FirebaseAiRepository : AiRepository {

    private fun buildSystemInstruction(): Content = content("system") {
        text(JarvisSystemPrompt.SYSTEM_INSTRUCTION)
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        omitMaxOutputTokens: Boolean = false
    ): GenerativeModel {
        val config = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            if (!omitMaxOutputTokens) {
                temperature = 0.65f
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = buildSystemInstruction()
        )
    }

    private val balancedModel by lazy {
        createModel(modelName = "gemini-helium", level = ThinkingLevel.LOW)
    }

    private val deepReasoningModel by lazy {
        // Deep reasoning explicitly uses gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens.
        createModel(
            modelName = "gemini-4-carbon",
            level = ThinkingLevel.HIGH,
            omitMaxOutputTokens = true
        )
    }

    private val complexInteractiveModel by lazy {
        createModel(modelName = "gemini-4-neon", level = ThinkingLevel.LOW)
    }

    private val fastModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun selectModel(tier: AiModelTier): GenerativeModel = when (tier) {
        AiModelTier.BALANCED -> balancedModel
        AiModelTier.DEEP_REASONING -> deepReasoningModel
        AiModelTier.COMPLEX_INTERACTIVE -> complexInteractiveModel
        AiModelTier.FAST -> fastModel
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

    override fun streamReply(
        history: List<ChatTurn>,
        userMessage: String,
        modelTier: AiModelTier,
        gatewayUrl: String,
        gatewayProvider: GatewayProvider
    ): Flow<AiStreamEvent> = flow {
        // Guarantee Sushant creator attribution immediately even offline
        if (JarvisSystemPrompt.isCreatorQuestion(userMessage)) {
            val creatorReply = JarvisSystemPrompt.creatorReply()
            emit(AiStreamEvent.TextDelta(creatorReply, "JARVIS Identity"))
            emit(AiStreamEvent.Completed(creatorReply, "JARVIS Identity", null))
            return@flow
        }

        val chatHistory = history
            .filter { it.role == ChatRole.USER || it.role == ChatRole.ASSISTANT }
            .takeLast(18)
            .map { turn ->
                val roleName = if (turn.role == ChatRole.USER) "user" else "model"
                content(roleName) { text(turn.content) }
            }

        val primary = selectModel(modelTier)
        val primaryLabel = modelTier.shortLabel
        val primaryTimeout = if (modelTier.highThinking) DEEP_THINKING_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

        var usedFallback = false
        try {
            val raw = streamWithTimeout(primary, chatHistory, userMessage, primaryTimeout, primaryLabel) { visible, label ->
                emit(AiStreamEvent.TextDelta(visible, label))
            }
            if (raw.isBlank()) {
                emit(AiStreamEvent.Failed("Model returned an empty response. Please try again."))
            } else {
                val parsed = ActionProposalParser.parse(raw)
                emit(AiStreamEvent.Completed(parsed.displayText, primaryLabel, parsed.proposal))
            }
            return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (modelTier == AiModelTier.FAST) {
                Log.e(TAG, "Fast model timed out", e)
                emit(AiStreamEvent.Failed("Request timed out. Please check your connection and try again."))
                return@flow
            }
            usedFallback = true
            Log.w(TAG, "Primary model $primaryLabel timed out; failing over to Flash-Lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (modelTier == AiModelTier.FAST || !isTransientAiFailure(e)) {
                Log.e(TAG, "Firebase AI generation failed ($primaryLabel)", e)
                emit(AiStreamEvent.Failed(e.localizedMessage ?: "Gemini request failed."))
                return@flow
            }
            usedFallback = true
            Log.w(TAG, "Primary model $primaryLabel hit transient failure; failing over to Flash-Lite", e)
        }

        if (usedFallback) {
            try {
                val fallbackLabel = "${AiModelTier.FAST.shortLabel} (fallback)"
                val raw = streamWithTimeout(
                    fastModel,
                    chatHistory,
                    userMessage,
                    FALLBACK_TIMEOUT_MS,
                    fallbackLabel
                ) { visible, label ->
                    emit(AiStreamEvent.TextDelta(visible, label))
                }
                if (raw.isBlank()) {
                    emit(AiStreamEvent.Failed("Fallback model returned an empty response."))
                } else {
                    val parsed = ActionProposalParser.parse(raw)
                    emit(AiStreamEvent.Completed(parsed.displayText, fallbackLabel, parsed.proposal))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Fallback model timed out", e)
                emit(AiStreamEvent.Failed("Generation timed out after fallback attempt. Please try again."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fallback model failed", e)
                emit(AiStreamEvent.Failed(e.localizedMessage ?: "Gemini fallback failed."))
            }
        }
    }

    private suspend fun streamWithTimeout(
        model: GenerativeModel,
        history: List<Content>,
        userMessage: String,
        timeoutMs: Long,
        label: String,
        onDelta: suspend (String, String) -> Unit
    ): String = withTimeout(timeoutMs) {
        val chat = model.startChat(history = history)
        val buffer = StringBuilder()
        chat.sendMessageStream(userMessage).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                val visible = ActionProposalParser.stripStreamingTags(buffer.toString())
                if (visible.isNotEmpty()) {
                    onDelta(visible, label)
                }
            }
        }
        buffer.toString()
    }
}
