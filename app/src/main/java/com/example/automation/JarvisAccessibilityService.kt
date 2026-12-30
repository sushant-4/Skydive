package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.core.ActionExecutionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class JarvisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceRef = WeakReference(this)
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Scoped automation only: JARVIS X does not silently inspect, record, or transmit screen events.
    }

    override fun onInterrupt() {
        // Nothing queued in background.
    }

    override fun onDestroy() {
        _isConnected.value = false
        serviceRef = null
        super.onDestroy()
    }

    fun executeGlobal(command: String): ActionExecutionResult {
        val normalized = command.trim().uppercase()
        val actionId = when (normalized) {
            "BACK" -> GLOBAL_ACTION_BACK
            "HOME" -> GLOBAL_ACTION_HOME
            "RECENTS" -> GLOBAL_ACTION_RECENTS
            "NOTIFICATIONS" -> GLOBAL_ACTION_NOTIFICATIONS
            "QUICK_SETTINGS" -> GLOBAL_ACTION_QUICK_SETTINGS
            "LOCK_SCREEN" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                GLOBAL_ACTION_LOCK_SCREEN
            } else {
                return ActionExecutionResult(
                    succeeded = false,
                    message = "Lock screen action requires Android 9 (API 28) or newer.",
                    actionId = "accessibility_global"
                )
            }
            else -> return ActionExecutionResult(
                succeeded = false,
                message = "Unsupported global action: $command",
                actionId = "accessibility_global"
            )
        }
        val ok = performGlobalAction(actionId)
        return ActionExecutionResult(
            succeeded = ok,
            message = if (ok) "Executed system action: $normalized" else "Android declined global action: $normalized",
            actionId = "accessibility_global",
            evidence = "performGlobalAction($normalized)=$ok"
        )
    }

    fun executeScroll(direction: String): ActionExecutionResult {
        val root = rootInActiveWindow ?: return ActionExecutionResult(
            succeeded = false,
            message = "No active window available to scroll.",
            actionId = "accessibility_scroll"
        )
        if (containsPasswordFocus(root)) {
            return ActionExecutionResult(
                succeeded = false,
                message = "Refused: active screen contains a focused password field.",
                actionId = "accessibility_scroll",
                evidence = "blocked_secure_surface"
            )
        }
        val action = if (direction.equals("backward", ignoreCase = true) || direction.equals("up", ignoreCase = true)) {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        }
        val scrollable = findFirstScrollable(root)
        val ok = scrollable?.performAction(action) ?: false
        return ActionExecutionResult(
            succeeded = ok,
            message = if (ok) "Scrolled $direction on active view." else "No scrollable view responded to $direction.",
            actionId = "accessibility_scroll",
            evidence = "scrollableFound=${scrollable != null}, ok=$ok"
        )
    }

    fun executeTapText(targetText: String): ActionExecutionResult {
        val query = targetText.trim()
        if (query.isBlank()) {
            return ActionExecutionResult(
                succeeded = false,
                message = "Target text label cannot be empty.",
                actionId = "accessibility_tap_text"
            )
        }
        val root = rootInActiveWindow ?: return ActionExecutionResult(
            succeeded = false,
            message = "No active window available to inspect.",
            actionId = "accessibility_tap_text"
        )
        if (containsPasswordFocus(root)) {
            return ActionExecutionResult(
                succeeded = false,
                message = "Refused: password or secure input is currently focused.",
                actionId = "accessibility_tap_text",
                evidence = "blocked_secure_surface"
            )
        }
        val match = findClickableNodeByText(root, query) ?: return ActionExecutionResult(
            succeeded = false,
            message = "Could not find a visible non-password element labeled \"$query\".",
            actionId = "accessibility_tap_text",
            evidence = "node_not_found"
        )
        val ok = match.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return ActionExecutionResult(
            succeeded = ok,
            message = if (ok) "Tapped \"$query\"." else "Matched element \"$query\" refused click action.",
            actionId = "accessibility_tap_text",
            evidence = "clicked=$ok"
        )
    }

    private fun containsPasswordFocus(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        if (node.isPassword && (node.isFocused || node.isAccessibilityFocused)) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (containsPasswordFocus(child)) return true
        }
        return false
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null || node.isPassword) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstScrollable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun findClickableNodeByText(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null || node.isPassword) return null
        val textMatch = node.text?.toString()?.contains(query, ignoreCase = true) == true
        val descMatch = node.contentDescription?.toString()?.contains(query, ignoreCase = true) == true
        if (textMatch || descMatch) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable && !current.isPassword) return current
                current = current.parent
            }
        }
        for (i in 0 until node.childCount) {
            val found = findClickableNodeByText(node.getChild(i), query)
            if (found != null) return found
        }
        return null
    }

    companion object {
        private var serviceRef: WeakReference<JarvisAccessibilityService>? = null
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun activeInstance(): JarvisAccessibilityService? = serviceRef?.get()
    }
}
