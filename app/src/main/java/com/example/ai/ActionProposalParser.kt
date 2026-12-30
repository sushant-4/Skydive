package com.example.ai

import com.example.automation.ActionRegistry
import com.example.core.ActionProposal
import com.example.core.ProposalStatus
import com.example.core.RiskLevel
import org.json.JSONObject
import java.util.UUID

data class ParsedAssistantOutput(
    val displayText: String,
    val proposal: ActionProposal?
)

object ActionProposalParser {

    private val proposalRegex = Regex(
        "<action_proposal>\\s*(\\{.*?\\})\\s*</action_proposal>",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    fun parse(rawOutput: String): ParsedAssistantOutput {
        val match = proposalRegex.find(rawOutput) ?: return ParsedAssistantOutput(
            displayText = stripIncompleteProposalTag(rawOutput).trim(),
            proposal = null
        )

        val jsonPart = match.groupValues[1]
        val cleanText = rawOutput.removeRange(match.range).trim()
        val proposal = parseProposalJson(jsonPart)
        val fallbackText = if (cleanText.isBlank() && proposal != null) {
            "I prepared the action \"${proposal.title}\". Review and confirm below to execute."
        } else {
            cleanText
        }
        return ParsedAssistantOutput(
            displayText = fallbackText,
            proposal = proposal
        )
    }

    fun stripStreamingTags(rawOutput: String): String {
        val startIndex = rawOutput.indexOf("<action_proposal>", ignoreCase = true)
        return if (startIndex >= 0) {
            rawOutput.substring(0, startIndex).trimEnd()
        } else {
            rawOutput
        }
    }

    private fun stripIncompleteProposalTag(rawOutput: String): String {
        val idx = rawOutput.indexOf("<action_proposal>", ignoreCase = true)
        return if (idx >= 0) rawOutput.substring(0, idx) else rawOutput
    }

    private fun parseProposalJson(jsonString: String): ActionProposal? {
        return try {
            val obj = JSONObject(jsonString)
            val actionId = obj.optString("actionId", "").trim()
            val spec = ActionRegistry.find(actionId) ?: return null
            val paramsMap = mutableMapOf<String, String>()
            val paramsObj = obj.optJSONObject("params")
            if (paramsObj != null) {
                val keys = paramsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    paramsMap[key] = paramsObj.optString(key, "").trim()
                }
            }
            val title = obj.optString("title", spec.displayName).ifBlank { spec.displayName }
            val summary = obj.optString("summary", spec.description).ifBlank { spec.description }
            val status = if (spec.riskLevel == RiskLevel.LOW) {
                ProposalStatus.READY
            } else {
                ProposalStatus.AWAITING_CONFIRMATION
            }
            ActionProposal(
                id = UUID.randomUUID().toString(),
                actionId = spec.id,
                title = title,
                summary = summary,
                params = paramsMap,
                riskLevel = spec.riskLevel,
                status = status
            )
        } catch (_: Exception) {
            null
        }
    }
}
