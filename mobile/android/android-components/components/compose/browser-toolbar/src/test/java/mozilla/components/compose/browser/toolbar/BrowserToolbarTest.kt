/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_EDIT_MODE
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_EDIT_MODE_HORIZONTAL_DIVIDER
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_HORIZONTAL_DIVIDER
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_URL
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_URL_BOX
import mozilla.components.compose.browser.toolbar.concept.PageOrigin
import mozilla.components.compose.browser.toolbar.store.BrowserDisplayToolbarAction.PageOriginUpdated
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarAction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarAction.EnterEditMode
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarAction.ExitEditMode
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarStore
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarState
import mozilla.components.lib.state.Middleware
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class BrowserToolbarTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val store = BrowserToolbarStore()

    @Test
    fun `WHEN the divider visibility is not specified THEN the divider is shown while displaying and while editing`() {
        composeTestRule.setContent {
            BrowserToolbar(store = store)
        }

        composeTestRule.onNodeWithTag(ADDRESSBAR_HORIZONTAL_DIVIDER).assertExists()

        store.dispatch(EnterEditMode(isPrivate = false))
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE).assertExists()
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE_HORIZONTAL_DIVIDER).assertExists()
    }

    @Test
    fun `WHEN the divider is hidden THEN no divider is shown before, during and after editing`() {
        composeTestRule.setContent {
            BrowserToolbar(store = store, showDivider = false)
        }

        composeTestRule.onNodeWithTag(ADDRESSBAR_HORIZONTAL_DIVIDER).assertDoesNotExist()

        store.dispatch(EnterEditMode(isPrivate = false))
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE).assertExists()
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE_HORIZONTAL_DIVIDER).assertDoesNotExist()

        store.dispatch(ExitEditMode)
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ADDRESSBAR_HORIZONTAL_DIVIDER).assertDoesNotExist()
    }

    @Test
    fun `WHEN floating capsule and smooth transition are enabled THEN url box displays without dividers and transitions cleanly`() {
        composeTestRule.setContent {
            BrowserToolbar(
                store = store,
                showDivider = false,
                useFloatingCapsule = true,
                useSmoothEditTransition = true,
            )
        }

        composeTestRule.onNodeWithTag(ADDRESSBAR_URL_BOX).assertExists()
        composeTestRule.onNodeWithTag(ADDRESSBAR_HORIZONTAL_DIVIDER).assertDoesNotExist()

        store.dispatch(EnterEditMode(isPrivate = false))
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE).assertExists()
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE_HORIZONTAL_DIVIDER).assertDoesNotExist()

        store.dispatch(ExitEditMode)
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ADDRESSBAR_URL_BOX).assertExists()
    }

    @Test
    fun `WHEN compact search button is enabled THEN display mode renders clickable Search button without inline url bar and opens edit omnibox`() {
        val searchClickedEvent = object : BrowserToolbarEvent {}
        var clickDispatched = false
        val captureMiddleware: Middleware<BrowserToolbarState, BrowserToolbarAction> = { _, next, action ->
            if (action === searchClickedEvent) {
                clickDispatched = true
            }
            next(action)
        }
        val compactStore = BrowserToolbarStore(BrowserToolbarState(), middleware = listOf(captureMiddleware))
        compactStore.dispatch(
            PageOriginUpdated(
                PageOrigin(
                    hint = R.string.mozac_browser_toolbar_search_hint,
                    title = "example.com",
                    url = "https://example.com",
                    onClick = searchClickedEvent,
                )
            )
        )
        composeTestRule.setContent {
            BrowserToolbar(
                store = compactStore,
                showDivider = true,
                useFloatingCapsule = false,
                useCompactSearchButton = true,
                compactSearchLabel = "Search",
            )
        }

        // At default 320dp Robolectric width, compact search button hides text label and stays icon-only.
        composeTestRule.onNodeWithText("Search", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ADDRESSBAR_URL_BOX).assertExists().assertHasClickAction().performClick()
        assertTrue(clickDispatched)
        composeTestRule.onNodeWithTag(ADDRESSBAR_URL).assertDoesNotExist()

        compactStore.dispatch(EnterEditMode(isPrivate = false))
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE).assertExists()

        compactStore.dispatch(ExitEditMode)
        composeTestRule.onNodeWithTag(ADDRESSBAR_EDIT_MODE).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ADDRESSBAR_URL_BOX).assertExists()
    }

    @Test
    @Config(qualifiers = "w600dp-h960dp")
    fun `WHEN compact search button is enabled on tablet width THEN Search label is rendered`() {
        val compactStore = BrowserToolbarStore(BrowserToolbarState())
        compactStore.dispatch(
            PageOriginUpdated(
                PageOrigin(
                    hint = R.string.mozac_browser_toolbar_search_hint,
                    title = "example.com",
                    url = "https://example.com",
                    onClick = object : BrowserToolbarEvent {},
                )
            )
        )
        composeTestRule.setContent {
            BrowserToolbar(
                store = compactStore,
                showDivider = true,
                useFloatingCapsule = false,
                useCompactSearchButton = true,
                compactSearchLabel = "Search",
            )
        }

        composeTestRule.onNodeWithText("Search", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag(ADDRESSBAR_URL_BOX).assertExists().assertHasClickAction()
    }
}
