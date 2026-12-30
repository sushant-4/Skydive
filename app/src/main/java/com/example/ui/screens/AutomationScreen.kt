package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.automation.ActionRegistry
import com.example.automation.WorkflowStep
import com.example.data.local.AuditLogEntity
import com.example.data.local.WorkflowEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutomationScreen(
    workflows: List<WorkflowEntity>,
    auditLogs: List<AuditLogEntity>,
    selectedFilter: String,
    feedbackMessage: String?,
    onSelectFilter: (String) -> Unit,
    onCreateWorkflow: (String, String, Int, List<WorkflowStep>) -> Unit,
    onToggleWorkflow: (WorkflowEntity, Boolean) -> Unit,
    onRunWorkflow: (WorkflowEntity) -> Unit,
    onDeleteWorkflow: (WorkflowEntity) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var showBuilderDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (activeTab == 0) {
                FloatingActionButton(
                    onClick = { showBuilderDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_workflow_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create workflow")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "Automation Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Scheduled WorkManager routines & verifiable audit trail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = ObsidianSurface
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Workflows (${workflows.size})") },
                        icon = { Icon(Icons.Rounded.AutoMode, contentDescription = null) }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Audit Log (${auditLogs.size})") },
                        icon = { Icon(Icons.Rounded.History, contentDescription = null) }
                    )
                }

                feedbackMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (activeTab == 0) {
                    WorkflowsTabContent(
                        workflows = workflows,
                        onToggle = onToggleWorkflow,
                        onRun = onRunWorkflow,
                        onDelete = onDeleteWorkflow
                    )
                } else {
                    AuditLogTabContent(
                        logs = auditLogs,
                        selectedFilter = selectedFilter,
                        onSelectFilter = onSelectFilter,
                        onClearLogs = onClearLogs
                    )
                }
            }
        }
    }

    if (showBuilderDialog) {
        WorkflowBuilderDialog(
            onDismiss = { showBuilderDialog = false },
            onSave = { name, desc, scheduleMins, steps ->
                onCreateWorkflow(name, desc, scheduleMins, steps)
                showBuilderDialog = false
            }
        )
    }
}

@Composable
private fun WorkflowsTabContent(
    workflows: List<WorkflowEntity>,
    onToggle: (WorkflowEntity, Boolean) -> Unit,
    onRun: (WorkflowEntity) -> Unit,
    onDelete: (WorkflowEntity) -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (workflows.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "No workflows yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap + to chain real Android actions like toggling flashlight, opening settings panels, or launching apps—manually or on a WorkManager schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(workflows, key = { it.id }) { wf ->
            val steps = remember(wf.stepsJson) { WorkflowStep.listFromJson(wf.stepsJson) }
            GlassCard(
                borderColor = if (wf.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else ObsidianBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = wf.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (wf.description.isNotBlank()) {
                            Text(
                                text = wf.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = wf.enabled,
                        onCheckedChange = { onToggle(wf, it) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = "${steps.size} STEP${if (steps.size == 1) "" else "S"}",
                        dotColor = MaterialTheme.colorScheme.primary
                    )
                    StatusPill(
                        label = if (wf.scheduleMinutes >= 15) "EVERY ${wf.scheduleMinutes}M" else "MANUAL",
                        dotColor = if (wf.scheduleMinutes >= 15) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                wf.lastRunAt?.let { ts ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Last run ${timeFmt.format(Date(ts))}: ${wf.lastStatus.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onRun(wf) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Run Now")
                    }
                    OutlinedButton(onClick = { onDelete(wf) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete workflow",
                            tint = StatusError,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditLogTabContent(
    logs: List<AuditLogEntity>,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    onClearLogs: () -> Unit
) {
    val filters = listOf("ALL", "succeeded", "failed", "cancelled", "denied", "awaiting")
    val filtered = if (selectedFilter == "ALL") logs else logs.filter {
        it.outcome.equals(selectedFilter, ignoreCase = true)
    }
    val fmt = remember { SimpleDateFormat("MMM d HH:mm:ss", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filters) { f ->
                    FilterChip(
                        selected = selectedFilter == f,
                        onClick = { onSelectFilter(f) },
                        label = { Text(f.uppercase()) }
                    )
                }
            }
            if (logs.isNotEmpty()) {
                IconButton(onClick = onClearLogs) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear audit logs",
                        tint = StatusError
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No audit records match this filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(filtered, key = { it.id }) { log ->
                val color = when (log.outcome.lowercase()) {
                    "succeeded" -> StatusSuccess
                    "failed", "denied" -> StatusError
                    "awaiting" -> StatusWarning
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = log.targetSummary,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(label = log.outcome.uppercase(), dotColor = color)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = log.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${fmt.format(Date(log.timestamp))} • ${log.actionId} • ${log.source} • risk:${log.riskLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowBuilderDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int, List<WorkflowStep>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var scheduleMinutes by remember { mutableIntStateOf(0) }
    val steps = remember { mutableStateListOf<WorkflowStep>() }

    val availableActions = ActionRegistry.allActions.filter {
        it.id in setOf("toggle_flashlight", "open_settings", "open_app", "get_device_status", "set_alarm", "set_timer", "accessibility_global")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        title = { Text("New Workflow") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Workflow Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Schedule", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0 to "Manual", 15 to "15m", 60 to "1h", 360 to "6h", 1440 to "Daily")) { (mins, label) ->
                        FilterChip(
                            selected = scheduleMinutes == mins,
                            onClick = { scheduleMinutes = mins },
                            leadingIcon = if (mins >= 15) {
                                { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            label = { Text(label) }
                        )
                    }
                }

                Text("Add Real Action Steps", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                availableActions.forEach { spec ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text(spec.id, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(
                                onClick = {
                                    steps.add(
                                        WorkflowStep(
                                            actionId = spec.id,
                                            title = spec.displayName,
                                            params = spec.defaultParams
                                        )
                                    )
                                }
                            ) {
                                Text("+ Add")
                            }
                        }
                    }
                }

                if (steps.isNotEmpty()) {
                    Text(
                        text = "Selected Steps (${steps.size}): ${steps.joinToString(" → ") { it.title }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusSuccess
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, description, scheduleMinutes, steps.toList()) },
                enabled = name.isNotBlank() && steps.isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
