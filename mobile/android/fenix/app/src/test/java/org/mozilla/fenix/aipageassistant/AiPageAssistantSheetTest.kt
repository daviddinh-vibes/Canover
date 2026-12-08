/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.theme.Theme
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.theme.FirefoxTheme

@RunWith(AndroidJUnit4::class)
class AiPageAssistantSheetTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `consent gate explains recipient and keeps prompt hidden until granted`() {
        var granted = false
        setSheet(
            state = AssistantUiState(visible = true, needsConsent = true),
            onGrantConsent = { granted = true },
        )

        composeTestRule.onNodeWithText(
            testContext.getString(R.string.canover_ai_consent_body, "https://gateway.example/v1", "test-model"),
        ).assertExists()
        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_consent_provider_other)).assertExists()
        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_consent_provider_routing)).assertDoesNotExist()
        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_prompt_label)).assertDoesNotExist()
        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_consent_continue)).performClick()

        assertEquals(true, granted)
    }

    @Test
    fun `OpenRouter consent explains its changing upstream provider`() {
        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                AiPageAssistantSheet(
                    state = AssistantUiState(visible = true, needsConsent = true),
                    gatewayBaseUrl = "https://openrouter.ai/api/v1",
                    model = "openrouter/free",
                    onClose = {},
                    onGrantConsent = {},
                    onAsk = {},
                    onCancelRequest = {},
                    onApproveAction = { _, _ -> },
                    onCancelActionConfirmation = {},
                    onUndo = {},
                )
            }
        }

        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_consent_provider_routing)).assertExists()
        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_consent_provider_other)).assertDoesNotExist()
    }

    @Test
    fun `submit-like actions display the second confirmation controls`() {
        val uiState = AssistantUiState(
            visible = true,
            reply = "I found a form button.",
            proposals = listOf(
                AssistantActionProposal(
                    action = AssistantAction.Click("e1", "This button submits the form."),
                    requiresSecondConfirmation = true,
                    targetLabel = "Delete account",
                ),
            ),
            confirmingAction = 0,
        )
        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                AiPageAssistantSheet(
                    state = uiState,
                    gatewayBaseUrl = "https://gateway.example/v1",
                    model = "test-model",
                    onClose = {},
                    onGrantConsent = {},
                    onAsk = {},
                    onCancelRequest = {},
                    onApproveAction = { _, _ -> },
                    onCancelActionConfirmation = {},
                    onUndo = {},
                )
            }
        }

        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_second_confirmation)).assertExists()
        composeTestRule.onNodeWithText(testContext.getString(R.string.canover_ai_confirm_action)).assertExists()
        composeTestRule.onNodeWithText("Delete account").assertExists()
    }

    private fun setSheet(
        state: AssistantUiState,
        onGrantConsent: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                AiPageAssistantSheet(
                    state = state,
                    gatewayBaseUrl = "https://gateway.example/v1",
                    model = "test-model",
                    onClose = {},
                    onGrantConsent = onGrantConsent,
                    onAsk = {},
                    onCancelRequest = {},
                    onApproveAction = { _, _ -> },
                    onCancelActionConfirmation = {},
                    onUndo = {},
                )
            }
        }
    }
}
