/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class AssistantOwner(
    val tabId: String,
    val url: String,
    val isPrivate: Boolean,
    val isSupportedPage: Boolean,
)

internal data class AssistantActionProposal(
    val action: AssistantAction,
    val requiresSecondConfirmation: Boolean,
    val targetLabel: String? = null,
)

internal data class AssistantUiState(
    val visible: Boolean = false,
    val needsConsent: Boolean = false,
    val prompt: String = "",
    val reply: String = "",
    val proposals: List<AssistantActionProposal> = emptyList(),
    val confirmingAction: Int? = null,
    val canUndoPageChanges: Boolean = false,
    val loading: Boolean = false,
    val errorCode: String? = null,
)

internal interface AssistantPageAccess {
    fun start() = Unit
    suspend fun inspect(owner: AssistantOwner): AssistantPageSnapshot
    suspend fun execute(owner: AssistantOwner, documentId: String, action: AssistantAction): String?
    suspend fun reset(owner: AssistantOwner, documentId: String) = Unit
}

internal class AiPageAssistantCoordinator(
    private val scope: CoroutineScope,
    private val settings: AiPageAssistantSettings,
    private val repository: AiPageAssistantRepository,
    private val pageAccess: AssistantPageAccess,
    private val currentOwner: () -> AssistantOwner?,
    private val navigateTo: (String) -> Unit,
) {
    private val mutableState = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = mutableState.asStateFlow()

    private var requestJob: Job? = null
    private var snapshot: AssistantPageSnapshot? = null
    private var owner: AssistantOwner? = null

    fun open() {
        val current = currentOwner()
        if (
            !settings.enabled ||
            current == null ||
            (current.isPrivate && !settings.allowInPrivateMode) ||
            !current.isSupportedPage
        ) {
            dismiss()
            return
        }
        pageAccess.start()
        owner = current
        snapshot = null
        mutableState.value = AssistantUiState(
            visible = true,
            needsConsent = !settings.isConsentGranted(current.isPrivate),
        )
    }

    fun grantConsent() {
        if (!isCurrentOwnerValid()) return dismiss()
        settings.setConsentGranted(owner?.isPrivate == true, true)
        mutableState.value = mutableState.value.copy(needsConsent = false)
    }

    fun ask(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank() || cleanPrompt.length > MAX_AI_PROMPT_CHARS) {
            mutableState.value = mutableState.value.copy(errorCode = "invalid_prompt")
            return
        }
        if (!maySend()) return
        if (settings.apiKeyOrNull().isNullOrBlank()) {
            mutableState.value = mutableState.value.copy(errorCode = "missing_api_key")
            return
        }

        requestJob?.cancel()
        val requestOwner = owner ?: return dismiss()
        mutableState.value = mutableState.value.copy(prompt = cleanPrompt, reply = "", proposals = emptyList(), loading = true, errorCode = null)
        requestJob = scope.launch {
            try {
                val pageSnapshot = pageAccess.inspect(requestOwner)
                if (!maySend(requestOwner)) return@launch
                snapshot = pageSnapshot
                val answer = repository.answer(
                    baseUrl = settings.gatewayBaseUrl,
                    input = AssistantRequestInput(
                        prompt = cleanPrompt,
                        snapshot = pageSnapshot,
                        model = settings.model,
                        apiKey = settings.apiKeyOrNull(),
                        isPrivate = requestOwner.isPrivate,
                    ),
                )
                if (!maySend(requestOwner)) return@launch
                mutableState.value = mutableState.value.copy(
                    reply = answer.reply,
                    proposals = answer.actions.map { action ->
                        AssistantActionProposal(
                            action = action,
                            requiresSecondConfirmation = requiresSecondConfirmation(action, pageSnapshot),
                            targetLabel = when (action) {
                                is AssistantAction.Click -> pageSnapshot.elements.firstOrNull { it.id == action.elementId }?.label
                                is AssistantAction.FillInput -> pageSnapshot.elements.firstOrNull { it.id == action.elementId }?.label
                                is AssistantAction.RemoveElement -> pageSnapshot.elements.firstOrNull { it.id == action.elementId }?.label
                                is AssistantAction.ExtractText -> pageSnapshot.elements.firstOrNull { it.id == action.elementId }?.label
                                else -> null
                            },
                        )
                    },
                    loading = false,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: AssistantRepositoryException) {
                mutableState.value = mutableState.value.copy(loading = false, errorCode = error.code)
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(loading = false, errorCode = "page_unavailable")
            }
        }
    }

    fun approveAction(index: Int, secondConfirmation: Boolean = false) {
        val currentState = mutableState.value
        val proposal = currentState.proposals.getOrNull(index) ?: return
        if (!maySend()) return
        if (proposal.requiresSecondConfirmation && !secondConfirmation) {
            mutableState.value = currentState.copy(confirmingAction = index)
            return
        }
        val requestOwner = owner ?: return dismiss()
        val pageSnapshot = snapshot ?: return dismiss()
        requestJob?.cancel()
        requestJob = scope.launch {
            if (!maySend(requestOwner) || pageSnapshot.documentId != snapshot?.documentId) return@launch
            try {
                val extractedText = when (val action = proposal.action) {
                    is AssistantAction.OpenUrl -> {
                        navigateTo(action.url)
                        null
                    }
                    else -> pageAccess.execute(requestOwner, pageSnapshot.documentId, action)
                }
                if (maySend(requestOwner)) {
                    val updatedReply = if (!extractedText.isNullOrBlank()) {
                        val existing = mutableState.value.reply.orEmpty().trim()
                        if (existing.isEmpty()) extractedText else "$existing\n\n$extractedText"
                    } else {
                        mutableState.value.reply
                    }
                    mutableState.value = mutableState.value.copy(
                        reply = updatedReply,
                        confirmingAction = null,
                        canUndoPageChanges = mutableState.value.canUndoPageChanges ||
                            proposal.action is AssistantAction.RemoveElement || proposal.action is AssistantAction.InjectCss,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.value = mutableState.value.copy(confirmingAction = null, errorCode = "action_failed")
            }
        }
    }

    fun cancelActionConfirmation() {
        mutableState.value = mutableState.value.copy(confirmingAction = null)
    }

    fun undoPageChanges() {
        if (!maySend()) return
        val requestOwner = owner ?: return dismiss()
        val currentSnapshot = snapshot ?: return dismiss()
        requestJob?.cancel()
        requestJob = scope.launch {
            try {
                pageAccess.reset(requestOwner, currentSnapshot.documentId)
                if (maySend(requestOwner)) mutableState.value = mutableState.value.copy(canUndoPageChanges = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(errorCode = "action_failed")
            }
        }
    }

    fun cancelRequest() {
        requestJob?.cancel()
        requestJob = null
        mutableState.value = mutableState.value.copy(loading = false)
    }

    fun onOwnerChanged() {
        if (!isCurrentOwnerValid()) dismiss()
    }

    fun onConsentRevoked() {
        val current = owner
        val consentOk = current?.let { settings.isConsentGranted(it.isPrivate) } ?: settings.consentGranted
        val privateOk = current?.let { !it.isPrivate || settings.allowInPrivateMode } ?: true
        if (!consentOk || !privateOk || !settings.enabled) dismiss()
    }

    fun dismiss() {
        requestJob?.cancel()
        requestJob = null
        snapshot = null
        owner = null
        mutableState.value = AssistantUiState()
    }

    private fun maySend(expectedOwner: AssistantOwner? = owner): Boolean {
        val valid = expectedOwner != null &&
            settings.enabled &&
            settings.isConsentGranted(expectedOwner.isPrivate) &&
            expectedOwner == currentOwner() &&
            (!expectedOwner.isPrivate || settings.allowInPrivateMode) &&
            expectedOwner.isSupportedPage
        if (!valid) {
            dismiss()
            return false
        }
        return true
    }

    private fun isCurrentOwnerValid(): Boolean {
        val expected = owner ?: return false
        return settings.enabled &&
            expected == currentOwner() &&
            (!expected.isPrivate || settings.allowInPrivateMode) &&
            expected.isSupportedPage
    }

    private fun requiresSecondConfirmation(action: AssistantAction, page: AssistantPageSnapshot): Boolean = when (action) {
        is AssistantAction.RemoveElement -> true
        is AssistantAction.Click -> page.elements.firstOrNull { it.id == action.elementId }?.let { element ->
            element.submitLike || highImpactControlPattern.containsMatchIn(element.label)
        } == true
        else -> false
    }

    private companion object {
        val highImpactControlPattern = Regex(
            "\\b(delete|remove|erase|clear data|reset|close account|cancel subscription|unsubscribe|purchase|buy|checkout|place order|pay|payment|billing|transfer|withdraw|send money|account|sign out|log out|logout)\\b",
            RegexOption.IGNORE_CASE,
        )
    }
}
