package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AccentPreset
import com.example.core.AiBackendMode
import com.example.core.AppContainer
import com.example.core.GatewayProvider
import com.example.core.UserPreferences
import com.example.voice.WakeWordForegroundService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val context: Context,
    private val container: AppContainer
) : ViewModel() {

    private val prefsStore = container.preferencesStore
    private val repository = container.repository
    private val cloudSync = container.cloudSyncRepository

    val preferences: StateFlow<UserPreferences> = prefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPreferences())

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _dataMessage = MutableStateFlow<String?>(null)
    val dataMessage: StateFlow<String?> = _dataMessage.asStateFlow()

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { prefsStore.setAccentPreset(preset) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setReducedMotion(enabled) }
    }

    fun setAiBackendMode(mode: AiBackendMode) {
        viewModelScope.launch { prefsStore.setAiBackendMode(mode) }
    }

    fun saveGatewayConfig(url: String, provider: GatewayProvider) {
        viewModelScope.launch {
            prefsStore.setGatewayConfig(url, provider)
            _dataMessage.value = "Gateway configuration saved."
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setAutoSpeak(enabled) }
    }

    fun setWakePhrase(phrase: String) {
        viewModelScope.launch {
            prefsStore.setWakePhrase(phrase)
            if (WakeWordForegroundService.isRunning.value) {
                WakeWordForegroundService.start(context, phrase.trim().ifBlank { "hey jarvis" })
            }
            _dataMessage.value = "Wake phrase updated."
        }
    }

    fun setWakeWordEnabled(enabled: Boolean, phrase: String) {
        viewModelScope.launch {
            prefsStore.setWakeWordEnabled(enabled)
            if (enabled) {
                WakeWordForegroundService.start(context, phrase.trim().ifBlank { "hey jarvis" })
            } else {
                WakeWordForegroundService.stop(context)
            }
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setCloudSyncEnabled(enabled)
        }
    }

    fun syncNow() {
        val user = Firebase.auth.currentUser
        if (user == null) {
            _syncMessage.value = "Sign in with Google first to sync data to the cloud."
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            val workflows = repository.getAllWorkflows()
            val logs = repository.getAllAuditLogs()
            val conversations = repository.getAllConversations().map { conv ->
                val msgs = repository.getMessages(conv.id)
                val preview = msgs.takeLast(6).joinToString("\n") { "${it.role}: ${it.content.take(180)}" }
                Triple(conv, msgs.size, preview)
            }
            cloudSync.syncSnapshot(workflows, conversations, logs).fold(
                onSuccess = { summary ->
                    _syncMessage.value = "Synced ${summary.workflowsSynced} workflows, ${summary.conversationsSynced} chats, ${summary.logsSynced} logs."
                },
                onFailure = { e ->
                    _syncMessage.value = "Sync failed: ${e.localizedMessage ?: "unknown error"}"
                }
            )
            _isSyncing.value = false
        }
    }

    fun exportData() {
        viewModelScope.launch {
            val json = repository.exportLocalDataAsJson()
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "JARVIS X Local Export")
                putExtra(Intent.EXTRA_TEXT, json)
            }
            val chooser = Intent.createChooser(sendIntent, "Export JARVIS X Data")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(chooser)
            } catch (_: Exception) {
                _dataMessage.value = "No app available to export JSON."
            }
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            repository.clearAllConversations()
            _dataMessage.value = "All local conversations deleted."
        }
    }

    fun clearAllAuditLogs() {
        viewModelScope.launch {
            repository.clearAllAuditLogs()
            _dataMessage.value = "All local audit logs deleted."
        }
    }

    fun consumeMessages() {
        _syncMessage.value = null
        _dataMessage.value = null
    }
}
