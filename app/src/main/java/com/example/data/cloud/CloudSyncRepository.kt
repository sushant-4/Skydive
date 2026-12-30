package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.AuditLogEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.WorkflowEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class SyncSummary(
    val workflowsSynced: Int,
    val conversationsSynced: Int,
    val logsSynced: Int
)

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google before enabling Cloud Sync.")
    }

    fun observeCloudWorkflows(): Flow<List<CloudWorkflow>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/workflows"
        emitAll(
            db.collection("users").document(uid).collection("workflows")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CloudWorkflow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushWorkflow(workflow: WorkflowEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows/${workflow.id}"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(workflow.id)
            val docRef = db.collection("users").document(uid).collection("workflows").document(safeId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mapOf(
                    "name" to workflow.name.take(120).ifBlank { "Workflow" },
                    "description" to workflow.description.take(500),
                    "enabled" to workflow.enabled,
                    "scheduleMinutes" to workflow.scheduleMinutes.coerceIn(0, 10080).toLong(),
                    "stepsJson" to workflow.stepsJson.take(12000),
                    "lastStatus" to (workflow.lastStatus ?: "").take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to workflow.name.take(120).ifBlank { "Workflow" },
                    "description" to workflow.description.take(500),
                    "enabled" to workflow.enabled,
                    "scheduleMinutes" to workflow.scheduleMinutes.coerceIn(0, 10080).toLong(),
                    "stepsJson" to workflow.stepsJson.take(12000),
                    "lastStatus" to (workflow.lastStatus ?: "").take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushAuditLog(entry: AuditLogEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/audit_logs/${entry.id}"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(entry.id)
            val docRef = db.collection("users").document(uid).collection("audit_logs").document(safeId)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "source" to entry.source.take(40).ifBlank { "assistant" },
                "actionId" to entry.actionId.take(80).ifBlank { "unknown" },
                "targetSummary" to entry.targetSummary.take(240),
                "riskLevel" to entry.riskLevel.take(20).ifBlank { "LOW" },
                "outcome" to entry.outcome.take(40).ifBlank { "succeeded" },
                "details" to entry.details.take(1000),
                "clientTimestampMs" to entry.timestamp,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushConversationSummary(
        conversation: ConversationEntity,
        messageCount: Int,
        transcriptPreview: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(conversation.id)
            val docRef = db.collection("users").document(uid).collection("conversations").document(safeId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to conversation.title.take(120).ifBlank { "Session" },
                        "modelTierId" to conversation.modelTierId.take(40).ifBlank { "balanced" },
                        "messageCount" to messageCount.coerceAtLeast(0).toLong(),
                        "transcriptPreview" to transcriptPreview.take(4000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to conversation.title.take(120).ifBlank { "Session" },
                        "modelTierId" to conversation.modelTierId.take(40).ifBlank { "balanced" },
                        "messageCount" to messageCount.coerceAtLeast(0).toLong(),
                        "transcriptPreview" to transcriptPreview.take(4000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudWorkflow(workflowId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(workflowId)
            val docRef = db.collection("users").document(uid).collection("workflows").document(safeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSnapshot(
        workflows: List<WorkflowEntity>,
        conversations: List<Triple<ConversationEntity, Int, String>>,
        logs: List<AuditLogEntity>
    ): Result<SyncSummary> {
        return try {
            requireUserId()
            var wfCount = 0
            for (wf in workflows.take(50)) {
                pushWorkflow(wf).getOrThrow()
                wfCount++
            }
            var convCount = 0
            for ((conv, msgCount, preview) in conversations.take(30)) {
                pushConversationSummary(conv, msgCount, preview).getOrThrow()
                convCount++
            }
            var logCount = 0
            for (log in logs.take(50)) {
                pushAuditLog(log).getOrThrow()
                logCount++
            }
            Result.success(SyncSummary(wfCount, convCount, logCount))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }
}
