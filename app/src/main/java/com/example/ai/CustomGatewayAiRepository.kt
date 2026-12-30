package com.example.ai

import com.example.core.AiModelTier
import com.example.core.ChatRole
import com.example.core.GatewayProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CustomGatewayAiRepository : AiRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun streamReply(
        history: List<ChatTurn>,
        userMessage: String,
        modelTier: AiModelTier,
        gatewayUrl: String,
        gatewayProvider: GatewayProvider
    ): Flow<AiStreamEvent> = flow {
        if (JarvisSystemPrompt.isCreatorQuestion(userMessage)) {
            val creatorReply = JarvisSystemPrompt.creatorReply()
            emit(AiStreamEvent.TextDelta(creatorReply, "JARVIS Identity"))
            emit(AiStreamEvent.Completed(creatorReply, "JARVIS Identity", null))
            return@flow
        }

        val normalizedUrl = gatewayUrl.trim().trimEnd('/')
        if (normalizedUrl.isBlank()) {
            emit(AiStreamEvent.Failed("Custom gateway URL is not configured. Open Settings → AI Engine to set an HTTPS endpoint or switch to Built-in Gemini AI."))
            return@flow
        }
        if (!normalizedUrl.startsWith("https://", ignoreCase = true)) {
            emit(AiStreamEvent.Failed("Gateway URL must use HTTPS for security."))
            return@flow
        }

        try {
            val messages = JSONArray()
            messages.put(
                JSONObject()
                    .put("role", "system")
                    .put("content", JarvisSystemPrompt.SYSTEM_INSTRUCTION)
            )
            history.filter { it.role == ChatRole.USER || it.role == ChatRole.ASSISTANT }
                .takeLast(18)
                .forEach { turn ->
                    messages.put(
                        JSONObject()
                            .put("role", if (turn.role == ChatRole.USER) "user" else "assistant")
                            .put("content", turn.content)
                    )
                }
            messages.put(JSONObject().put("role", "user").put("content", userMessage))

            val bodyJson = JSONObject()
                .put("provider", gatewayProvider.id)
                .put("model", modelTier.modelName)
                .put("temperature", 0.65)
                .put("messages", messages)

            val request = Request.Builder()
                .url("$normalizedUrl/v1/chat/completions")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMsg = try {
                        JSONObject(rawBody).optString("error", rawBody.take(200))
                    } catch (_: Exception) {
                        rawBody.take(200)
                    }
                    emit(AiStreamEvent.Failed("Gateway HTTP ${response.code}: ${serverMsg.ifBlank { response.message }}"))
                    return@flow
                }

                val json = JSONObject(rawBody)
                // Support both Phase 2 normalized {reply, provider} and OpenAI {choices[0].message.content}
                val replyText = when {
                    json.has("reply") -> json.optString("reply", "")
                    json.has("choices") -> json.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content", "")
                        .orEmpty()
                    else -> ""
                }
                val answeredProvider = json.optString("provider", gatewayProvider.id).ifBlank { gatewayProvider.id }

                if (replyText.isBlank()) {
                    emit(AiStreamEvent.Failed("Gateway returned an empty response."))
                } else {
                    val parsed = ActionProposalParser.parse(replyText)
                    val label = "Gateway • $answeredProvider"
                    emit(AiStreamEvent.TextDelta(parsed.displayText, label))
                    emit(AiStreamEvent.Completed(parsed.displayText, label, parsed.proposal))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(AiStreamEvent.Failed("Gateway connection error: ${e.localizedMessage ?: "Unable to reach endpoint"}"))
        }
    }.flowOn(Dispatchers.IO)
}
