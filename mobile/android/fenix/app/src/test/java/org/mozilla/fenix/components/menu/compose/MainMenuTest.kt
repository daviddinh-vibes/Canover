/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu.compose

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertHasClickAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.concept.engine.utils.ABOUT_HOME_URL
import mozilla.components.compose.base.theme.Theme
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.components.menu.MenuAccessPoint
import org.mozilla.fenix.components.menu.store.IPProtectionMenuState
import org.mozilla.fenix.theme.FirefoxTheme

@RunWith(AndroidJUnit4::class)
class MainMenuTest {
    @get:Rule val composeTestRule = createComposeRule()

    private val customizeHomepageLabel: String
        get() = testContext.getString(R.string.browser_menu_customize_homepage)

    private val passwordsLabel: String
        get() = testContext.getString(R.string.browser_menu_passwords)

    private val aiAssistantLabel: String
        get() = testContext.getString(R.string.canover_ai_menu_entry)

    @Test
    fun `WHEN the access point is Home THEN the customize homepage menu item is displayed`() {
        setMainMenuContent(accessPoint = MenuAccessPoint.Home)

        composeTestRule.onNodeWithText(customizeHomepageLabel, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `WHEN the access point is Browser THEN the customize homepage menu item is not displayed`() {
        setMainMenuContent(accessPoint = MenuAccessPoint.Browser)

        composeTestRule.onNodeWithText(customizeHomepageLabel, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `WHEN passwords are shown THEN the passwords menu item is displayed`() {
        setMainMenuContent(accessPoint = MenuAccessPoint.Browser, showPasswords = true)

        composeTestRule.onNodeWithContentDescription(passwordsLabel, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `WHEN passwords are not shown THEN the passwords menu item is not displayed`() {
        setMainMenuContent(accessPoint = MenuAccessPoint.Browser, showPasswords = false)

        composeTestRule.onNodeWithContentDescription(passwordsLabel, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `WHEN enabled on a browser page THEN the AI assistant header action has accessible click semantics`() {
        var aiAssistantClicked = false
        setMainMenuContent(
            accessPoint = MenuAccessPoint.Browser,
            isCanoverStyle = true,
            showAiPageAssistant = true,
            onAiPageAssistantClick = { aiAssistantClicked = true },
        )

        composeTestRule
            .onNodeWithContentDescription(aiAssistantLabel)
            .assertExists()
            .assertHasClickAction()
            .performClick()

        assertTrue(aiAssistantClicked)
    }

    @Test
    fun `WHEN enabled on the customizable browser menu THEN quick command bar shows and opens AI assistant`() {
        var aiAssistantClicked = false
        val aiAssistantLabel = testContext.getString(R.string.canover_ai_menu_entry)

        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                CanoverQuickCommandBar(
                    currentUrl = "https://example.com",
                    onQuickSearchClick = {},
                    onNewTabClick = {},
                    showAiPageAssistant = true,
                    onAiPageAssistantClick = { aiAssistantClicked = true },
                )
            }
        }

        composeTestRule
            .onNodeWithContentDescription(aiAssistantLabel)
            .assertExists()
            .assertHasClickAction()
            .performClick()

        assertTrue(aiAssistantClicked)
    }

    @Test
    fun `WHEN disabled THEN quick command bar hides AI assistant`() {
        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                CanoverQuickCommandBar(
                    currentUrl = "https://example.com",
                    onQuickSearchClick = {},
                    onNewTabClick = {},
                    showAiPageAssistant = false,
                )
            }
        }

        composeTestRule
            .onNodeWithContentDescription(aiAssistantLabel, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `WHEN disabled THEN the AI assistant entry is hidden`() {
        setMainMenuContent(accessPoint = MenuAccessPoint.Browser, showAiPageAssistant = false)
        composeTestRule.onNodeWithContentDescription(aiAssistantLabel, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `WHEN on Home THEN the AI assistant entry is hidden`() {
        setMainMenuContent(accessPoint = MenuAccessPoint.Home, showAiPageAssistant = true)
        composeTestRule.onNodeWithContentDescription(aiAssistantLabel, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `WHEN canover menu style is enabled THEN quick search and new tab actions are displayed and private button is omitted`() {
        var quickSearchClicked = false
        var newTabClicked = false

        setMainMenuContent(
            accessPoint = MenuAccessPoint.Browser,
            isCanoverStyle = true,
            onQuickSearchClick = { quickSearchClicked = true },
            onNewTabClick = { newTabClicked = true },
        )

        val quickSearchLabel = testContext.getString(R.string.canover_menu_quick_search)
        val newTabLabel = testContext.getString(R.string.canover_menu_new_tab)
        val newPrivateTabLabel = testContext.getString(R.string.canover_menu_new_private_tab)

        composeTestRule.onNodeWithText(quickSearchLabel, useUnmergedTree = true).assertExists().performClick()
        composeTestRule.onNodeWithContentDescription(newTabLabel, useUnmergedTree = true).assertExists().performClick()
        composeTestRule.onNodeWithContentDescription(newPrivateTabLabel, useUnmergedTree = true).assertDoesNotExist()

        assertTrue(quickSearchClicked)
        assertTrue(newTabClicked)
    }

    @Test
    fun `WHEN a page is open THEN quick search displays its address`() {
        val currentUrl = "https://example.com/path"
        setMainMenuContent(accessPoint = MenuAccessPoint.Browser, isCanoverStyle = true, currentUrl = currentUrl)

        composeTestRule
            .onNodeWithText(URLStringUtils.toDisplayUrl(currentUrl).toString(), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `WHEN the current tab is the homepage THEN quick search shows its prompt`() {
        setMainMenuContent(
            accessPoint = MenuAccessPoint.Browser,
            isCanoverStyle = true,
            currentUrl = ABOUT_HOME_URL,
        )

        composeTestRule
            .onNodeWithText(testContext.getString(R.string.canover_menu_quick_search), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `WHEN canover menu style is disabled THEN quick command header is hidden`() {
        setMainMenuContent(accessPoint = MenuAccessPoint.Browser, isCanoverStyle = false)

        composeTestRule
            .onNodeWithText(testContext.getString(R.string.canover_menu_quick_search), useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule
            .onNodeWithContentDescription(testContext.getString(R.string.canover_menu_new_tab), useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule
            .onNodeWithContentDescription(
                testContext.getString(R.string.canover_menu_new_private_tab),
                useUnmergedTree = true,
            )
            .assertDoesNotExist()
    }

    private fun setMainMenuContent(
        accessPoint: MenuAccessPoint,
        showPasswords: Boolean = true,
        isCanoverStyle: Boolean = false,
        currentUrl: String? = null,
        showAiPageAssistant: Boolean = false,
        onQuickSearchClick: () -> Unit = {},
        onNewTabClick: () -> Unit = {},
        onAiPageAssistantClick: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                MainMenu(
                    accessPoint = accessPoint,
                    showQuitMenu = false,
                    isBottomToolbar = false,
                    isExpandedToolbarEnabled = false,
                    isSiteLoading = false,
                    isExtensionsExpanded = false,
                    isMoreMenuExpanded = false,
                    isBookmarked = false,
                    isDesktopMode = false,
                    isPdf = false,
                    isReaderViewActive = false,
                    isExtensionsProcessDisabled = false,
                    isMoreMenuHighlighted = false,
                    isAllWebExtensionsDisabled = false,
                    canGoBack = true,
                    canGoForward = true,
                    scrollState = ScrollState(0),
                    showBanner = false,
                    isDownloadHighlighted = false,
                    webExtensionMenuCount = 0,
                    showIPProtection = false,
                    showPasswords = showPasswords,
                    ipProtectionMenuState = IPProtectionMenuState(),
                    isCanoverStyle = isCanoverStyle,
                    currentUrl = currentUrl,
                    onQuickSearchClick = onQuickSearchClick,
                    onNewTabClick = onNewTabClick,
                    showAiPageAssistant = showAiPageAssistant,
                    onAiPageAssistantClick = onAiPageAssistantClick,
                    onMoreMenuClick = {},
                    onCustomizeReaderViewMenuClick = {},
                    onSettingsButtonClick = {},
                    onCustomizeHomepageButtonClick = {},
                    onBookmarkPageMenuClick = {},
                    onEditBookmarkButtonClick = {},
                    onSwitchToDesktopSiteMenuClick = {},
                    onFindInPageMenuClick = {},
                    onBannerClick = {},
                    onBannerDismiss = {},
                    onExtensionsMenuClick = {},
                    onBookmarksMenuClick = {},
                    onHistoryMenuClick = {},
                    onDownloadsMenuClick = {},
                    onPasswordsMenuClick = {},
                    onQuitMenuClick = {},
                    onBackButtonClick = {},
                    onForwardButtonClick = {},
                    onRefreshButtonClick = {},
                    onStopButtonClick = {},
                    onIPProtectionClick = {},
                    onIPProtectionNavigate = {},
                    onShareButtonClick = {},
                    extensionsMenuItemDescription = null,
                    moreSettingsSubmenu = {},
                    extensionSubmenu = {},
                )
            }
        }
    }
}
