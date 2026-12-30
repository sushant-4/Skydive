package com.example.automation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import com.example.core.ActionExecutionResult
import com.example.core.ActionProposal
import com.example.core.RiskLevel
import com.example.data.JarvisRepository

class ActionPolicyEngine(
    private val context: Context,
    private val statusMonitor: DeviceStatusMonitor,
    private val repository: JarvisRepository
) {

    fun needsConfirmation(proposal: ActionProposal): Boolean {
        val spec = ActionRegistry.find(proposal.actionId) ?: return true
        return spec.riskLevel != RiskLevel.LOW
    }

    suspend fun recordDecision(proposal: ActionProposal, source: String, outcome: String, details: String) {
        repository.logAudit(
            source = source,
            actionId = proposal.actionId,
            targetSummary = proposal.title,
            riskLevel = proposal.riskLevel.name,
            outcome = outcome,
            details = details
        )
    }

    suspend fun execute(
        proposal: ActionProposal,
        source: String,
        confirmedByUser: Boolean
    ): ActionExecutionResult {
        val spec = ActionRegistry.find(proposal.actionId)
        if (spec == null) {
            val result = ActionExecutionResult(
                succeeded = false,
                message = "Blocked unknown action: ${proposal.actionId}",
                actionId = proposal.actionId
            )
            recordDecision(proposal, source, "denied", result.message)
            return result
        }

        if (spec.riskLevel != RiskLevel.LOW && !confirmedByUser) {
            val result = ActionExecutionResult(
                succeeded = false,
                message = "Action requires explicit user confirmation before executing.",
                actionId = spec.id
            )
            recordDecision(proposal, source, "awaiting", result.message)
            return result
        }

        val result = when (spec.id) {
            "open_app" -> openApp(proposal.params)
            "toggle_flashlight" -> toggleFlashlight(proposal.params)
            "open_settings" -> openSettings(proposal.params)
            "get_device_status" -> readDeviceStatus()
            "set_alarm" -> setAlarm(proposal.params)
            "set_timer" -> setTimer(proposal.params)
            "copy_clipboard" -> copyClipboard(proposal.params)
            "read_clipboard" -> readClipboard()
            "share_text" -> shareText(proposal.params)
            "accessibility_global" -> runAccessibilityGlobal(proposal.params)
            "accessibility_scroll" -> runAccessibilityScroll(proposal.params)
            "accessibility_tap_text" -> runAccessibilityTapText(proposal.params)
            else -> ActionExecutionResult(false, "Handler not implemented for ${spec.id}", spec.id)
        }

        recordDecision(
            proposal = proposal,
            source = source,
            outcome = if (result.succeeded) "succeeded" else "failed",
            details = if (result.evidence.isNotBlank()) "${result.message} [${result.evidence}]" else result.message
        )
        return result
    }

    private fun openApp(params: Map<String, String>): ActionExecutionResult {
        val pm = context.packageManager
        val requestedPkg = params["packageName"].orEmpty().trim()
        val requestedName = params["appName"].orEmpty().trim()

        val targetPkg = if (requestedPkg.isNotBlank()) {
            requestedPkg
        } else {
            val apps = statusMonitor.queryVisibleApps()
            val match = apps.firstOrNull {
                it.label.equals(requestedName, ignoreCase = true) ||
                    it.packageName.equals(requestedName, ignoreCase = true)
            } ?: apps.firstOrNull {
                requestedName.isNotBlank() && it.label.contains(requestedName, ignoreCase = true)
            }
            match?.packageName
        }

        if (targetPkg.isNullOrBlank()) {
            return ActionExecutionResult(
                succeeded = false,
                message = "Could not find a visible launchable app matching \"${requestedName.ifBlank { requestedPkg }}\".",
                actionId = "open_app",
                evidence = "package_not_visible"
            )
        }

        val launchIntent = pm.getLaunchIntentForPackage(targetPkg)
            ?: return ActionExecutionResult(
                succeeded = false,
                message = "App $targetPkg does not expose a launch activity.",
                actionId = "open_app"
            )

        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            ActionExecutionResult(
                succeeded = true,
                message = "Launched ${requestedName.ifBlank { targetPkg }}.",
                actionId = "open_app",
                evidence = "pkg=$targetPkg"
            )
        } catch (e: Exception) {
            ActionExecutionResult(
                succeeded = false,
                message = "Failed to launch $targetPkg: ${e.localizedMessage ?: "unknown error"}",
                actionId = "open_app"
            )
        }
    }

    private fun toggleFlashlight(params: Map<String, String>): ActionExecutionResult {
        if (!statusMonitor.isTorchAvailable()) {
            return ActionExecutionResult(
                succeeded = false,
                message = "No flashlight hardware available on this device.",
                actionId = "toggle_flashlight",
                evidence = "torch_unavailable"
            )
        }
        val state = params["state"].orEmpty().trim().lowercase()
        val target = when (state) {
            "on", "true", "enable" -> true
            "off", "false", "disable" -> false
            else -> !statusMonitor.torchEnabled.value
        }
        return statusMonitor.setTorchMode(target).fold(
            onSuccess = { enabled ->
                ActionExecutionResult(
                    succeeded = true,
                    message = "Flashlight turned ${if (enabled) "ON" else "OFF"}.",
                    actionId = "toggle_flashlight",
                    evidence = "setTorchMode($enabled)"
                )
            },
            onFailure = { e ->
                ActionExecutionResult(
                    succeeded = false,
                    message = "Torch error: ${e.localizedMessage ?: "unable to toggle"}",
                    actionId = "toggle_flashlight"
                )
            }
        )
    }

    private fun openSettings(params: Map<String, String>): ActionExecutionResult {
        val panel = params["panel"].orEmpty().trim().lowercase()
        val action = when (panel) {
            "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "dnd", "zen" -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
            "apps", "applications" -> Settings.ACTION_APPLICATION_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "date", "time" -> Settings.ACTION_DATE_SETTINGS
            "notifications" -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            context.startActivity(intent)
            ActionExecutionResult(
                succeeded = true,
                message = "Opened ${panel.ifBlank { "main" }} settings panel.",
                actionId = "open_settings",
                evidence = action
            )
        } catch (e: Exception) {
            ActionExecutionResult(
                succeeded = false,
                message = "Could not open settings panel: ${e.localizedMessage ?: action}",
                actionId = "open_settings"
            )
        }
    }

    private fun readDeviceStatus(): ActionExecutionResult {
        val snap = statusMonitor.snapshot()
        val battery = snap.batteryPercent?.let { "$it%${if (snap.batteryCharging) " (charging)" else ""}" } ?: "Unavailable"
        val torch = when {
            !snap.torchAvailable -> "Unavailable"
            snap.torchEnabled -> "ON"
            else -> "OFF"
        }
        val summary = "Battery: $battery | Network: ${snap.networkLabel} | Torch: $torch | " +
            "Mic: ${if (snap.micPermissionGranted) "Granted" else "Needed"} | " +
            "Accessibility: ${if (snap.accessibilityEnabled) "Enabled" else "Off"} | " +
            "Wake Listener: ${if (snap.wakeServiceRunning) "Active" else "Stopped"} | " +
            "Visible Apps: ${snap.visibleAppCount}"
        return ActionExecutionResult(
            succeeded = true,
            message = summary,
            actionId = "get_device_status",
            evidence = "live_snapshot"
        )
    }

    private fun setAlarm(params: Map<String, String>): ActionExecutionResult {
        val hour = params["hour"]?.toIntOrNull()?.takeIf { it in 0..23 }
            ?: return ActionExecutionResult(false, "Invalid alarm hour (expected 0–23).", "set_alarm")
        val minute = params["minute"]?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0
        val label = params["label"].orEmpty().ifBlank { "JARVIS Alarm" }
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ActionExecutionResult(
                succeeded = true,
                message = "Opened Clock to set alarm for %02d:%02d (%s).".format(hour, minute, label),
                actionId = "set_alarm",
                evidence = "ACTION_SET_ALARM"
            )
        } catch (e: Exception) {
            ActionExecutionResult(false, "No Clock app handled alarm request: ${e.localizedMessage}", "set_alarm")
        }
    }

    private fun setTimer(params: Map<String, String>): ActionExecutionResult {
        val seconds = params["seconds"]?.toIntOrNull()?.takeIf { it > 0 }
            ?: return ActionExecutionResult(false, "Invalid timer duration in seconds.", "set_timer")
        val label = params["label"].orEmpty().ifBlank { "JARVIS Timer" }
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ActionExecutionResult(
                succeeded = true,
                message = "Opened Clock to start ${seconds}s timer ($label).",
                actionId = "set_timer",
                evidence = "ACTION_SET_TIMER"
            )
        } catch (e: Exception) {
            ActionExecutionResult(false, "No Clock app handled timer request: ${e.localizedMessage}", "set_timer")
        }
    }

    private fun copyClipboard(params: Map<String, String>): ActionExecutionResult {
        val text = params["text"].orEmpty()
        if (text.isBlank()) {
            return ActionExecutionResult(false, "No text provided to copy.", "copy_clipboard")
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return ActionExecutionResult(false, "Clipboard service unavailable.", "copy_clipboard")
        clipboard.setPrimaryClip(ClipData.newPlainText("JARVIS X", text))
        return ActionExecutionResult(
            succeeded = true,
            message = "Copied ${text.length} characters to clipboard.",
            actionId = "copy_clipboard",
            evidence = "ClipboardManager.setPrimaryClip"
        )
    }

    private fun readClipboard(): ActionExecutionResult {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return ActionExecutionResult(false, "Clipboard service unavailable.", "read_clipboard")
        val clip = clipboard.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
        } else {
            ""
        }
        return if (text.isBlank()) {
            ActionExecutionResult(false, "Clipboard is empty or restricted in background.", "read_clipboard")
        } else {
            ActionExecutionResult(
                succeeded = true,
                message = "Clipboard content: \"${text.take(240)}\"",
                actionId = "read_clipboard",
                evidence = "len=${text.length}"
            )
        }
    }

    private fun shareText(params: Map<String, String>): ActionExecutionResult {
        val text = params["text"].orEmpty()
        if (text.isBlank()) {
            return ActionExecutionResult(false, "No text provided to share.", "share_text")
        }
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(sendIntent, "Share via JARVIS X")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            ActionExecutionResult(
                succeeded = true,
                message = "Opened share sheet.",
                actionId = "share_text",
                evidence = "ACTION_SEND"
            )
        } catch (e: Exception) {
            ActionExecutionResult(false, "Unable to open share sheet: ${e.localizedMessage}", "share_text")
        }
    }

    private fun runAccessibilityGlobal(params: Map<String, String>): ActionExecutionResult {
        val service = JarvisAccessibilityService.activeInstance()
            ?: return ActionExecutionResult(
                succeeded = false,
                message = "AccessibilityService is not enabled. Enable JARVIS X Scoped Automation in Settings.",
                actionId = "accessibility_global",
                evidence = "service_disabled"
            )
        return service.executeGlobal(params["command"].orEmpty())
    }

    private fun runAccessibilityScroll(params: Map<String, String>): ActionExecutionResult {
        val service = JarvisAccessibilityService.activeInstance()
            ?: return ActionExecutionResult(
                succeeded = false,
                message = "AccessibilityService is not enabled. Enable JARVIS X Scoped Automation in Settings.",
                actionId = "accessibility_scroll",
                evidence = "service_disabled"
            )
        return service.executeScroll(params["direction"].orEmpty())
    }

    private fun runAccessibilityTapText(params: Map<String, String>): ActionExecutionResult {
        val service = JarvisAccessibilityService.activeInstance()
            ?: return ActionExecutionResult(
                succeeded = false,
                message = "AccessibilityService is not enabled. Enable JARVIS X Scoped Automation in Settings.",
                actionId = "accessibility_tap_text",
                evidence = "service_disabled"
            )
        return service.executeTapText(params["text"].orEmpty())
    }
}
