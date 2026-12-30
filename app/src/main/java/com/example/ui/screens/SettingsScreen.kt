package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.AccentPreset
import com.example.core.AiBackendMode
import com.example.core.DeviceStatusSnapshot
import com.example.core.GatewayProvider
import com.example.core.JarvisIdentity
import com.example.core.UserPreferences
import com.example.core.toPreviewColor
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.cloud.signOutGoogle
import com.example.ui.components.CreatorBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    status: DeviceStatusSnapshot,
    signedInUserEmail: String?,
    syncMessage: String?,
    dataMessage: String?,
    isSyncing: Boolean,
    onSelectAccent: (AccentPreset) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onSelectAiMode: (AiBackendMode) -> Unit,
    onSaveGateway: (String, GatewayProvider) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSaveWakePhrase: (String) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotifPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onExportData: () -> Unit,
    onClearConversations: () -> Unit,
    onClearLogs: () -> Unit,
    onAuthChanged: () -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var gatewayInput by remember(preferences.gatewayUrl) { mutableStateOf(preferences.gatewayUrl) }
    var selectedProvider by remember(preferences.gatewayProvider) { mutableStateOf(preferences.gatewayProvider) }
    var wakePhraseInput by remember(preferences.wakePhrase) { mutableStateOf(preferences.wakePhrase) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Settings & Privacy",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "AI engine, permissions, wake listener, and optional cloud sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Appearance
            item {
                SectionHeader(title = "Appearance")
            }
            item {
                GlassCard {
                    Text("Accent Palette", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AccentPreset.entries) { preset ->
                            val selected = preferences.accentPreset == preset
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) preset.toPreviewColor() else ObsidianBorder
                                ),
                                modifier = Modifier.clickable { onSelectAccent(preset) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(preset.toPreviewColor())
                                    )
                                    Text(
                                        text = preset.displayName,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduced Motion", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Pause continuous core orbital rotation to save battery",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.reducedMotion,
                            onCheckedChange = onToggleReducedMotion
                        )
                    }
                }
            }

            // AI Engine
            item {
                SectionHeader(title = "AI Engine")
            }
            item {
                GlassCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiBackendMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.aiBackendMode == mode,
                                onClick = { onSelectAiMode(mode) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (preferences.aiBackendMode == AiBackendMode.BUILTIN_GEMINI) {
                        Text(
                            text = "Connected directly through Firebase AI Logic with App Check attestation. Zero provider API keys are stored in the APK.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Optional Phase 2 HTTPS gateway (/v1/chat/completions). Keep all provider API keys on your server.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = gatewayInput,
                            onValueChange = { gatewayInput = it },
                            label = { Text("HTTPS Gateway URL") },
                            placeholder = { Text("https://your-gateway.example") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(GatewayProvider.entries) { provider ->
                                FilterChip(
                                    selected = selectedProvider == provider,
                                    onClick = { selectedProvider = provider },
                                    label = { Text(provider.label) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onSaveGateway(gatewayInput, selectedProvider) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Gateway Settings")
                        }
                    }
                }
            }

            // Voice & Wake-Word Foreground Service
            item {
                SectionHeader(title = "Voice & Wake-Word Service")
            }
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Speak Replies (TTS)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Read assistant responses aloud automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.autoSpeakReplies,
                            onCheckedChange = onToggleAutoSpeak
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = if (status.wakeServiceRunning) StatusSuccess else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Persistent Wake-Word Service", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Foreground microphone notification • uses battery",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = status.wakeServiceRunning,
                            onCheckedChange = onToggleWakeWord,
                            modifier = Modifier.testTag("settings_wake_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = wakePhraseInput,
                            onValueChange = { wakePhraseInput = it },
                            label = { Text("Wake Phrase") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onSaveWakePhrase(wakePhraseInput) }) {
                            Text("Save")
                        }
                    }
                }
            }

            // Permissions Center
            item {
                SectionHeader(title = "Permissions Center")
            }
            item {
                GlassCard {
                    PermissionRow(
                        icon = Icons.Rounded.Mic,
                        title = "Microphone",
                        subtitle = "Needed for push-to-talk and wake-word listening",
                        granted = status.micPermissionGranted,
                        actionLabel = "Grant",
                        onAction = onRequestMicPermission
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PermissionRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Displays persistent wake listener and workflow results",
                        granted = status.notificationsGranted,
                        actionLabel = "Allow",
                        onAction = onRequestNotifPermission
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PermissionRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Scoped Accessibility",
                        subtitle = "Opt-in control for navigation, scroll, and confirmed taps",
                        granted = status.accessibilityEnabled,
                        actionLabel = "Open",
                        onAction = onOpenAccessibilitySettings
                    )
                }
            }

            // Optional Cloud Sync
            item {
                SectionHeader(title = "Optional Cloud Sync")
            }
            item {
                GlassCard(
                    borderColor = if (signedInUserEmail != null) StatusSuccess.copy(alpha = 0.5f) else ObsidianBorder
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (signedInUserEmail != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (signedInUserEmail != null) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (signedInUserEmail != null) "Signed in" else "Local-only mode active",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = signedInUserEmail ?: "Sign in with Google to optionally back up workflows, chat summaries, and audit logs to private Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    authError?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = StatusError)
                    }
                    syncMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (signedInUserEmail == null) {
                        Button(
                            onClick = {
                                authLoading = true
                                authError = null
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        authLoading = false
                                        onAuthChanged()
                                    },
                                    onAuthError = { msg ->
                                        authLoading = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { authLoading = false }
                                )
                            },
                            enabled = !authLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_signin_button")
                        ) {
                            if (authLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Sign in with Google")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Now")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    signOutGoogle(credentialManager, scope) {
                                        onAuthChanged()
                                    }
                                }
                            ) {
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }

            // Local Data Controls
            item {
                SectionHeader(title = "Local Data Controls")
            }
            item {
                GlassCard {
                    dataMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusSuccess)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = onExportData,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Data as JSON")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClearConversations,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear Chats", color = StatusError)
                        }
                        OutlinedButton(
                            onClick = onClearLogs,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear Logs", color = StatusError)
                        }
                    }
                }
            }

            // About & Creator Credit
            item {
                SectionHeader(title = "About ${JarvisIdentity.APP_NAME}")
            }
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(JarvisIdentity.APP_NAME, style = MaterialTheme.typography.titleLarge)
                            Text(
                                JarvisIdentity.TAGLINE,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = "v1.0", dotColor = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Created by ${JarvisIdentity.CREATOR_NAME}. Built with strict permission transparency, real Android APIs, and zero embedded provider secrets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    CreatorBadge()
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) StatusSuccess else StatusWarning,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            StatusPill(label = "ACTIVE", dotColor = StatusSuccess)
        } else {
            OutlinedButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
