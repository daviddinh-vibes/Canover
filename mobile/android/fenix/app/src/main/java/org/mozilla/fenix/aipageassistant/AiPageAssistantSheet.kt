/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import java.net.URI
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.R

@Composable
internal fun AiPageAssistantSheet(
    state: AssistantUiState,
    gatewayBaseUrl: String,
    model: String,
    onClose: () -> Unit,
    onGrantConsent: () -> Unit,
    onAsk: (String) -> Unit,
    onCancelRequest: () -> Unit,
    onApproveAction: (Int, Boolean) -> Unit,
    onCancelActionConfirmation: () -> Unit,
    onUndo: () -> Unit,
) {
    if (!state.visible) return
    BackHandler(enabled = state.visible, onBack = onClose)
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)).clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.84f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.canover_ai_assistant_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                    TextButton(onClick = onClose) { Text(stringResource(R.string.canover_ai_close)) }
                }

                if (state.needsConsent) {
                    Text(stringResource(R.string.canover_ai_consent_body, gatewayBaseUrl, model))
                    Text(stringResource(R.string.canover_ai_consent_page_data))
                    val disclosure = if (isOpenRouterGateway(gatewayBaseUrl)) {
                        R.string.canover_ai_consent_provider_routing
                    } else {
                        R.string.canover_ai_consent_provider_other
                    }
                    Text(stringResource(disclosure))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onGrantConsent) { Text(stringResource(R.string.canover_ai_consent_continue)) }
                        OutlinedButton(onClick = onClose) { Text(stringResource(R.string.canover_ai_cancel)) }
                    }
                } else {
                    var prompt by remember { mutableStateOf(state.prompt) }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it.take(MAX_AI_PROMPT_CHARS) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.canover_ai_prompt_label)) },
                        minLines = 2,
                        maxLines = 5,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { onAsk(prompt) }, enabled = !state.loading && prompt.isNotBlank()) {
                            Text(stringResource(R.string.canover_ai_ask))
                        }
                        if (state.loading) OutlinedButton(onClick = onCancelRequest) {
                            Text(stringResource(R.string.canover_ai_cancel_request))
                        }
                    }

                    if (state.reply.isNotBlank()) {
                        Text(stringResource(R.string.canover_ai_reply_heading), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(state.reply)
                    }

                    state.proposals.forEachIndexed { index, proposal ->
                        val isConfirming = state.confirmingAction == index
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(actionLabel(proposal.action), fontWeight = FontWeight.SemiBold)
                                Text(proposal.action.reason)
                                Text(actionDetails(proposal))
                                if (isConfirming) {
                                    Text(stringResource(R.string.canover_ai_second_confirmation))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(onClick = { onApproveAction(index, true) }) { Text(stringResource(R.string.canover_ai_confirm_action)) }
                                        OutlinedButton(onClick = onCancelActionConfirmation) { Text(stringResource(R.string.canover_ai_cancel)) }
                                    }
                                } else {
                                    Button(onClick = { onApproveAction(index, false) }) {
                                        Text(
                                            if (proposal.requiresSecondConfirmation) {
                                                stringResource(R.string.canover_ai_review_action)
                                            } else {
                                                stringResource(R.string.canover_ai_apply_action)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.canUndoPageChanges) {
                        OutlinedButton(onClick = onUndo) { Text(stringResource(R.string.canover_ai_undo_page_changes)) }
                    }
                }

                state.errorCode?.let { code ->
                    Text(errorMessage(code), color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

private fun isOpenRouterGateway(baseUrl: String): Boolean =
    runCatching { URI(baseUrl).host?.equals("openrouter.ai", ignoreCase = true) == true }.getOrDefault(false)

@Composable
private fun actionLabel(action: AssistantAction): String = when (action) {
    is AssistantAction.OpenUrl -> stringResource(R.string.canover_ai_action_open_link)
    is AssistantAction.Click -> stringResource(R.string.canover_ai_action_click)
    is AssistantAction.FillInput -> stringResource(R.string.canover_ai_action_fill)
    is AssistantAction.InjectCss -> stringResource(R.string.canover_ai_action_style)
    is AssistantAction.RemoveElement -> stringResource(R.string.canover_ai_action_remove)
    is AssistantAction.ExtractText -> stringResource(R.string.canover_ai_action_extract)
}

@Composable
private fun actionDetails(proposal: AssistantActionProposal): String = when (val action = proposal.action) {
    is AssistantAction.OpenUrl -> action.url
    is AssistantAction.Click -> proposal.targetLabel ?: stringResource(R.string.canover_ai_element_id, action.elementId)
    is AssistantAction.FillInput -> stringResource(
        R.string.canover_ai_fill_preview,
        proposal.targetLabel ?: action.elementId,
        action.value,
    )
    is AssistantAction.InjectCss -> action.css
    is AssistantAction.RemoveElement -> proposal.targetLabel ?: stringResource(R.string.canover_ai_element_id, action.elementId)
    is AssistantAction.ExtractText -> proposal.targetLabel ?: stringResource(R.string.canover_ai_element_id, action.elementId)
}

@Composable
private fun errorMessage(code: String): String = when (code) {
    "missing_api_key" -> stringResource(R.string.canover_ai_error_missing_key)
    "network_error", "page_timeout" -> stringResource(R.string.canover_ai_error_network)
    "provider_error" -> stringResource(R.string.canover_ai_error_provider)
    "stale_page", "page_unavailable" -> stringResource(R.string.canover_ai_error_page_changed)
    "invalid_prompt" -> stringResource(R.string.canover_ai_error_prompt)
    "action_failed" -> stringResource(R.string.canover_ai_error_action)
    else -> stringResource(R.string.canover_ai_error_generic)
}
