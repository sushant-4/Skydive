package com.example.voice

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class WakeCommandEvent(
    val commandText: String,
    val wakePhraseUsed: String,
    val timestampMs: Long = System.currentTimeMillis()
)

object VoiceCommandBus {
    private val _commands = MutableSharedFlow<WakeCommandEvent>(extraBufferCapacity = 8)
    val commands: SharedFlow<WakeCommandEvent> = _commands.asSharedFlow()

    private val _wakeStatus = MutableStateFlow("Stopped")
    val wakeStatus: StateFlow<String> = _wakeStatus.asStateFlow()

    private val _lastHeard = MutableStateFlow("")
    val lastHeard: StateFlow<String> = _lastHeard.asStateFlow()

    private val _wakeRms = MutableStateFlow(0f)
    val wakeRms: StateFlow<Float> = _wakeRms.asStateFlow()

    fun emitCommand(commandText: String, wakePhrase: String) {
        _commands.tryEmit(WakeCommandEvent(commandText.trim(), wakePhrase))
    }

    fun updateStatus(status: String) {
        _wakeStatus.value = status
    }

    fun updateLastHeard(text: String) {
        _lastHeard.value = text
    }

    fun updateRms(normalizedRms: Float) {
        _wakeRms.value = normalizedRms.coerceIn(0f, 1f)
    }
}
