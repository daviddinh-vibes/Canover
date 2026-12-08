/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.restore

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout
import org.mozilla.fenix.flex.data.FlexWorkspacePane

class FlexRestoreResolverTest {

    private fun sampleWorkspace(panes: List<FlexWorkspacePane>) = FlexWorkspace(
        id = "ws-1",
        tabGroupId = "grp-1",
        name = "Work",
        accent = "velvet",
        layout = FlexWorkspaceLayout.SIDE_BY_SIDE,
        splitRatio = 0.5f,
        sidebarSide = FlexSidebarSide.LEFT,
        sortOrder = 0,
        createdAt = 1L,
        lastModified = 1L,
        isArchived = false,
        panes = panes,
    )

    @Test
    fun `resolves exact tabId, same-group URL match, recreated URL, and group fallback`() = runTest {
        val created = mutableListOf<Pair<String, String>>()
        val resolver = FlexRestoreResolver { url, groupId ->
            created.add(url to groupId)
            "created-${created.size}"
        }

        val workspace = sampleWorkspace(
            listOf(
                FlexWorkspacePane("ws-1", 0, tabId = "t-live", lastUrl = "https://a.test", lastTitle = "A"),
                FlexWorkspacePane("ws-1", 1, tabId = "t-gone", lastUrl = "https://b.test", lastTitle = "B"),
                FlexWorkspacePane("ws-1", 2, tabId = "t-missing", lastUrl = "https://c.test", lastTitle = "C"),
            ),
        )

        val openTabs = listOf(
            FlexOpenTab(id = "t-live", url = "https://a.test/sub", tabGroupId = "grp-1"),
            FlexOpenTab(id = "t-url-match", url = "https://b.test", tabGroupId = "grp-1"),
            FlexOpenTab(id = "t-other-group", url = "https://c.test", tabGroupId = "grp-other"),
        )

        val results = resolver.resolveWorkspacePanes(workspace, openTabs)
        assertEquals(3, results.size)

        val r0 = results[0] as FlexPaneRestoreResult.ExistingTab
        assertEquals("t-live", r0.tabId)
        assertEquals(FlexPaneRestoreResult.MatchReason.EXACT_TAB_ID, r0.matchReason)

        val r1 = results[1] as FlexPaneRestoreResult.ExistingTab
        assertEquals("t-url-match", r1.tabId)
        assertEquals(FlexPaneRestoreResult.MatchReason.SAME_GROUP_URL, r1.matchReason)

        // Pane 2 URL existed only in another group -> must recreate in grp-1, never steal from grp-other
        val r2 = results[2] as FlexPaneRestoreResult.RecreatedTab
        assertEquals("created-1", r2.tabId)
        assertEquals("https://c.test", r2.url)
        assertEquals(listOf("https://c.test" to "grp-1"), created)
    }

    @Test
    fun `ignores private tabs and falls back to empty state when group has no tabs`() = runTest {
        val resolver = FlexRestoreResolver { _, _ -> error("Should not create tab without URL") }

        val workspace = sampleWorkspace(
            listOf(
                FlexWorkspacePane("ws-1", 0, tabId = "priv-tab", lastUrl = null, lastTitle = null),
            ),
        )

        val openTabs = listOf(
            FlexOpenTab(id = "priv-tab", url = "https://secret.test", tabGroupId = "grp-1", isPrivate = true),
        )

        val results = resolver.resolveWorkspacePanes(workspace, openTabs)
        assertEquals(1, results.size)
        assertTrue(results[0] is FlexPaneRestoreResult.EmptyState)
    }

    @Test
    fun `falls back to first group tab when saved pane has no URL`() = runTest {
        val resolver = FlexRestoreResolver { _, _ -> error("Should not recreate") }
        val workspace = sampleWorkspace(
            listOf(FlexWorkspacePane("ws-1", 0, tabId = null, lastUrl = null, lastTitle = null)),
        )
        val openTabs = listOf(
            FlexOpenTab(id = "grp-tab-1", url = "https://first.test", tabGroupId = "grp-1"),
        )

        val results = resolver.resolveWorkspacePanes(workspace, openTabs)
        val r0 = results[0] as FlexPaneRestoreResult.ExistingTab
        assertEquals("grp-tab-1", r0.tabId)
        assertEquals(FlexPaneRestoreResult.MatchReason.FIRST_GROUP_TAB, r0.matchReason)
    }
}
