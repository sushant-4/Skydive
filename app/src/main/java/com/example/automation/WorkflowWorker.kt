package com.example.automation

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.core.ActionProposal
import com.example.core.RiskLevel
import com.example.data.JarvisRepository
import com.example.data.local.JarvisDatabase
import org.json.JSONArray
import java.util.UUID
import java.util.concurrent.TimeUnit

data class WorkflowStep(
    val actionId: String,
    val title: String,
    val params: Map<String, String> = emptyMap()
) {
    companion object {
        fun listFromJson(raw: String): List<WorkflowStep> {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val actionId = obj.optString("actionId", "").trim()
                    if (actionId.isBlank()) return@mapNotNull null
                    val params = mutableMapOf<String, String>()
                    val pObj = obj.optJSONObject("params")
                    if (pObj != null) {
                        val keys = pObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            params[k] = pObj.optString(k, "")
                        }
                    }
                    WorkflowStep(
                        actionId = actionId,
                        title = obj.optString("title", ActionRegistry.find(actionId)?.displayName ?: actionId),
                        params = params
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun listToJson(steps: List<WorkflowStep>): String {
            val arr = JSONArray()
            steps.forEach { step ->
                val pObj = org.json.JSONObject()
                step.params.forEach { (k, v) -> pObj.put(k, v) }
                arr.put(
                    org.json.JSONObject()
                        .put("actionId", step.actionId)
                        .put("title", step.title)
                        .put("params", pObj)
                )
            }
            return arr.toString()
        }
    }
}

class WorkflowWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val workflowId = inputData.getString(KEY_WORKFLOW_ID) ?: return Result.failure()
        val isManual = inputData.getBoolean(KEY_MANUAL, false)

        val db = JarvisDatabase.getInstance(applicationContext)
        val repository = JarvisRepository(db)
        val monitor = DeviceStatusMonitor(applicationContext)
        val engine = ActionPolicyEngine(applicationContext, monitor, repository)

        val workflow = repository.getWorkflowById(workflowId) ?: return Result.failure()
        if (!workflow.enabled && !isManual) {
            return Result.success()
        }

        val steps = WorkflowStep.listFromJson(workflow.stepsJson)
        if (steps.isEmpty()) {
            repository.updateWorkflowRunStatus(workflowId, "No steps configured")
            return Result.success()
        }

        var succeeded = 0
        var failed = 0
        var skippedSensitive = 0

        for (step in steps) {
            val spec = ActionRegistry.find(step.actionId)
            if (spec == null) {
                failed++
                continue
            }
            val proposal = ActionProposal(
                id = UUID.randomUUID().toString(),
                actionId = spec.id,
                title = "${workflow.name}: ${step.title}",
                summary = spec.description,
                params = step.params,
                riskLevel = spec.riskLevel
            )
            // Background scheduled runs only auto-execute pre-approved LOW risk steps;
            // manual user-initiated runs execute user-configured steps cleanly.
            if (!isManual && spec.riskLevel == RiskLevel.HIGH) {
                engine.recordDecision(
                    proposal,
                    source = "workflow",
                    outcome = "denied",
                    details = "Sensitive step skipped during unattended background run."
                )
                skippedSensitive++
                continue
            }
            val res = engine.execute(
                proposal = proposal,
                source = "workflow",
                confirmedByUser = isManual || spec.riskLevel != RiskLevel.HIGH
            )
            if (res.succeeded) succeeded++ else failed++
        }

        val statusSummary = buildString {
            append("$succeeded ok")
            if (failed > 0) append(", $failed failed")
            if (skippedSensitive > 0) append(", $skippedSensitive skipped")
        }
        repository.updateWorkflowRunStatus(workflowId, statusSummary)
        postResultNotification(workflow.name, statusSummary, monitor.isNotificationPermissionGranted())
        return Result.success()
    }

    private fun postResultNotification(name: String, summary: String, allowed: Boolean) {
        if (!allowed) return
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                applicationContext.getString(R.string.workflow_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = applicationContext.getString(R.string.workflow_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("Workflow: $name")
            .setContentText(summary)
            .setAutoCancel(true)
            .build()
        nm.notify(name.hashCode(), notif)
    }

    companion object {
        const val KEY_WORKFLOW_ID = "workflow_id"
        const val KEY_MANUAL = "is_manual"
        private const val CHANNEL_ID = "jarvis_workflows"

        fun schedulePeriodic(context: Context, workflowId: String, intervalMinutes: Int) {
            val wm = WorkManager.getInstance(context)
            val uniqueName = "jarvis_wf_$workflowId"
            if (intervalMinutes < 15) {
                wm.cancelUniqueWork(uniqueName)
                return
            }
            val request = PeriodicWorkRequestBuilder<WorkflowWorker>(
                intervalMinutes.toLong(),
                TimeUnit.MINUTES
            )
                .setInputData(workDataOf(KEY_WORKFLOW_ID to workflowId, KEY_MANUAL to false))
                .build()
            wm.enqueueUniquePeriodicWork(uniqueName, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun cancelSchedule(context: Context, workflowId: String) {
            WorkManager.getInstance(context).cancelUniqueWork("jarvis_wf_$workflowId")
        }

        fun enqueueRunNow(context: Context, workflowId: String) {
            val request = OneTimeWorkRequestBuilder<WorkflowWorker>()
                .setInputData(workDataOf(KEY_WORKFLOW_ID to workflowId, KEY_MANUAL to true))
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
