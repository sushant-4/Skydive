package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ActionProposal
import com.example.core.ProposalStatus
import com.example.core.RiskLevel
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun ActionProposalCard(
    proposal: ActionProposal,
    onExecuteClick: () -> Unit,
    onCancelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (proposal.status) {
        ProposalStatus.EXECUTED -> StatusSuccess
        ProposalStatus.FAILED -> StatusError
        ProposalStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
        ProposalStatus.AWAITING_CONFIRMATION -> StatusWarning
        ProposalStatus.READY -> MaterialTheme.colorScheme.primary
    }

    val riskColor = when (proposal.riskLevel) {
        RiskLevel.LOW -> StatusSuccess
        RiskLevel.MEDIUM -> StatusWarning
        RiskLevel.HIGH -> StatusError
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianElevated.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when (proposal.status) {
                            ProposalStatus.EXECUTED -> Icons.Rounded.CheckCircle
                            ProposalStatus.FAILED -> Icons.Rounded.ErrorOutline
                            ProposalStatus.CANCELLED -> Icons.Rounded.Cancel
                            ProposalStatus.AWAITING_CONFIRMATION -> Icons.Rounded.Security
                            ProposalStatus.READY -> Icons.Rounded.Bolt
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = proposal.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(label = proposal.riskLevel.label, dotColor = riskColor)
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = proposal.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (proposal.params.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = proposal.params.entries.joinToString(" • ") { "${it.key}: ${it.value}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            proposal.resultMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (proposal.status == ProposalStatus.READY || proposal.status == ProposalStatus.AWAITING_CONFIRMATION) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cancel_proposal_button")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onExecuteClick,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("execute_proposal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (proposal.status == ProposalStatus.AWAITING_CONFIRMATION) "Approve"
                            else "Execute"
                        )
                    }
                }
            }
        }
    }
}
