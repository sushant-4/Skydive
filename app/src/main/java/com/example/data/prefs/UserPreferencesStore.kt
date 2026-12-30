package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AccentPreset
import com.example.core.AiBackendMode
import com.example.core.AiModelTier
import com.example.core.GatewayProvider
import com.example.core.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_x_prefs")

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val AI_BACKEND_MODE = stringPreferencesKey("ai_backend_mode")
        val GATEWAY_URL = stringPreferencesKey("gateway_url")
        val GATEWAY_PROVIDER = stringPreferencesKey("gateway_provider")
        val MODEL_TIER = stringPreferencesKey("model_tier")
        val DEEP_THINKING = booleanPreferencesKey("deep_thinking")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.jarvisDataStore.data.map { prefs ->
        UserPreferences(
            accentPreset = AccentPreset.entries.firstOrNull {
                it.name == prefs[Keys.ACCENT_PRESET]
            } ?: AccentPreset.CYAN_VIOLET,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            aiBackendMode = AiBackendMode.entries.firstOrNull {
                it.name == prefs[Keys.AI_BACKEND_MODE]
            } ?: AiBackendMode.BUILTIN_GEMINI,
            gatewayUrl = prefs[Keys.GATEWAY_URL] ?: "",
            gatewayProvider = GatewayProvider.entries.firstOrNull {
                it.name == prefs[Keys.GATEWAY_PROVIDER]
            } ?: GatewayProvider.AUTO,
            modelTier = AiModelTier.fromId(prefs[Keys.MODEL_TIER]),
            deepThinkingEnabled = prefs[Keys.DEEP_THINKING] ?: false,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakePhrase = (prefs[Keys.WAKE_PHRASE] ?: "hey jarvis").trim().ifBlank { "hey jarvis" },
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false
        )
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.jarvisDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setAiBackendMode(mode: AiBackendMode) {
        context.jarvisDataStore.edit { it[Keys.AI_BACKEND_MODE] = mode.name }
    }

    suspend fun setGatewayConfig(url: String, provider: GatewayProvider) {
        context.jarvisDataStore.edit {
            it[Keys.GATEWAY_URL] = url.trim()
            it[Keys.GATEWAY_PROVIDER] = provider.name
        }
    }

    suspend fun setModelTier(tier: AiModelTier) {
        context.jarvisDataStore.edit {
            it[Keys.MODEL_TIER] = tier.id
            it[Keys.DEEP_THINKING] = (tier == AiModelTier.DEEP_REASONING)
        }
    }

    suspend fun setDeepThinking(enabled: Boolean) {
        context.jarvisDataStore.edit {
            it[Keys.DEEP_THINKING] = enabled
            if (enabled) it[Keys.MODEL_TIER] = AiModelTier.DEEP_REASONING.id
            else if (it[Keys.MODEL_TIER] == AiModelTier.DEEP_REASONING.id) {
                it[Keys.MODEL_TIER] = AiModelTier.BALANCED.id
            }
        }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakePhrase(phrase: String) {
        val cleaned = phrase.trim().lowercase().ifBlank { "hey jarvis" }
        context.jarvisDataStore.edit { it[Keys.WAKE_PHRASE] = cleaned }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }
}
