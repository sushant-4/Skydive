package com.example.automation

import com.example.core.RiskLevel

data class ActionSpec(
    val id: String,
    val displayName: String,
    val description: String,
    val riskLevel: RiskLevel,
    val requiresAccessibility: Boolean = false,
    val defaultParams: Map<String, String> = emptyMap(),
    val paramHints: List<String> = emptyList()
)

object ActionRegistry {
    val allActions: List<ActionSpec> = listOf(
        ActionSpec(
            id = "open_app",
            displayName = "Launch App",
            description = "Open an installed launchable app via PackageManager.",
            riskLevel = RiskLevel.LOW,
            defaultParams = mapOf("appName" to "Settings"),
            paramHints = listOf("appName", "packageName")
        ),
        ActionSpec(
            id = "toggle_flashlight",
            displayName = "Flashlight Torch",
            description = "Turn device flashlight on, off, or toggle via CameraManager.",
            riskLevel = RiskLevel.LOW,
            defaultParams = mapOf("state" to "toggle"),
            paramHints = listOf("state: on | off | toggle")
        ),
        ActionSpec(
            id = "open_settings",
            displayName = "Open Settings Panel",
            description = "Navigate directly to an Android Settings panel.",
            riskLevel = RiskLevel.LOW,
            defaultParams = mapOf("panel" to "wifi"),
            paramHints = listOf("panel: main | wifi | bluetooth | display | sound | battery | dnd | apps | accessibility | date")
        ),
        ActionSpec(
            id = "get_device_status",
            displayName = "Read Device Status",
            description = "Inspect live battery, network, torch, and permission states.",
            riskLevel = RiskLevel.LOW
        ),
        ActionSpec(
            id = "set_alarm",
            displayName = "Set Alarm",
            description = "Create an alarm using Android AlarmClock.",
            riskLevel = RiskLevel.MEDIUM,
            defaultParams = mapOf("hour" to "7", "minute" to "0", "label" to "JARVIS Alarm"),
            paramHints = listOf("hour: 0-23", "minute: 0-59", "label")
        ),
        ActionSpec(
            id = "set_timer",
            displayName = "Set Timer",
            description = "Start a countdown timer using Android AlarmClock.",
            riskLevel = RiskLevel.MEDIUM,
            defaultParams = mapOf("seconds" to "300", "label" to "Focus Timer"),
            paramHints = listOf("seconds", "label")
        ),
        ActionSpec(
            id = "copy_clipboard",
            displayName = "Copy to Clipboard",
            description = "Copy text content into the Android system clipboard.",
            riskLevel = RiskLevel.MEDIUM,
            defaultParams = mapOf("text" to ""),
            paramHints = listOf("text")
        ),
        ActionSpec(
            id = "read_clipboard",
            displayName = "Read Clipboard",
            description = "Read current text from the Android clipboard with your confirmation.",
            riskLevel = RiskLevel.MEDIUM
        ),
        ActionSpec(
            id = "share_text",
            displayName = "Share Text",
            description = "Open Android's share sheet with prepared text.",
            riskLevel = RiskLevel.MEDIUM,
            defaultParams = mapOf("text" to ""),
            paramHints = listOf("text")
        ),
        ActionSpec(
            id = "accessibility_global",
            displayName = "System Navigation Action",
            description = "Execute Back, Home, Recents, Notifications, Quick Settings, or Lock Screen via opt-in AccessibilityService.",
            riskLevel = RiskLevel.MEDIUM,
            requiresAccessibility = true,
            defaultParams = mapOf("command" to "NOTIFICATIONS"),
            paramHints = listOf("command: BACK | HOME | RECENTS | NOTIFICATIONS | QUICK_SETTINGS | LOCK_SCREEN")
        ),
        ActionSpec(
            id = "accessibility_scroll",
            displayName = "Scroll Active Screen",
            description = "Scroll forward or backward on the current non-password view.",
            riskLevel = RiskLevel.MEDIUM,
            requiresAccessibility = true,
            defaultParams = mapOf("direction" to "forward"),
            paramHints = listOf("direction: forward | backward")
        ),
        ActionSpec(
            id = "accessibility_tap_text",
            displayName = "Tap Visible Label",
            description = "Find and click a visible non-password button matching text on screen.",
            riskLevel = RiskLevel.HIGH,
            requiresAccessibility = true,
            defaultParams = mapOf("text" to ""),
            paramHints = listOf("text")
        )
    )

    fun find(actionId: String): ActionSpec? = allActions.firstOrNull { it.id == actionId }
}
