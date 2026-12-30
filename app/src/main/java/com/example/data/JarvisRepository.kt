package com.example.data

import com.example.data.local.AuditLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.WorkflowEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class JarvisRepository(private val db: JarvisDatabase) {

    fun observeConversations(): Flow<List<ConversationEntity>> =
        db.conversationDao().observeConversations()

    fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
        db.chatMessageDao().observeMessages(conversationId)

    fun observeWorkflows(): Flow<List<WorkflowEntity>> =
        db.workflowDao().observeWorkflows()

    fun observeAuditLogs(): Flow<List<AuditLogEntity>> =
        db.auditLogDao().observeLogs()

    suspend fun createConversation(title: String, modelTierId: String): ConversationEntity {
        val now = System.currentTimeMillis()
        val entity = ConversationEntity(
            id = UUID.randomUUID().toString(),
            title = title.take(60).ifBlank { "New Session" },
            modelTierId = modelTierId,
            createdAt = now,
            updatedAt = now
        )
        db.conversationDao().upsertConversation(entity)
        return entity
    }

    suspend fun upsertConversation(entity: ConversationEntity) {
        db.conversationDao().upsertConversation(entity)
    }

    suspend fun updateConversationTitle(id: String, title: String) {
        db.conversationDao().updateTitle(id, title.take(60))
    }

    suspend fun deleteConversation(id: String) {
        db.conversationDao().deleteConversation(id)
    }

    suspend fun saveMessage(message: ChatMessageEntity) {
        db.chatMessageDao().upsertMessage(message)
        db.conversationDao().touch(message.conversationId, message.createdAt)
    }

    suspend fun updateMessageProposal(messageId: String, proposalJson: String?) {
        db.chatMessageDao().updateProposalJson(messageId, proposalJson)
    }

    suspend fun getMessages(conversationId: String): List<ChatMessageEntity> =
        db.chatMessageDao().getMessagesForConversation(conversationId)

    suspend fun searchMessages(query: String): List<ChatMessageEntity> =
        if (query.isBlank()) emptyList() else db.chatMessageDao().searchMessages(query.trim())

    suspend fun getAllConversations(): List<ConversationEntity> =
        db.conversationDao().getAllConversations()

    suspend fun getAllWorkflows(): List<WorkflowEntity> =
        db.workflowDao().getAllWorkflows()

    suspend fun getWorkflowById(id: String): WorkflowEntity? =
        db.workflowDao().getWorkflowById(id)

    suspend fun upsertWorkflow(workflow: WorkflowEntity) {
        db.workflowDao().upsertWorkflow(workflow)
    }

    suspend fun setWorkflowEnabled(id: String, enabled: Boolean) {
        db.workflowDao().setEnabled(id, enabled)
    }

    suspend fun updateWorkflowRunStatus(id: String, status: String, timestamp: Long = System.currentTimeMillis()) {
        db.workflowDao().updateRunStatus(id, timestamp, status)
    }

    suspend fun deleteWorkflow(id: String) {
        db.workflowDao().deleteWorkflow(id)
    }

    suspend fun logAudit(
        source: String,
        actionId: String,
        targetSummary: String,
        riskLevel: String,
        outcome: String,
        details: String
    ): AuditLogEntity {
        val entry = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            source = source,
            actionId = actionId,
            targetSummary = targetSummary,
            riskLevel = riskLevel,
            outcome = outcome,
            details = details
        )
        db.auditLogDao().insertLog(entry)
        return entry
    }

    suspend fun getAllAuditLogs(): List<AuditLogEntity> =
        db.auditLogDao().getAllLogs()

    suspend fun upsertAuditLog(entry: AuditLogEntity) {
        db.auditLogDao().insertLog(entry)
    }

    suspend fun clearAllConversations() {
        db.conversationDao().clearAllConversations()
    }

    suspend fun clearAllAuditLogs() {
        db.auditLogDao().clearAllLogs()
    }

    suspend fun exportLocalDataAsJson(): String {
        val root = JSONObject()
        root.put("app", "JARVIS X")
        root.put("creator", "Sushant")
        root.put("exportedAt", System.currentTimeMillis())

        val convArr = JSONArray()
        db.conversationDao().getAllConversations().forEach { conv ->
            val obj = JSONObject()
            obj.put("id", conv.id)
            obj.put("title", conv.title)
            obj.put("modelTierId", conv.modelTierId)
            obj.put("updatedAt", conv.updatedAt)
            val msgs = JSONArray()
            db.chatMessageDao().getMessagesForConversation(conv.id).forEach { msg ->
                msgs.put(
                    JSONObject()
                        .put("role", msg.role)
                        .put("content", msg.content)
                        .put("model", msg.modelLabel ?: "")
                        .put("createdAt", msg.createdAt)
                )
            }
            obj.put("messages", msgs)
            convArr.put(obj)
        }
        root.put("conversations", convArr)

        val wfArr = JSONArray()
        db.workflowDao().getAllWorkflows().forEach { wf ->
            wfArr.put(
                JSONObject()
                    .put("id", wf.id)
                    .put("name", wf.name)
                    .put("description", wf.description)
                    .put("enabled", wf.enabled)
                    .put("scheduleMinutes", wf.scheduleMinutes)
                    .put("steps", JSONArray(wf.stepsJson))
                    .put("lastStatus", wf.lastStatus ?: "")
            )
        }
        root.put("workflows", wfArr)

        val logArr = JSONArray()
        db.auditLogDao().getAllLogs().forEach { log ->
            logArr.put(
                JSONObject()
                    .put("timestamp", log.timestamp)
                    .put("source", log.source)
                    .put("actionId", log.actionId)
                    .put("target", log.targetSummary)
                    .put("risk", log.riskLevel)
                    .put("outcome", log.outcome)
                    .put("details", log.details)
            )
        }
        root.put("auditLogs", logArr)

        return root.toString(2)
    }
}
