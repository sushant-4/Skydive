package com.example.ai

import com.example.core.ActionProposal
import com.example.core.AiModelTier
import com.example.core.ChatRole
import com.example.core.GatewayProvider
import kotlinx.coroutines.flow.Flow

data class ChatTurn(
    val role: ChatRole,
    val content: String
)

sealed interface AiStreamEvent {
    data class TextDelta(val fullVisibleText: String, val modelLabel: String) : AiStreamEvent
    data class Completed(
        val fullVisibleText: String,
        val modelLabel: String,
        val proposal: ActionProposal?
    ) : AiStreamEvent
    data class Failed(val message: String) : AiStreamEvent
}

interface AiRepository {
    fun streamReply(
        history: List<ChatTurn>,
        userMessage: String,
        modelTier: AiModelTier,
        gatewayUrl: String = "",
        gatewayProvider: GatewayProvider = GatewayProvider.AUTO
    ): Flow<AiStreamEvent>
}
