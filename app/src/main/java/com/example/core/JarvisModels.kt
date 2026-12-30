package com.example.core

import androidx.compose.ui.graphics.Color
import org.json.JSONObject

object JarvisIdentity {
    const val APP_NAME = "JARVIS X"
    const val TAGLINE = "Intelligence. Automation. Control."
    const val CREATOR_NAME = "Sushant"
    const val CREATOR_ATTRIBUTION = "Made with Sushant"
}

enum class CoreState(val label: String) {
    IDLE("STANDBY"),
    LISTENING("LISTENING"),
    THINKING("REASONING"),
    SPEAKING("SPEAKING"),
    EXECUTING("EXECUTING"),
    SUCCESS("CONFIRMED"),
    ERROR("ATTENTION")
}

enum class AccentPreset(val displayName: String, val previewHex: Long) {
    CYAN_VIOLET("Electric Cyan", 0xFF00E5FF),
    AMBER_SLATE("Amber Tactical", 0xFFFFB020),
    EMERALD_CYAN("Emerald Telemetry", 0xFF10E0A0),
    VIOLET_ROSE("Neural Violet", 0xFF8B5CF6)
}

enum class AiBackendMode(val displayName: String) {
    BUILTIN_GEMINI("Built-in Gemini AI"),
    CUSTOM_GATEWAY("Custom HTTPS Gateway")
}

enum class GatewayProvider(val id: String, val label: String) {
    AUTO("auto", "Auto Fallback"),
    GEMINI("gemini", "Gemini"),
    OPENAI("openai", "OpenAI"),
    CLAUDE("claude", "Claude")
}

enum class AiModelTier(
    val id: String,
    val label: String,
    val shortLabel: String,
    val modelName: String,
    val description: String,
    val highThinking: Boolean = false
) {
    BALANCED(
        id = "balanced",
        label = "Balanced (Helium)",
        shortLabel = "Helium",
        modelName = "gemini-helium",
        description = "General tasks, chat, and planning with fast failover"
    ),
    DEEP_REASONING(
        id = "deep_reasoning",
        label = "Deep Reasoning (Carbon)",
        shortLabel = "Carbon High",
        modelName = "gemini-4-carbon",
        description = "High thinking mode for complex multi-step automation",
        highThinking = true
    ),
    COMPLEX_INTERACTIVE(
        id = "complex_interactive",
        label = "Complex Interactive (Neon)",
        shortLabel = "Neon",
        modelName = "gemini-4-neon",
        description = "Intricate interactive reasoning and orchestration"
    ),
    FAST(
        id = "fast",
        label = "Fast (Flash-Lite)",
        shortLabel = "Flash-Lite",
        modelName = "gemini-3.5-flash-lite",
        description = "Lowest latency for quick commands and lookups"
    );

    companion object {
        fun fromId(id: String?): AiModelTier = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class ChatRole {
    USER, ASSISTANT, SYSTEM
}

enum class RiskLevel(val label: String) {
    LOW("Low Risk"),
    MEDIUM("Confirm"),
    HIGH("Sensitive")
}

enum class ProposalStatus {
    AWAITING_CONFIRMATION,
    READY,
    EXECUTED,
    FAILED,
    CANCELLED
}

data class ActionProposal(
    val id: String,
    val actionId: String,
    val title: String,
    val summary: String,
    val params: Map<String, String> = emptyMap(),
    val riskLevel: RiskLevel = RiskLevel.LOW,
    val status: ProposalStatus = ProposalStatus.READY,
    val resultMessage: String? = null
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("actionId", actionId)
        obj.put("title", title)
        obj.put("summary", summary)
        obj.put("riskLevel", riskLevel.name)
        obj.put("status", status.name)
        resultMessage?.let { obj.put("resultMessage", it) }
        val paramsObj = JSONObject()
        params.forEach { (k, v) -> paramsObj.put(k, v) }
        obj.put("params", paramsObj)
        return obj.toString()
    }

    companion object {
        fun fromJsonString(raw: String?): ActionProposal? {
            if (raw.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(raw)
                val paramsMap = mutableMapOf<String, String>()
                val paramsObj = obj.optJSONObject("params")
                if (paramsObj != null) {
                    val keys = paramsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        paramsMap[key] = paramsObj.optString(key, "")
                    }
                }
                ActionProposal(
                    id = obj.optString("id", "prop_${System.currentTimeMillis()}"),
                    actionId = obj.getString("actionId"),
                    title = obj.optString("title", obj.getString("actionId")),
                    summary = obj.optString("summary", ""),
                    params = paramsMap,
                    riskLevel = RiskLevel.entries.firstOrNull { it.name == obj.optString("riskLevel") } ?: RiskLevel.MEDIUM,
                    status = ProposalStatus.entries.firstOrNull { it.name == obj.optString("status") } ?: ProposalStatus.READY,
                    resultMessage = obj.optString("resultMessage").takeIf { it.isNotBlank() }
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class ActionExecutionResult(
    val succeeded: Boolean,
    val message: String,
    val actionId: String,
    val evidence: String = ""
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

data class DeviceStatusSnapshot(
    val batteryPercent: Int? = null,
    val batteryCharging: Boolean = false,
    val networkLabel: String = "Unavailable",
    val networkConnected: Boolean = false,
    val torchAvailable: Boolean = false,
    val torchEnabled: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val accessibilityEnabled: Boolean = false,
    val wakeServiceRunning: Boolean = false,
    val speechRecognitionAvailable: Boolean = false,
    val visibleAppCount: Int = 0
)

data class UserPreferences(
    val accentPreset: AccentPreset = AccentPreset.CYAN_VIOLET,
    val reducedMotion: Boolean = false,
    val aiBackendMode: AiBackendMode = AiBackendMode.BUILTIN_GEMINI,
    val gatewayUrl: String = "",
    val gatewayProvider: GatewayProvider = GatewayProvider.AUTO,
    val modelTier: AiModelTier = AiModelTier.BALANCED,
    val deepThinkingEnabled: Boolean = false,
    val autoSpeakReplies: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = "hey jarvis",
    val cloudSyncEnabled: Boolean = false
)

fun AccentPreset.toPreviewColor(): Color = Color(previewHex)
