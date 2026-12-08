/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.restore

import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.data.FlexWorkspacePane

/** Lightweight snapshot of an open non-private tab used during workspace restore. */
data class FlexOpenTab(
    val id: String,
    val url: String,
    val tabGroupId: String?,
    val isPrivate: Boolean = false,
)

/** Outcome of resolving a single workspace pane after restart or process death. */
sealed class FlexPaneRestoreResult {
    abstract val paneIndex: Int

    /** Resolved to an existing open tab (either by exact `tabId`, same-group URL, or group fallback). */
    data class ExistingTab(
        override val paneIndex: Int,
        val tabId: String,
        val url: String,
        val matchReason: MatchReason,
    ) : FlexPaneRestoreResult()

    /** Created a new tab in the workspace's tab group using the pane's saved `lastUrl`. */
    data class RecreatedTab(
        override val paneIndex: Int,
        val tabId: String,
        val url: String,
    ) : FlexPaneRestoreResult()

    /** No matching tab or URL exists; UI must render the pane empty state ("Open a page"). */
    data class EmptyState(
        override val paneIndex: Int,
    ) : FlexPaneRestoreResult()

    enum class MatchReason {
        EXACT_TAB_ID,
        SAME_GROUP_URL,
        FIRST_GROUP_TAB,
    }
}

/**
 * Implements the deterministic Flex workspace restore algorithm (CANOVER_FLEX_PLAN Section 4.3):
 * 1. Resolve `pane.tabId` in open non-private tabs.
 * 2. If missing, find an open non-private tab in the same `tabGroupId` with the exact same `lastUrl`.
 * 3. If still missing and `lastUrl` is non-blank, create a new tab with `lastUrl` in `tabGroupId`.
 * 4. If no `lastUrl`, fall back to the first unused open non-private tab in `tabGroupId`.
 * 5. Otherwise return [FlexPaneRestoreResult.EmptyState].
 *
 * Never resolves or persists private tabs, and never silently substitutes a different origin
 * when `lastUrl` is known.
 */
class FlexRestoreResolver(
    private val createTabInGroup: suspend (url: String, tabGroupId: String) -> String,
) {
    suspend fun resolveWorkspacePanes(
        workspace: FlexWorkspace,
        openTabs: List<FlexOpenTab>,
    ): List<FlexPaneRestoreResult> {
        val eligibleTabs = openTabs.filterNot { it.isPrivate }
        val groupTabs = eligibleTabs.filter { it.tabGroupId == workspace.tabGroupId }
        val claimedTabIds = mutableSetOf<String>()

        val panesToResolve = workspace.panes
            .sortedBy { it.paneIndex }
            .take(FlexEdition.MAX_PANES)
            .ifEmpty {
                listOf(
                    FlexWorkspacePane(
                        workspaceId = workspace.id,
                        paneIndex = 0,
                        tabId = null,
                        lastUrl = null,
                        lastTitle = null,
                    ),
                )
            }

        return panesToResolve.map { pane ->
            resolveSinglePane(
                pane = pane,
                tabGroupId = workspace.tabGroupId,
                eligibleTabs = eligibleTabs,
                groupTabs = groupTabs,
                claimedTabIds = claimedTabIds,
            )
        }
    }

    private suspend fun resolveSinglePane(
        pane: FlexWorkspacePane,
        tabGroupId: String,
        eligibleTabs: List<FlexOpenTab>,
        groupTabs: List<FlexOpenTab>,
        claimedTabIds: MutableSet<String>,
    ): FlexPaneRestoreResult {
        // Step 1: exact tabId match in open non-private tabs
        val byId = pane.tabId?.let { id ->
            eligibleTabs.firstOrNull { it.id == id && it.id !in claimedTabIds }
        }
        if (byId != null) {
            claimedTabIds.add(byId.id)
            return FlexPaneRestoreResult.ExistingTab(
                paneIndex = pane.paneIndex,
                tabId = byId.id,
                url = byId.url,
                matchReason = FlexPaneRestoreResult.MatchReason.EXACT_TAB_ID,
            )
        }

        val savedUrl = pane.lastUrl?.trim()?.takeIf { it.isNotEmpty() }

        // Step 2: same-group open tab with exact same lastUrl
        if (savedUrl != null) {
            val byUrl = groupTabs.firstOrNull { it.url == savedUrl && it.id !in claimedTabIds }
            if (byUrl != null) {
                claimedTabIds.add(byUrl.id)
                return FlexPaneRestoreResult.ExistingTab(
                    paneIndex = pane.paneIndex,
                    tabId = byUrl.id,
                    url = byUrl.url,
                    matchReason = FlexPaneRestoreResult.MatchReason.SAME_GROUP_URL,
                )
            }

            // Step 3: recreate tab with savedUrl in the same tab group (never substitute another origin)
            val createdId = createTabInGroup(savedUrl, tabGroupId)
            claimedTabIds.add(createdId)
            return FlexPaneRestoreResult.RecreatedTab(
                paneIndex = pane.paneIndex,
                tabId = createdId,
                url = savedUrl,
            )
        }

        // Step 4: no savedUrl -> first unused open tab in the same group
        val fallback = groupTabs.firstOrNull { it.id !in claimedTabIds }
        if (fallback != null) {
            claimedTabIds.add(fallback.id)
            return FlexPaneRestoreResult.ExistingTab(
                paneIndex = pane.paneIndex,
                tabId = fallback.id,
                url = fallback.url,
                matchReason = FlexPaneRestoreResult.MatchReason.FIRST_GROUP_TAB,
            )
        }

        // Step 5: group has no tabs -> explicit empty state
        return FlexPaneRestoreResult.EmptyState(paneIndex = pane.paneIndex)
    }
}
