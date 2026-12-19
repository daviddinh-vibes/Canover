/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.session

import android.os.Bundle
import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout

/** Live pane slot inside a Canover Flex workspace (1..[FlexEdition.MAX_PANES]). */
data class FlexPaneSlot(
    val paneId: Int,
    val tabId: String,
    val lastUrl: String = "",
    val lastTitle: String = "",
)

/** Immutable snapshot of multi-pane split state for [FlexFocusController]. */
data class FlexSplitState(
    val panes: List<FlexPaneSlot> = emptyList(),
    val focusedPaneId: Int? = null,
    val preferredLayout: FlexWorkspaceLayout = FlexWorkspaceLayout.SINGLE,
    val splitRatio: Float = FlexWorkspaceLayout.DEFAULT_SPLIT_RATIO,
    val fullscreenPaneId: Int? = null,
    val isResponsivelyCollapsed: Boolean = false,
    val collapsedPanes: List<FlexPaneSlot> = emptyList(),
    val nextPaneId: Int = 1,
) {
    val focusedPane: FlexPaneSlot?
        get() = panes.firstOrNull { it.paneId == focusedPaneId } ?: panes.firstOrNull()

    /** Effective panes to render right now (respecting fullscreen and responsive `< 600dp` collapse). */
    val visiblePanes: List<FlexPaneSlot>
        get() = when {
            panes.isEmpty() -> emptyList()
            fullscreenPaneId != null -> listOfNotNull(panes.firstOrNull { it.paneId == fullscreenPaneId } ?: focusedPane)
            isResponsivelyCollapsed -> listOfNotNull(focusedPane)
            else -> panes
        }

    val effectiveLayout: FlexWorkspaceLayout
        get() = when {
            visiblePanes.size <= 1 -> FlexWorkspaceLayout.SINGLE
            preferredLayout == FlexWorkspaceLayout.SINGLE -> FlexWorkspaceLayout.SIDE_BY_SIDE
            else -> preferredLayout
        }

    val canAddPane: Boolean
        get() = panes.size < FlexEdition.MAX_PANES && !isResponsivelyCollapsed

    val canSwapPanes: Boolean
        get() = visiblePanes.size >= 2

    val hasCollapsedPanes: Boolean
        get() = collapsedPanes.isNotEmpty()

    /** Screen-reader announcement for the focused pane (e.g. "Pane 1 of 3, focused"). */
    fun focusAnnouncement(): String {
        val focused = focusedPane ?: return ""
        val idx = panes.indexOfFirst { it.paneId == focused.paneId } + 1
        val base = "Pane $idx of ${panes.size}, focused"
        return if (focused.lastTitle.isNotBlank()) "$base — ${focused.lastTitle}" else base
    }

    companion object {
        const val COMPACT_COLLAPSE_WIDTH_DP = 600
        private const val KEY_PANE_IDS = "flex_split_pane_ids"
        private const val KEY_TAB_IDS = "flex_split_tab_ids"
        private const val KEY_URLS = "flex_split_urls"
        private const val KEY_TITLES = "flex_split_titles"
        private const val KEY_FOCUSED = "flex_split_focused"
        private const val KEY_LAYOUT = "flex_split_layout"
        private const val KEY_RATIO = "flex_split_ratio"
        private const val KEY_NEXT_ID = "flex_split_next_id"

        fun writeToBundle(state: FlexSplitState, outState: Bundle) {
            outState.putIntArray(KEY_PANE_IDS, state.panes.map { it.paneId }.toIntArray())
            outState.putStringArrayList(KEY_TAB_IDS, ArrayList(state.panes.map { it.tabId }))
            outState.putStringArrayList(KEY_URLS, ArrayList(state.panes.map { it.lastUrl }))
            outState.putStringArrayList(KEY_TITLES, ArrayList(state.panes.map { it.lastTitle }))
            outState.putInt(KEY_FOCUSED, state.focusedPaneId ?: -1)
            outState.putString(KEY_LAYOUT, state.preferredLayout.name)
            outState.putFloat(KEY_RATIO, state.splitRatio)
            outState.putInt(KEY_NEXT_ID, state.nextPaneId)
        }

        fun readFromBundle(savedState: Bundle?): FlexSplitState? {
            if (savedState == null) return null
            val ids = savedState.getIntArray(KEY_PANE_IDS) ?: return null
            val tabs = savedState.getStringArrayList(KEY_TAB_IDS) ?: return null
            val urls = savedState.getStringArrayList(KEY_URLS) ?: return null
            val titles = savedState.getStringArrayList(KEY_TITLES) ?: return null
            if (ids.isEmpty() || ids.size != tabs.size || ids.size != urls.size || ids.size != titles.size) {
                return null
            }
            val panes = ids.indices.take(FlexEdition.MAX_PANES).map { i ->
                FlexPaneSlot(paneId = ids[i], tabId = tabs[i], lastUrl = urls[i], lastTitle = titles[i])
            }
            val rawFocused = savedState.getInt(KEY_FOCUSED, -1)
            val focused = if (panes.any { it.paneId == rawFocused }) rawFocused else panes.first().paneId
            val maxSeen = panes.maxOf { it.paneId }
            return FlexSplitState(
                panes = panes,
                focusedPaneId = focused,
                preferredLayout = FlexWorkspaceLayout.fromStorage(savedState.getString(KEY_LAYOUT)),
                splitRatio = FlexWorkspaceLayout.clampSplitRatio(
                    savedState.getFloat(KEY_RATIO, FlexWorkspaceLayout.DEFAULT_SPLIT_RATIO),
                ),
                nextPaneId = maxOf(savedState.getInt(KEY_NEXT_ID, maxSeen + 1), maxSeen + 1),
            )
        }
    }
}

/**
 * Pure controller for Flex multi-pane focus, split ratio, swap, fullscreen expansion,
 * responsive collapse, and low-memory session unloading (Phase F3).
 */
class FlexFocusController(
    private val onSelectTab: (tabId: String) -> Unit = {},
    private val onUnloadEngineSession: (tabId: String) -> Unit = {},
    private val onStateChanged: (FlexSplitState) -> Unit = {},
) {
    var state: FlexSplitState = FlexSplitState()
        private set

    private fun update(newState: FlexSplitState) {
        state = newState
        onStateChanged(newState)
    }

    fun initialize(
        initialPanes: List<FlexPaneSlot>,
        layout: FlexWorkspaceLayout = FlexWorkspaceLayout.SINGLE,
        splitRatio: Float = FlexWorkspaceLayout.DEFAULT_SPLIT_RATIO,
    ) {
        val clamped = initialPanes.take(FlexEdition.MAX_PANES)
        val focused = clamped.firstOrNull()
        val maxId = clamped.maxOfOrNull { it.paneId } ?: 0
        val resolvedLayout = if (clamped.size > 1 && layout == FlexWorkspaceLayout.SINGLE) {
            FlexWorkspaceLayout.SIDE_BY_SIDE
        } else {
            layout
        }
        update(
            FlexSplitState(
                panes = clamped,
                focusedPaneId = focused?.paneId,
                preferredLayout = resolvedLayout,
                splitRatio = FlexWorkspaceLayout.clampSplitRatio(splitRatio),
                nextPaneId = maxId + 1,
            ),
        )
        focused?.let { onSelectTab(it.tabId) }
    }

    fun restore(saved: FlexSplitState, selectFocused: Boolean = true) {
        update(saved)
        if (selectFocused) {
            saved.focusedPane?.let { onSelectTab(it.tabId) }
        }
    }

    /** Opens [tabId] in a new split pane (up to [FlexEdition.MAX_PANES] = 3). */
    fun openInNewPane(tabId: String, url: String = "", title: String = ""): FlexPaneSlot? {
        state.panes.firstOrNull { it.tabId == tabId }?.let { existing ->
            focusPane(existing.paneId)
            return existing
        }
        if (state.panes.size >= FlexEdition.MAX_PANES) return null
        val slot = FlexPaneSlot(
            paneId = state.nextPaneId,
            tabId = tabId,
            lastUrl = url,
            lastTitle = title,
        )
        val nextLayout = if (state.panes.isNotEmpty() && state.preferredLayout == FlexWorkspaceLayout.SINGLE) {
            FlexWorkspaceLayout.SIDE_BY_SIDE
        } else {
            state.preferredLayout
        }
        update(
            state.copy(
                panes = state.panes + slot,
                focusedPaneId = slot.paneId,
                preferredLayout = nextLayout,
                fullscreenPaneId = null,
                nextPaneId = state.nextPaneId + 1,
            ),
        )
        onSelectTab(tabId)
        return slot
    }

    fun focusPane(paneId: Int): Boolean {
        val target = state.panes.firstOrNull { it.paneId == paneId } ?: return false
        if (state.focusedPaneId == paneId) return false
        update(state.copy(focusedPaneId = paneId))
        onSelectTab(target.tabId)
        return true
    }

    fun moveTabToPane(tabId: String, targetPaneId: Int, url: String = "", title: String = ""): Boolean {
        val target = state.panes.firstOrNull { it.paneId == targetPaneId } ?: return false
        val source = state.panes.firstOrNull { it.tabId == tabId }
        if (source?.paneId == targetPaneId) {
            focusPane(targetPaneId)
            return true
        }
        val updatedPanes = state.panes.map { pane ->
            when (pane.paneId) {
                targetPaneId -> pane.copy(
                    tabId = tabId,
                    lastUrl = url.ifEmpty { source?.lastUrl ?: pane.lastUrl },
                    lastTitle = title.ifEmpty { source?.lastTitle ?: pane.lastTitle },
                )
                source?.paneId -> pane.copy(
                    tabId = target.tabId,
                    lastUrl = target.lastUrl,
                    lastTitle = target.lastTitle,
                )
                else -> pane
            }
        }
        update(state.copy(panes = updatedPanes, focusedPaneId = targetPaneId))
        onSelectTab(tabId)
        return true
    }

    fun closePane(paneId: Int): FlexPaneSlot? {
        if (state.panes.size <= 1) return null
        val removed = state.panes.firstOrNull { it.paneId == paneId } ?: return null
        val remaining = state.panes.filterNot { it.paneId == paneId }
        val nextFocus = if (state.focusedPaneId == paneId) remaining.last().paneId else state.focusedPaneId
        val nextLayout = if (remaining.size == 1) FlexWorkspaceLayout.SINGLE else state.preferredLayout
        val nextFullscreen = if (state.fullscreenPaneId == paneId) null else state.fullscreenPaneId
        update(
            state.copy(
                panes = remaining,
                focusedPaneId = nextFocus,
                preferredLayout = nextLayout,
                fullscreenPaneId = nextFullscreen,
            ),
        )
        state.focusedPane?.let { onSelectTab(it.tabId) }
        return removed
    }

    fun swapPanes(): Boolean {
        if (state.panes.size < 2) return false
        val first = state.panes.first()
        val second = state.panes[1]
        val swapped = state.panes.map { pane ->
            when (pane.paneId) {
                first.paneId -> pane.copy(tabId = second.tabId, lastUrl = second.lastUrl, lastTitle = second.lastTitle)
                second.paneId -> pane.copy(tabId = first.tabId, lastUrl = first.lastUrl, lastTitle = first.lastTitle)
                else -> pane
            }
        }
        update(state.copy(panes = swapped))
        return true
    }

    fun updateSplitRatio(ratio: Float) {
        update(state.copy(splitRatio = FlexWorkspaceLayout.clampSplitRatio(ratio)))
    }

    fun adjustSplitRatioBy(delta: Float) {
        updateSplitRatio(state.splitRatio + delta)
    }

    fun setLayout(layout: FlexWorkspaceLayout) {
        update(state.copy(preferredLayout = layout))
    }

    /** Expands [paneId] to fullscreen while keeping other panes' sessions alive; null restores split. */
    fun setFullscreenPane(paneId: Int?) {
        if (paneId != null && state.panes.none { it.paneId == paneId }) return
        update(state.copy(fullscreenPaneId = paneId))
    }

    /** Temporarily collapses split on narrow windows (`< 600dp`) without overwriting [FlexSplitState.preferredLayout]. */
    fun onWindowWidthChanged(widthDp: Int) {
        val shouldCollapse = widthDp < FlexSplitState.COMPACT_COLLAPSE_WIDTH_DP
        if (shouldCollapse != state.isResponsivelyCollapsed) {
            update(state.copy(isResponsivelyCollapsed = shouldCollapse))
        }
    }

    /**
     * Low-memory collapse (incorporating F0.5 finding):
     * Keeps only the focused pane visible, preserves collapsed panes' tabIds/URLs,
     * and invokes [onUnloadEngineSession] for each collapsed pane so Gecko frees ~130-160 MB/pane.
     */
    fun collapseForLowMemory(): Boolean {
        if (state.panes.size <= 1) return false
        val focused = state.focusedPane ?: return false
        val toCollapse = state.panes.filterNot { it.paneId == focused.paneId }
        toCollapse.forEach { pane -> onUnloadEngineSession(pane.tabId) }
        update(
            state.copy(
                panes = listOf(focused),
                focusedPaneId = focused.paneId,
                fullscreenPaneId = null,
                collapsedPanes = state.collapsedPanes + toCollapse,
            ),
        )
        return true
    }

    fun restoreCollapsedPanes(): Boolean {
        if (state.collapsedPanes.isEmpty()) return false
        val slots = FlexEdition.MAX_PANES - state.panes.size
        if (slots <= 0) return false
        val toRestore = state.collapsedPanes.take(slots)
        update(
            state.copy(
                panes = state.panes + toRestore,
                collapsedPanes = state.collapsedPanes.drop(slots),
            ),
        )
        return true
    }
}
