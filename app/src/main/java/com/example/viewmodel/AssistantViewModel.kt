package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiStreamEvent
import com.example.ai.ChatTurn
import com.example.core.ActionProposal
import com.example.core.AiBackendMode
import com.example.core.AiModelTier
import com.example.core.AppContainer
import com.example.core.ChatRole
import com.example.core.CoreState
import com.example.core.ProposalStatus
import com.example.core.UserPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class AssistantMessageUi(
    val id: String,
    val role: ChatRole,
    val content: String,
    val modelLabel: String? = null,
    val proposal: ActionProposal? = null,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class AssistantUiState(
    val activeConversationId: String? = null,
    val messages: List<AssistantMessageUi> = emptyList(),
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val streamingModelLabel: String = "",
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val searchQuery: String = "",
    val searchResults: List<ChatMessageEntity> = emptyList(),
    val pendingConfirmation: Pair<String, ActionProposal>? = null // messageId to proposal
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repository = container.repository
    private val prefsStore = container.preferencesStore
    private val policyEngine = container.actionPolicyEngine
    private val voiceEngine = container.voiceEngine

    val preferences: StateFlow<UserPreferences> = prefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPreferences())

    val conversations: StateFlow<List<ConversationEntity>> = repository.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val activeConversationId = MutableStateFlow<String?>(null)
    private val _localState = MutableStateFlow(AssistantUiState())
    private var generationJob: Job? = null

    private val _coreState = MutableStateFlow(CoreState.IDLE)
    val coreState: StateFlow<CoreState> = _coreState.asStateFlow()

    val uiState: StateFlow<AssistantUiState> = activeConversationId
        .flatMapLatest { convId ->
            if (convId == null) flowOf(emptyList())
            else repository.observeMessages(convId)
        }
        .combine(_localState) { entities, local ->
            local.copy(
                activeConversationId = activeConversationId.value,
                messages = entities.map { entity ->
                    AssistantMessageUi(
                        id = entity.id,
                        role = ChatRole.entries.firstOrNull { it.name == entity.role } ?: ChatRole.ASSISTANT,
                        content = entity.content,
                        modelLabel = entity.modelLabel,
                        proposal = ActionProposal.fromJsonString(entity.proposalJson),
                        isError = entity.isError,
                        createdAt = entity.createdAt
                    )
                }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AssistantUiState())

    init {
        viewModelScope.launch {
            val existing = repository.getAllConversations().firstOrNull()
            if (existing != null) {
                activeConversationId.value = existing.id
            }
        }
    }

    fun selectConversation(conversationId: String) {
        activeConversationId.value = conversationId
        _localState.update { it.copy(errorMessage = null, lastFailedPrompt = null) }
    }

    fun startNewConversation() {
        generationJob?.cancel()
        generationJob = null
        activeConversationId.value = null
        _localState.update {
            it.copy(
                isGenerating = false,
                streamingText = "",
                errorMessage = null,
                lastFailedPrompt = null
            )
        }
        _coreState.value = CoreState.IDLE
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            if (activeConversationId.value == conversationId) {
                val next = repository.getAllConversations().firstOrNull()
                activeConversationId.value = next?.id
            }
        }
    }

    fun setModelTier(tier: AiModelTier) {
        viewModelScope.launch {
            prefsStore.setModelTier(tier)
        }
    }

    fun toggleDeepThinking(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setDeepThinking(enabled)
        }
    }

    fun updateSearchQuery(query: String) {
        _localState.update { it.copy(searchQuery = query) }
        viewModelScope.launch {
            val results = repository.searchMessages(query)
            _localState.update { it.copy(searchResults = results) }
        }
    }

    fun sendMessage(rawText: String, source: String = "assistant") {
        val text = rawText.trim()
        if (text.isBlank()) return

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            val prefs = preferences.value
            val tier = if (prefs.deepThinkingEnabled) AiModelTier.DEEP_REASONING else prefs.modelTier

            val convId = activeConversationId.value ?: repository.createConversation(
                title = text.take(44),
                modelTierId = tier.id
            ).also { activeConversationId.value = it.id }.id

            val historyTurns = repository.getMessages(convId).map {
                ChatTurn(
                    role = ChatRole.entries.firstOrNull { r -> r.name == it.role } ?: ChatRole.USER,
                    content = it.content
                )
            }

            val userMsg = ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                role = ChatRole.USER.name,
                content = text,
                createdAt = System.currentTimeMillis()
            )
            repository.saveMessage(userMsg)

            if (historyTurns.isEmpty()) {
                repository.updateConversationTitle(convId, text.take(44))
            }

            _coreState.value = CoreState.THINKING
            _localState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    streamingModelLabel = if (prefs.aiBackendMode == AiBackendMode.CUSTOM_GATEWAY) {
                        "Gateway • ${prefs.gatewayProvider.id}"
                    } else {
                        tier.shortLabel
                    },
                    errorMessage = null,
                    lastFailedPrompt = null
                )
            }

            val aiRepo = if (prefs.aiBackendMode == AiBackendMode.CUSTOM_GATEWAY) {
                container.customGatewayAiRepository
            } else {
                container.firebaseAiRepository
            }

            try {
                aiRepo.streamReply(
                    history = historyTurns,
                    userMessage = text,
                    modelTier = tier,
                    gatewayUrl = prefs.gatewayUrl,
                    gatewayProvider = prefs.gatewayProvider
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.TextDelta -> {
                            _localState.update {
                                it.copy(
                                    streamingText = event.fullVisibleText,
                                    streamingModelLabel = event.modelLabel
                                )
                            }
                        }
                        is AiStreamEvent.Completed -> {
                            val msgId = UUID.randomUUID().toString()
                            val assistantMsg = ChatMessageEntity(
                                id = msgId,
                                conversationId = convId,
                                role = ChatRole.ASSISTANT.name,
                                content = event.fullVisibleText,
                                modelLabel = event.modelLabel,
                                proposalJson = event.proposal?.toJsonString(),
                                createdAt = System.currentTimeMillis()
                            )
                            repository.saveMessage(assistantMsg)

                            _localState.update {
                                it.copy(isGenerating = false, streamingText = "", errorMessage = null)
                            }
                            _coreState.value = CoreState.SUCCESS

                            if (prefs.autoSpeakReplies) {
                                voiceEngine.speak(event.fullVisibleText)
                            }

                            if (event.proposal != null) {
                                policyEngine.recordDecision(
                                    proposal = event.proposal,
                                    source = source,
                                    outcome = if (policyEngine.needsConfirmation(event.proposal)) "awaiting" else "proposed",
                                    details = "Action proposed by ${event.modelLabel}"
                                )
                                if (policyEngine.needsConfirmation(event.proposal)) {
                                    _localState.update {
                                        it.copy(pendingConfirmation = msgId to event.proposal)
                                    }
                                }
                            }
                        }
                        is AiStreamEvent.Failed -> {
                            repository.saveMessage(
                                ChatMessageEntity(
                                    id = UUID.randomUUID().toString(),
                                    conversationId = convId,
                                    role = ChatRole.ASSISTANT.name,
                                    content = event.message,
                                    modelLabel = tier.shortLabel,
                                    isError = true,
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                            _localState.update {
                                it.copy(
                                    isGenerating = false,
                                    streamingText = "",
                                    errorMessage = event.message,
                                    lastFailedPrompt = text
                                )
                            }
                            _coreState.value = CoreState.ERROR
                        }
                    }
                }
            } catch (e: CancellationException) {
                _localState.update { it.copy(isGenerating = false, streamingText = "") }
                _coreState.value = CoreState.IDLE
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Unexpected error while generating reply."
                _localState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        errorMessage = msg,
                        lastFailedPrompt = text
                    )
                }
                _coreState.value = CoreState.ERROR
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        _localState.update { it.copy(isGenerating = false, streamingText = "") }
        _coreState.value = CoreState.IDLE
    }

    fun retryLast() {
        val prompt = _localState.value.lastFailedPrompt ?: return
        sendMessage(prompt)
    }

    fun requestExecuteProposal(messageId: String, proposal: ActionProposal) {
        if (policyEngine.needsConfirmation(proposal) &&
            proposal.status == ProposalStatus.AWAITING_CONFIRMATION
        ) {
            _localState.update { it.copy(pendingConfirmation = messageId to proposal) }
        } else {
            confirmAndExecute(messageId, proposal, confirmedByUser = true)
        }
    }

    fun confirmAndExecute(
        messageId: String,
        proposal: ActionProposal,
        confirmedByUser: Boolean = true,
        source: String = "assistant"
    ) {
        _localState.update { it.copy(pendingConfirmation = null) }
        viewModelScope.launch {
            _coreState.value = CoreState.EXECUTING
            val result = policyEngine.execute(
                proposal = proposal,
                source = source,
                confirmedByUser = confirmedByUser
            )
            val updated = proposal.copy(
                status = if (result.succeeded) ProposalStatus.EXECUTED else ProposalStatus.FAILED,
                resultMessage = result.message
            )
            repository.updateMessageProposal(messageId, updated.toJsonString())
            _coreState.value = if (result.succeeded) CoreState.SUCCESS else CoreState.ERROR
        }
    }

    fun dismissConfirmation(messageId: String, proposal: ActionProposal) {
        _localState.update { it.copy(pendingConfirmation = null) }
        viewModelScope.launch {
            policyEngine.recordDecision(
                proposal = proposal,
                source = "assistant",
                outcome = "cancelled",
                details = "Cancelled by user confirmation gate."
            )
            val updated = proposal.copy(
                status = ProposalStatus.CANCELLED,
                resultMessage = "Cancelled by user."
            )
            repository.updateMessageProposal(messageId, updated.toJsonString())
            _coreState.value = CoreState.IDLE
        }
    }

    fun speakMessage(text: String) {
        voiceEngine.speak(text)
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    fun clearErrorBanner() {
        _localState.update { it.copy(errorMessage = null) }
    }
}
