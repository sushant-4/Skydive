package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.automation.WorkflowStep
import com.example.automation.WorkflowWorker
import com.example.core.AppContainer
import com.example.data.local.AuditLogEntity
import com.example.data.local.WorkflowEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class AutomationViewModel(
    private val context: Context,
    private val container: AppContainer
) : ViewModel() {

    private val repository = container.repository

    val workflows: StateFlow<List<WorkflowEntity>> = repository.observeWorkflows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedOutcomeFilter = MutableStateFlow("ALL")
    val selectedOutcomeFilter: StateFlow<String> = _selectedOutcomeFilter.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun setOutcomeFilter(filter: String) {
        _selectedOutcomeFilter.value = filter
    }

    fun createWorkflow(
        name: String,
        description: String,
        scheduleMinutes: Int,
        steps: List<WorkflowStep>
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || steps.isEmpty()) {
            _feedbackMessage.value = "Add a workflow name and at least one step."
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val wf = WorkflowEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                description = description.trim(),
                enabled = true,
                scheduleMinutes = scheduleMinutes,
                stepsJson = WorkflowStep.listToJson(steps),
                createdAt = now,
                updatedAt = now
            )
            repository.upsertWorkflow(wf)
            if (scheduleMinutes >= 15) {
                WorkflowWorker.schedulePeriodic(context, wf.id, scheduleMinutes)
            }
            repository.logAudit(
                source = "workflow",
                actionId = "workflow_created",
                targetSummary = wf.name,
                riskLevel = "LOW",
                outcome = "succeeded",
                details = "${steps.size} step(s), schedule=${if (scheduleMinutes >= 15) "${scheduleMinutes}m" else "manual"}"
            )
            _feedbackMessage.value = "Workflow \"${wf.name}\" saved."
        }
    }

    fun toggleWorkflowEnabled(workflow: WorkflowEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.setWorkflowEnabled(workflow.id, enabled)
            if (enabled && workflow.scheduleMinutes >= 15) {
                WorkflowWorker.schedulePeriodic(context, workflow.id, workflow.scheduleMinutes)
            } else {
                WorkflowWorker.cancelSchedule(context, workflow.id)
            }
        }
    }

    fun runWorkflowNow(workflow: WorkflowEntity) {
        WorkflowWorker.enqueueRunNow(context, workflow.id)
        _feedbackMessage.value = "Running \"${workflow.name}\"..."
    }

    fun deleteWorkflow(workflow: WorkflowEntity) {
        viewModelScope.launch {
            WorkflowWorker.cancelSchedule(context, workflow.id)
            repository.deleteWorkflow(workflow.id)
            _feedbackMessage.value = "Deleted \"${workflow.name}\"."
        }
    }

    fun clearAuditLogs() {
        viewModelScope.launch {
            repository.clearAllAuditLogs()
            _feedbackMessage.value = "Audit log cleared."
        }
    }

    fun consumeFeedback() {
        _feedbackMessage.value = null
    }
}
