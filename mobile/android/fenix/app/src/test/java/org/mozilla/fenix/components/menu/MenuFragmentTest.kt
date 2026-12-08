/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.browser.state.action.TabListAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.createTab
import mozilla.components.browser.state.store.BrowserStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MenuFragmentTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `GIVEN customizable menu route WHEN assistant is enabled on eligible browser tab THEN action is shown`() {
        val selectedTab = createTab(url = "https://example.com")

        assertTrue(
            shouldShowCanoverAiPageAssistantInCustomMenu(
                isCanoverFinalUi = true,
                accessPoint = MenuAccessPoint.Browser,
                isEnabled = true,
                isAppPrivate = false,
                selectedTab = selectedTab,
            ),
        )
    }

    @Test
    fun `GIVEN customizable menu route WHEN final UI assistant private page or URL gates fail THEN action is hidden`() {
        val normalTab = createTab(url = "https://example.com")
        val privateTab = createTab(url = "https://example.com", private = true)
        val homeTab = createTab(url = "about:home")

        fun isShown(
            isFinalUi: Boolean = true,
            accessPoint: MenuAccessPoint = MenuAccessPoint.Browser,
            isEnabled: Boolean = true,
            isPrivate: Boolean = false,
            tab: mozilla.components.browser.state.state.TabSessionState? = normalTab,
        ) =
            shouldShowCanoverAiPageAssistantInCustomMenu(
                isCanoverFinalUi = isFinalUi,
                accessPoint = accessPoint,
                isEnabled = isEnabled,
                isAppPrivate = isPrivate,
                selectedTab = tab,
            )

        assertFalse(isShown(isFinalUi = false))
        assertFalse(isShown(accessPoint = MenuAccessPoint.Home))
        assertFalse(isShown(accessPoint = MenuAccessPoint.External))
        assertFalse(isShown(isEnabled = false))
        assertFalse(isShown(isPrivate = true))
        assertFalse(isShown(tab = privateTab))
        assertFalse(isShown(tab = homeTab))
        assertFalse(isShown(tab = null))
        assertTrue(
            shouldShowCanoverAiPageAssistantInCustomMenu(
                isCanoverFinalUi = true,
                accessPoint = MenuAccessPoint.Browser,
                isEnabled = true,
                isAppPrivate = true,
                selectedTab = privateTab,
                allowInPrivateMode = true,
            ),
        )
    }

    @Test
    fun `WHEN selected browser tab changes THEN menu observes the new tab`() {
        val firstTab = createTab(url = "https://first.example")
        val secondTab = createTab(url = "https://second.example")
        val store =
            BrowserStore(
                BrowserState(
                    tabs = listOf(firstTab, secondTab),
                    selectedTabId = firstTab.id,
                ),
            )

        composeTestRule.setContent {
            Text(text = collectMenuSelectedTab(store)?.content?.url.orEmpty())
        }

        composeTestRule.onNodeWithText("https://first.example").assertExists()
        composeTestRule.runOnIdle {
            store.dispatch(TabListAction.SelectTabAction(secondTab.id))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("https://second.example").assertExists()
    }
}
