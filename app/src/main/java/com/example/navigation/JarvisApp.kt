package com.example.navigation

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.ActionProposal
import com.example.core.AppContainer
import com.example.core.CoreState
import com.example.core.RiskLevel
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.JarvisXTheme
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.viewmodel.AppsViewModel
import com.example.viewmodel.AssistantViewModel
import com.example.viewmodel.AutomationViewModel
import com.example.viewmodel.SettingsViewModel
import com.example.voice.VoiceCommandBus
import com.example.voice.WakeWordForegroundService
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID

enum class JarvisTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    ASSISTANT("assistant", R.string.nav_assistant, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    AUTOMATION("automation", R.string.nav_automation, Icons.Filled.AutoMode, Icons.Outlined.AutoMode),
    APPS("apps", R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun JarvisApp(
    container: AppContainer,
    incomingVoiceCommand: String?,
    onIncomingVoiceCommandConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val assistantVm: AssistantViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AssistantViewModel(container) }
        }
    )
    val automationVm: AutomationViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AutomationViewModel(context.applicationContext, container) }
        }
    )
    val appsVm: AppsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AppsViewModel(container) }
        }
    )
    val settingsVm: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(context.applicationContext, container) }
        }
    )

    val preferences by assistantVm.preferences.collectAsStateWithLifecycle()
    val assistantState by assistantVm.uiState.collectAsStateWithLifecycle()
    val conversations by assistantVm.conversations.collectAsStateWithLifecycle()
    val aiCoreState by assistantVm.coreState.collectAsStateWithLifecycle()

    val workflows by automationVm.workflows.collectAsStateWithLifecycle()
    val auditLogs by automationVm.auditLogs.collectAsStateWithLifecycle()
    val outcomeFilter by automationVm.selectedOutcomeFilter.collectAsStateWithLifecycle()
    val autoFeedback by automationVm.feedbackMessage.collectAsStateWithLifecycle()

    val visibleApps by appsVm.apps.collectAsStateWithLifecycle()
    val appsQuery by appsVm.searchQuery.collectAsStateWithLifecycle()
    val appsBanner by appsVm.statusBanner.collectAsStateWithLifecycle()

    val syncMessage by settingsVm.syncMessage.collectAsStateWithLifecycle()
    val dataMessage by settingsVm.dataMessage.collectAsStateWithLifecycle()
    val isSyncing by settingsVm.isSyncing.collectAsStateWithLifecycle()

    val isListening by container.voiceEngine.isListening.collectAsStateWithLifecycle()
    val isSpeaking by container.voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by container.voiceEngine.partialTranscript.collectAsStateWithLifecycle()
    val voiceAudioLevel by container.voiceEngine.audioLevel.collectAsStateWithLifecycle()
    val voiceError by container.voiceEngine.lastError.collectAsStateWithLifecycle()

    val wakeRunning by WakeWordForegroundService.isRunning.collectAsStateWithLifecycle()
    val wakeStatus by VoiceCommandBus.wakeStatus.collectAsStateWithLifecycle()
    val lastHeard by VoiceCommandBus.lastHeard.collectAsStateWithLifecycle()
    val wakeRms by VoiceCommandBus.wakeRms.collectAsStateWithLifecycle()
    val torchEnabled by container.statusMonitor.torchEnabled.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(JarvisTab.HOME) }
    var deviceStatus by remember { mutableStateOf(container.statusMonitor.snapshot()) }
    var prefillPrompt by remember { mutableStateOf<String?>(null) }
    var showWakeDisclosureDialog by remember { mutableStateOf(false) }
    var showMicRationaleDialog by remember { mutableStateOf(false) }
    var pendingStartWakeAfterMic by remember { mutableStateOf(false) }
    var pendingStartVoiceAfterMic by remember { mutableStateOf(false) }
    var signedInEmail by remember { mutableStateOf(Firebase.auth.currentUser?.email) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            signedInEmail = auth.currentUser?.email
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(wakeRunning, torchEnabled) {
        deviceStatus = container.statusMonitor.snapshot()
    }

    LaunchedEffect(voiceError) {
        voiceError?.let {
            snackbarHostState.showSnackbar(it)
            container.voiceEngine.clearError()
        }
    }

    // Listen to wake-word foreground service commands
    LaunchedEffect(Unit) {
        VoiceCommandBus.commands.collectLatest { event ->
            currentTab = JarvisTab.ASSISTANT
            assistantVm.sendMessage(event.commandText, source = "voice_wake")
        }
    }

    LaunchedEffect(incomingVoiceCommand) {
        if (!incomingVoiceCommand.isNullOrBlank()) {
            currentTab = JarvisTab.ASSISTANT
            assistantVm.sendMessage(incomingVoiceCommand, source = "voice_wake")
            onIncomingVoiceCommandConsumed()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        deviceStatus = container.statusMonitor.snapshot()
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "Notification permission enabled." else "Notifications denied; persistent alerts may be hidden."
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        deviceStatus = container.statusMonitor.snapshot()
        if (granted) {
            if (pendingStartWakeAfterMic) {
                pendingStartWakeAfterMic = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !container.statusMonitor.isNotificationPermissionGranted()
                ) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                settingsVm.setWakeWordEnabled(true, preferences.wakePhrase)
            }
            if (pendingStartVoiceAfterMic) {
                pendingStartVoiceAfterMic = false
                currentTab = JarvisTab.ASSISTANT
                container.voiceEngine.startListening { spoken ->
                    assistantVm.sendMessage(spoken, source = "voice_ptt")
                }
            }
        } else {
            pendingStartWakeAfterMic = false
            pendingStartVoiceAfterMic = false
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission is required for voice commands.")
            }
        }
    }

    fun triggerVoicePushToTalk() {
        if (isListening) {
            container.voiceEngine.stopListening()
            return
        }
        if (!container.statusMonitor.isMicPermissionGranted()) {
            pendingStartVoiceAfterMic = true
            pendingStartWakeAfterMic = false
            showMicRationaleDialog = true
            return
        }
        currentTab = JarvisTab.ASSISTANT
        container.voiceEngine.startListening { spoken ->
            assistantVm.sendMessage(spoken, source = "voice_ptt")
        }
    }

    fun handleWakeToggle(enable: Boolean) {
        if (!enable) {
            settingsVm.setWakeWordEnabled(false, preferences.wakePhrase)
            return
        }
        showWakeDisclosureDialog = true
    }

    val effectiveCoreState = when {
        isListening -> CoreState.LISTENING
        isSpeaking -> CoreState.SPEAKING
        else -> aiCoreState
    }

    val effectiveAudioLevel = if (isListening) voiceAudioLevel else if (wakeRunning) wakeRms else 0f

    if (currentTab != JarvisTab.HOME) {
        BackHandler { currentTab = JarvisTab.HOME }
    }

    JarvisXTheme(accentPreset = preferences.accentPreset) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            JarvisTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = ObsidianSurface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            JarvisTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            JarvisTab.HOME -> HomeScreen(
                                coreState = effectiveCoreState,
                                audioLevel = effectiveAudioLevel,
                                reducedMotion = preferences.reducedMotion,
                                status = deviceStatus,
                                wakeStatus = wakeStatus,
                                lastHeard = lastHeard,
                                recentLog = auditLogs.firstOrNull(),
                                onRefreshStatus = {
                                    deviceStatus = container.statusMonitor.snapshot()
                                },
                                onToggleTorch = {
                                    scope.launch {
                                        val proposal = ActionProposal(
                                            id = UUID.randomUUID().toString(),
                                            actionId = "toggle_flashlight",
                                            title = "Toggle Flashlight",
                                            summary = "Switch torch via CameraManager",
                                            params = mapOf("state" to "toggle"),
                                            riskLevel = RiskLevel.LOW
                                        )
                                        val res = container.actionPolicyEngine.execute(
                                            proposal = proposal,
                                            source = "quick_action",
                                            confirmedByUser = true
                                        )
                                        deviceStatus = container.statusMonitor.snapshot()
                                        snackbarHostState.showSnackbar(res.message)
                                    }
                                },
                                onOpenAssistant = { currentTab = JarvisTab.ASSISTANT },
                                onStartVoiceCommand = { triggerVoicePushToTalk() },
                                onToggleWakeService = { handleWakeToggle(it) },
                                onOpenSettingsPanel = { panel ->
                                    scope.launch {
                                        val proposal = ActionProposal(
                                            id = UUID.randomUUID().toString(),
                                            actionId = "open_settings",
                                            title = "Open $panel Settings",
                                            summary = "Navigate to Android $panel settings panel",
                                            params = mapOf("panel" to panel),
                                            riskLevel = RiskLevel.LOW
                                        )
                                        container.actionPolicyEngine.execute(
                                            proposal = proposal,
                                            source = "quick_action",
                                            confirmedByUser = true
                                        )
                                    }
                                },
                                onOpenApps = { currentTab = JarvisTab.APPS },
                                onOpenAutomation = { currentTab = JarvisTab.AUTOMATION }
                            )

                            JarvisTab.ASSISTANT -> AssistantScreen(
                                uiState = assistantState,
                                preferences = preferences,
                                conversations = conversations,
                                isListening = isListening,
                                isSpeaking = isSpeaking,
                                partialTranscript = partialTranscript,
                                prefillPrompt = prefillPrompt,
                                onPrefillConsumed = { prefillPrompt = null },
                                onSendMessage = { assistantVm.sendMessage(it) },
                                onStopGeneration = { assistantVm.stopGeneration() },
                                onRetryLast = { assistantVm.retryLast() },
                                onSelectModelTier = { assistantVm.setModelTier(it) },
                                onToggleDeepThinking = { assistantVm.toggleDeepThinking(it) },
                                onSelectConversation = { assistantVm.selectConversation(it) },
                                onNewConversation = { assistantVm.startNewConversation() },
                                onDeleteConversation = { assistantVm.deleteConversation(it) },
                                onSearchMessages = { assistantVm.updateSearchQuery(it) },
                                onVoiceButtonClick = { triggerVoicePushToTalk() },
                                onSpeakMessage = { assistantVm.speakMessage(it) },
                                onStopSpeaking = { assistantVm.stopSpeaking() },
                                onExecuteProposal = { msgId, prop ->
                                    assistantVm.requestExecuteProposal(msgId, prop)
                                },
                                onCancelProposal = { msgId, prop ->
                                    assistantVm.dismissConfirmation(msgId, prop)
                                }
                            )

                            JarvisTab.AUTOMATION -> AutomationScreen(
                                workflows = workflows,
                                auditLogs = auditLogs,
                                selectedFilter = outcomeFilter,
                                feedbackMessage = autoFeedback,
                                onSelectFilter = { automationVm.setOutcomeFilter(it) },
                                onCreateWorkflow = { name, desc, schedule, steps ->
                                    automationVm.createWorkflow(name, desc, schedule, steps)
                                },
                                onToggleWorkflow = { wf, en ->
                                    automationVm.toggleWorkflowEnabled(wf, en)
                                },
                                onRunWorkflow = { automationVm.runWorkflowNow(it) },
                                onDeleteWorkflow = { automationVm.deleteWorkflow(it) },
                                onClearLogs = { automationVm.clearAuditLogs() }
                            )

                            JarvisTab.APPS -> AppsScreen(
                                apps = visibleApps,
                                searchQuery = appsQuery,
                                statusBanner = appsBanner,
                                onSearchChange = { appsVm.updateSearch(it) },
                                onRefresh = { appsVm.refreshApps() },
                                onLaunchApp = { appsVm.launchApp(it) },
                                onAskAboutApp = { app ->
                                    prefillPrompt = "Open ${app.label}"
                                    currentTab = JarvisTab.ASSISTANT
                                }
                            )

                            JarvisTab.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                status = deviceStatus,
                                signedInUserEmail = signedInEmail,
                                syncMessage = syncMessage,
                                dataMessage = dataMessage,
                                isSyncing = isSyncing,
                                onSelectAccent = { settingsVm.setAccentPreset(it) },
                                onToggleReducedMotion = { settingsVm.setReducedMotion(it) },
                                onSelectAiMode = { settingsVm.setAiBackendMode(it) },
                                onSaveGateway = { url, prov -> settingsVm.saveGatewayConfig(url, prov) },
                                onToggleAutoSpeak = { settingsVm.setAutoSpeak(it) },
                                onToggleWakeWord = { handleWakeToggle(it) },
                                onSaveWakePhrase = { settingsVm.setWakePhrase(it) },
                                onRequestMicPermission = {
                                    pendingStartVoiceAfterMic = false
                                    pendingStartWakeAfterMic = false
                                    showMicRationaleDialog = true
                                },
                                onRequestNotifPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onOpenAccessibilitySettings = {
                                    try {
                                        context.startActivity(
                                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    } catch (_: Exception) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Unable to open Accessibility settings.")
                                        }
                                    }
                                },
                                onExportData = { settingsVm.exportData() },
                                onClearConversations = { settingsVm.clearAllConversations() },
                                onClearLogs = { settingsVm.clearAllAuditLogs() },
                                onAuthChanged = {
                                    signedInEmail = Firebase.auth.currentUser?.email
                                },
                                onSyncNow = { settingsVm.syncNow() }
                            )
                        }
                    }
                }
            }
        }

        // Plain-language Microphone Permission Rationale
        if (showMicRationaleDialog) {
            AlertDialog(
                onDismissRequest = {
                    showMicRationaleDialog = false
                    pendingStartVoiceAfterMic = false
                    pendingStartWakeAfterMic = false
                },
                containerColor = ObsidianElevated,
                title = { Text("Microphone Permission") },
                text = {
                    Text(
                        "JARVIS X uses Android's SpeechRecognizer API only when you press the mic button or explicitly enable the optional Wake-Word foreground service. Audio is never captured covertly."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showMicRationaleDialog = false
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    ) {
                        Text("Allow Microphone")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showMicRationaleDialog = false
                            pendingStartVoiceAfterMic = false
                            pendingStartWakeAfterMic = false
                        }
                    ) {
                        Text("Not Now")
                    }
                }
            )
        }

        // Wake-Word Foreground Service Transparency Disclosure
        if (showWakeDisclosureDialog) {
            AlertDialog(
                onDismissRequest = { showWakeDisclosureDialog = false },
                containerColor = ObsidianElevated,
                title = { Text("Enable Wake-Word Listener?") },
                text = {
                    Column {
                        Text("This optional persistent foreground service runs Android's SpeechRecognizer in a loop to listen for \"${preferences.wakePhrase}\".")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "• Shows a permanent microphone notification with Stop & Listen Now buttons.\n• Increases battery usage while active.\n• Android battery optimization may pause it in deep sleep.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showWakeDisclosureDialog = false
                            if (!container.statusMonitor.isMicPermissionGranted()) {
                                pendingStartWakeAfterMic = true
                                pendingStartVoiceAfterMic = false
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !container.statusMonitor.isNotificationPermissionGranted()
                                ) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                settingsVm.setWakeWordEnabled(true, preferences.wakePhrase)
                            }
                        }
                    ) {
                        Text("Start Listener")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showWakeDisclosureDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Global Action Confirmation Policy Gate
        assistantState.pendingConfirmation?.let { (messageId, proposal) ->
            AlertDialog(
                onDismissRequest = { assistantVm.dismissConfirmation(messageId, proposal) },
                containerColor = ObsidianElevated,
                title = { Text("Confirm Action (${proposal.riskLevel.label})") },
                text = {
                    Column {
                        Text(proposal.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(proposal.summary, style = MaterialTheme.typography.bodyMedium)
                        if (proposal.params.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = proposal.params.entries.joinToString("\n") { "${it.key}: ${it.value}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { assistantVm.confirmAndExecute(messageId, proposal, confirmedByUser = true) },
                        modifier = Modifier.testTag("dialog_confirm_action_button")
                    ) {
                        Text("Approve & Run")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { assistantVm.dismissConfirmation(messageId, proposal) },
                        modifier = Modifier.testTag("dialog_cancel_action_button")
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
