/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.privacy

import org.mozilla.fenix.flex.session.FlexSplitState

/**
 * Enforces Canover Flex privacy and security boundaries (Phase F5):
 * 1. Private tabs/workspaces are ephemeral (session-only) and never persisted to Room or backup.
 * 2. AI page assistant strictly targets the single focused pane — never unfocused panes.
 * 3. Private-mode AI remains opt-in behind the existing `allowInPrivateMode` gate.
 */
object FlexPrivacyGuard {

    /** Returns true only for non-private tabs eligible for Room/backup persistence. */
    fun canPersistTab(isPrivate: Boolean): Boolean = !isPrivate

    /**
     * Resolves the single tab ID eligible for an AI page snapshot in Flex.
     *
     * Guarantees:
     * - Only the focused pane's tab ID is ever returned (never unfocused split panes).
     * - Returns null in private mode unless [allowAiInPrivateMode] is explicitly granted.
     */
    fun resolveFocusedAiTabId(
        splitState: FlexSplitState,
        isFocusedTabPrivate: Boolean,
        allowAiInPrivateMode: Boolean,
    ): String? {
        if (isFocusedTabPrivate && !allowAiInPrivateMode) {
            return null
        }
        return splitState.focusedPane?.tabId
    }

    /**
     * Formats an explicit AI consent header naming the single focused pane and page URL
     * so users always know which pane is being shared.
     */
    fun formatFocusedPaneConsentLabel(
        splitState: FlexSplitState,
        focusedUrl: String,
    ): String {
        val focused = splitState.focusedPane ?: return focusedUrl
        val paneNumber = splitState.panes.indexOfFirst { it.paneId == focused.paneId } + 1
        val total = splitState.panes.size.coerceAtLeast(1)
        return if (total > 1) {
            "Pane $paneNumber of $total (focused): $focusedUrl"
        } else {
            focusedUrl
        }
    }
}
