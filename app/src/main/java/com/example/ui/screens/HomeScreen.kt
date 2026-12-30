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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CoreState
import com.example.core.DeviceStatusSnapshot
import com.example.core.JarvisIdentity
import com.example.data.local.AuditLogEntity
import com.example.ui.components.CreatorBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.JarvisCoreOrb
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryTile
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    coreState: CoreState,
    audioLevel: Float,
    reducedMotion: Boolean,
    status: DeviceStatusSnapshot,
    wakeStatus: String,
    lastHeard: String,
    recentLog: AuditLogEntity?,
    onRefreshStatus: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenAssistant: () -> Unit,
    onStartVoiceCommand: () -> Unit,
    onToggleWakeService: (Boolean) -> Unit,
    onOpenSettingsPanel: (String) -> Unit,
    onOpenApps: () -> Unit,
    onOpenAutomation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stateColor = when (coreState) {
        CoreState.IDLE -> MaterialTheme.colorScheme.primary
        CoreState.LISTENING -> StatusInfo
        CoreState.THINKING -> MaterialTheme.colorScheme.secondary
        CoreState.SPEAKING -> MaterialTheme.colorScheme.tertiary
        CoreState.EXECUTING -> StatusWarning
        CoreState.SUCCESS -> StatusSuccess
        CoreState.ERROR -> StatusError
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = JarvisIdentity.APP_NAME,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = JarvisIdentity.TAGLINE,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(label = coreState.label, dotColor = stateColor)
                        IconButton(
                            onClick = onRefreshStatus,
                            modifier = Modifier.testTag("home_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh device status",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Hero Animated Neural Core Card
            item {
                GlassCard(
                    borderColor = stateColor.copy(alpha = 0.55f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        JarvisCoreOrb(
                            coreState = coreState,
                            audioLevel = audioLevel,
                            reducedMotion = reducedMotion,
                            size = 186.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when (coreState) {
                                CoreState.IDLE -> "Systems Ready • Standing By"
                                CoreState.LISTENING -> "Listening for voice command..."
                                CoreState.THINKING -> "Reasoning with Gemini..."
                                CoreState.SPEAKING -> "Speaking response..."
                                CoreState.EXECUTING -> "Executing validated action..."
                                CoreState.SUCCESS -> "Action completed"
                                CoreState.ERROR -> "Attention required"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onStartVoiceCommand,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Speak")
                            }
                            OutlinedButton(
                                onClick = onOpenAssistant,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Command")
                            }
                        }
                    }
                }
            }

            // Wake-Word Persistent Foreground Listener Card
            item {
                GlassCard(
                    borderColor = if (status.wakeServiceRunning) StatusSuccess.copy(alpha = 0.55f) else ObsidianBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = if (status.wakeServiceRunning) StatusSuccess else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Wake-Word Listener",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = wakeStatus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (status.wakeServiceRunning) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = status.wakeServiceRunning,
                            onCheckedChange = onToggleWakeService,
                            modifier = Modifier.testTag("home_wake_switch")
                        )
                    }
                    if (lastHeard.isNotBlank() && status.wakeServiceRunning) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Last heard: \"$lastHeard\"",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Live Device Telemetry (100% Real APIs)
            item {
                SectionHeader(title = "Device Telemetry")
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryTile(
                            icon = if (status.batteryCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                            title = "Battery",
                            value = status.batteryPercent?.let { "$it%" } ?: "Unavailable",
                            subtitle = when {
                                status.batteryPercent == null -> "API unavailable"
                                status.batteryCharging -> "Charging"
                                else -> "Discharging"
                            },
                            accentColor = when {
                                status.batteryPercent == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                status.batteryPercent <= 20 -> StatusWarning
                                else -> StatusSuccess
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            icon = if (status.networkConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            title = "Network",
                            value = status.networkLabel,
                            subtitle = if (status.networkConnected) "Connected" else "No active link",
                            accentColor = if (status.networkConnected) MaterialTheme.colorScheme.primary else StatusWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryTile(
                            icon = if (status.micPermissionGranted) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            title = "Voice Engine",
                            value = if (status.micPermissionGranted) "Ready" else "Setup Needed",
                            subtitle = if (status.speechRecognitionAvailable) "SpeechRecognizer OK" else "Unavailable",
                            accentColor = if (status.micPermissionGranted && status.speechRecognitionAvailable) StatusInfo else StatusWarning,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Accessibility",
                            value = if (status.accessibilityEnabled) "Enabled" else "Off",
                            subtitle = if (status.accessibilityEnabled) "Scoped control active" else "Opt-in via Settings",
                            accentColor = if (status.accessibilityEnabled) StatusSuccess else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions
            item {
                SectionHeader(title = "Quick Actions")
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = if (status.torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        label = when {
                            !status.torchAvailable -> "No Flash"
                            status.torchEnabled -> "Torch ON"
                            else -> "Torch OFF"
                        },
                        accent = if (status.torchEnabled) StatusWarning else MaterialTheme.colorScheme.primary,
                        enabled = status.torchAvailable,
                        onClick = onToggleTorch,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_torch_button")
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Settings,
                        label = "Wi-Fi",
                        accent = MaterialTheme.colorScheme.primary,
                        enabled = true,
                        onClick = { onOpenSettingsPanel("wifi") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_wifi_button")
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Apps,
                        label = "${status.visibleAppCount} Apps",
                        accent = MaterialTheme.colorScheme.secondary,
                        enabled = true,
                        onClick = onOpenApps,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_apps_button")
                    )
                }
            }

            // Latest Audit Activity
            item {
                SectionHeader(
                    title = "Recent Activity",
                    trailing = {
                        OutlinedButton(onClick = onOpenAutomation) {
                            Text("Audit Log")
                        }
                    }
                )
            }

            item {
                GlassCard {
                    if (recentLog == null) {
                        Text(
                            text = "No actions executed yet. Ask JARVIS X to open an app, toggle flashlight, or set a timer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = recentLog.targetSummary,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                label = recentLog.outcome.uppercase(),
                                dotColor = when (recentLog.outcome) {
                                    "succeeded" -> StatusSuccess
                                    "failed", "denied" -> StatusError
                                    else -> StatusWarning
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = recentLog.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${fmt.format(Date(recentLog.timestamp))} • ${recentLog.source}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Footer attribution badge
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CreatorBadge()
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface.copy(alpha = if (enabled) 0.9f else 0.45f),
        border = BorderStroke(1.dp, if (enabled) accent.copy(alpha = 0.35f) else ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
