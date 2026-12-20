/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.hardening

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.flex.data.FlexPanelType
import org.mozilla.fenix.flex.data.FlexSidebarConfig
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.privacy.FlexPrivacyGuard
import org.mozilla.fenix.flex.session.FlexFocusController
import org.mozilla.fenix.flex.session.FlexPaneSlot
import org.mozilla.fenix.flex.ui.FlexErrorBanner
import org.mozilla.fenix.flex.ui.FlexSidebarCallbacks
import org.mozilla.fenix.flex.ui.FlexTabUiItem
import org.mozilla.fenix.flex.ui.FlexWorkspaceError
import org.mozilla.fenix.flex.ui.FlexWorkspaceScreen
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class FlexHardeningTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `privacy guard restricts AI strictly to focused pane and blocks private mode by default`() {
        val controller = FlexFocusController()
        controller.initialize(
            listOf(
                FlexPaneSlot(1, "tab-1", "https://one.test", "One"),
                FlexPaneSlot(2, "tab-2", "https://two.test", "Two"),
                FlexPaneSlot(3, "tab-3", "https://three.test", "Three"),
            ),
        )
        controller.focusPane(2)

        assertFalse(FlexPrivacyGuard.canPersistTab(isPrivate = true))
        assertTrue(FlexPrivacyGuard.canPersistTab(isPrivate = false))

        // Normal mode returns ONLY focused pane 2
        assertEquals(
            "tab-2",
            FlexPrivacyGuard.resolveFocusedAiTabId(
                splitState = controller.state,
                isFocusedTabPrivate = false,
                allowAiInPrivateMode = false,
            ),
        )
        // Private mode blocked by default
        assertNull(
            FlexPrivacyGuard.resolveFocusedAiTabId(
                splitState = controller.state,
                isFocusedTabPrivate = true,
                allowAiInPrivateMode = false,
            ),
        )
        // Private mode allowed only when explicitly opted in
        assertEquals(
            "tab-2",
            FlexPrivacyGuard.resolveFocusedAiTabId(
                splitState = controller.state,
                isFocusedTabPrivate = true,
                allowAiInPrivateMode = true,
            ),
        )
        assertEquals(
            "Pane 2 of 3 (focused): https://two.test",
            FlexPrivacyGuard.formatFocusedPaneConsentLabel(controller.state, "https://two.test"),
        )
    }

    @Test
    @Config(qualifiers = "sw800dp")
    fun `workspace shell renders cleanly under RTL, Right sidebar, and 200 percent font scale`() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 2.0f),
            ) {
                MaterialTheme {
                    FlexWorkspaceScreen(
                        workspaces = emptyList(),
                        activeWorkspaceId = null,
                        tabs = listOf(
                            FlexTabUiItem(
                                id = "t-long",
                                title = "مرحبا بالعالم — Very Long Bidirectional Workspace Tab Title 🚀",
                                url = "https://example.com/long",
                                isSelected = true,
                            ),
                        ),
                        currentUrl = "https://example.com/long",
                        canGoBack = true,
                        canGoForward = true,
                        sidebarSide = FlexSidebarSide.RIGHT,
                        sidebarItems = FlexSidebarConfig.defaultItems,
                        panelVisible = false,
                        activePanel = FlexPanelType.WORKSPACES,
                        addressBarExpanded = false,
                        onToggleAddressBar = {},
                        onSubmitUrl = {},
                        onSelectTab = {},
                        onCloseTab = {},
                        onNewTab = {},
                        onSelectPanel = {},
                        onClosePanel = {},
                        onSelectWorkspace = {},
                        onCreateWorkspace = {},
                        onDeleteWorkspace = {},
                        sidebarCallbacks = FlexSidebarCallbacks(),
                        browserContent = { Text("RTL Canvas") },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("flex_workspace_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_sidebar_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_rail_immutable_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_address_reveal_handle").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_top_tab_strip").assertIsDisplayed()
    }

    @Test
    fun `error banner exposes explicit text message and triggers retry and dismiss`() {
        var retried = false
        var dismissed = false

        composeRule.setContent {
            MaterialTheme {
                FlexErrorBanner(
                    error = FlexWorkspaceError.PageCrashed(paneNumber = 2),
                    onRetry = { retried = true },
                    onDismiss = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithTag("flex_error_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Pane 2 stopped responding. Reload to recover.").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_error_retry").performClick()
        composeRule.onNodeWithTag("flex_error_dismiss").performClick()

        assertTrue(retried)
        assertTrue(dismissed)
    }
}
