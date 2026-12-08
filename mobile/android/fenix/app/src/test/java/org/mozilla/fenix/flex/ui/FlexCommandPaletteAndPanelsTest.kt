/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.flex.data.FlexPanelType
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout

@RunWith(AndroidJUnit4::class)
class FlexCommandPaletteAndPanelsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `command palette filters commands and executes selected command`() {
        var executed = ""
        var dismissed = false
        val commands = listOf(
            FlexCommand("split", "Split pane", "Ctrl+\\", "pane", onExecute = { executed = "split" }),
            FlexCommand("bookmarks", "Open Bookmarks panel", "Ctrl+B", "library", onExecute = { executed = "bookmarks" }),
        )

        composeRule.setContent {
            MaterialTheme {
                FlexCommandPalette(
                    commands = commands,
                    onDismiss = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithTag("flex_command_palette_input").performTextInput("book")
        composeRule.onNodeWithTag("flex_cmd_split").assertDoesNotExist()
        composeRule.onNodeWithTag("flex_cmd_bookmarks").assertIsDisplayed().performClick()

        assertEquals("bookmarks", executed)
        assertTrue(dismissed)
    }

    @Test
    fun `bookmarks panel searches and opens in focused or split pane`() {
        var openedFocused = ""
        var openedSplit = ""
        val bookmarks = listOf(
            FlexBookmarkItem("b1", "Mozilla Docs", "https://developer.mozilla.org"),
            FlexBookmarkItem("b2", "Example Site", "https://example.com"),
        )

        composeRule.setContent {
            MaterialTheme {
                FlexPanelHost(
                    activePanel = FlexPanelType.BOOKMARKS,
                    workspaces = emptyList(),
                    activeWorkspaceId = null,
                    activeWorkspaceTabs = emptyList(),
                    bookmarks = bookmarks,
                    onSelectPanel = {},
                    onSelectWorkspace = {},
                    onCreateWorkspace = {},
                    onDeleteWorkspace = {},
                    onSelectTab = {},
                    onCloseTab = {},
                    onOpenUrlInFocusedPane = { openedFocused = it },
                    onOpenUrlInNewPane = { openedSplit = it },
                    onClosePanel = {},
                )
            }
        }

        composeRule.onNodeWithTag("flex_bookmarks_search").performTextInput("mozilla")
        composeRule.onNodeWithTag("flex_bookmark_b2").assertDoesNotExist()
        composeRule.onNodeWithTag("flex_bookmark_b1").assertIsDisplayed().performClick()
        assertEquals("https://developer.mozilla.org", openedFocused)

        composeRule.onNodeWithTag("flex_bookmark_b1_split").performClick()
        assertEquals("https://developer.mozilla.org", openedSplit)
    }

    @Test
    fun `workspaces panel supports reorder and width resize controls`() {
        var reordered = -1 to -1
        var resizedDelta = 0
        val workspaces = listOf(
            FlexWorkspace("w1", "g1", "One", "velvet", FlexWorkspaceLayout.SINGLE, 0.5f, FlexSidebarSide.LEFT, 0, 1L, 1L, false),
            FlexWorkspace("w2", "g2", "Two", "mint", FlexWorkspaceLayout.SINGLE, 0.5f, FlexSidebarSide.LEFT, 1, 1L, 1L, false),
        )

        composeRule.setContent {
            MaterialTheme {
                FlexPanelHost(
                    activePanel = FlexPanelType.WORKSPACES,
                    workspaces = workspaces,
                    activeWorkspaceId = "w1",
                    activeWorkspaceTabs = emptyList(),
                    onResizePanelWidth = { resizedDelta = it },
                    onSelectPanel = {},
                    onSelectWorkspace = {},
                    onCreateWorkspace = {},
                    onDeleteWorkspace = {},
                    onReorderWorkspace = { from, to -> reordered = from to to },
                    onSelectTab = {},
                    onCloseTab = {},
                    onClosePanel = {},
                )
            }
        }

        composeRule.onNodeWithTag("flex_ws_up_w2").performClick()
        assertEquals(1 to 0, reordered)

        composeRule.onNodeWithTag("flex_panel_widen_button").performClick()
        assertEquals(32, resizedDelta)
    }
}
