/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.session

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout

@RunWith(AndroidJUnit4::class)
class FlexFocusControllerTest {

    @Test
    fun `splits up to 3 panes, rejects 4th, syncs focus, swaps, and closes cleanly`() {
        val selected = mutableListOf<String>()
        val controller = FlexFocusController(onSelectTab = { selected.add(it) })

        controller.initialize(listOf(FlexPaneSlot(1, "t1", "https://a.test", "Alpha")))
        assertEquals(FlexWorkspaceLayout.SINGLE, controller.state.effectiveLayout)
        assertEquals("t1", selected.last())

        val p2 = controller.openInNewPane("t2", "https://b.test", "Beta")
        assertNotNull(p2)
        assertEquals(2, controller.state.panes.size)
        assertEquals(FlexWorkspaceLayout.SIDE_BY_SIDE, controller.state.effectiveLayout)
        assertEquals("t2", selected.last())

        val p3 = controller.openInNewPane("t3", "https://c.test", "Gamma")
        assertNotNull(p3)
        assertEquals(3, controller.state.panes.size)
        assertFalse(controller.state.canAddPane)
        assertNull(controller.openInNewPane("t4", "https://d.test", "Delta"))

        assertTrue(controller.focusPane(1))
        assertEquals("Pane 1 of 3, focused — Alpha", controller.state.focusAnnouncement())

        assertTrue(controller.swapPanes())
        assertEquals(listOf(1, 2, 3), controller.state.panes.map { it.paneId })
        assertEquals(listOf("t2", "t1", "t3"), controller.state.panes.map { it.tabId })

        assertNotNull(controller.closePane(2))
        assertNotNull(controller.closePane(3))
        assertEquals(1, controller.state.panes.size)
        assertEquals(FlexWorkspaceLayout.SINGLE, controller.state.effectiveLayout)
        assertNull(controller.closePane(1))
    }

    @Test
    fun `a tab can only be bound to one pane and selecting it from another pane swaps contents`() {
        val controller = FlexFocusController()
        controller.initialize(
            listOf(
                FlexPaneSlot(1, "t1", "https://a.test", "A"),
                FlexPaneSlot(2, "t2", "https://b.test", "B"),
            ),
        )

        assertTrue(controller.moveTabToPane("t1", 2, "https://a.test", "A"))
        assertEquals(listOf("t2", "t1"), controller.state.panes.map { it.tabId })
        assertEquals(2, controller.state.focusedPaneId)

        assertEquals(controller.state.panes.first(), controller.openInNewPane("t2"))
        assertEquals(2, controller.state.panes.size)
        assertEquals(listOf("t2", "t1"), controller.state.panes.map { it.tabId })
    }

    @Test
    fun `fullscreen expands focused pane and restores split ratio on exit`() {
        val controller = FlexFocusController()
        controller.initialize(
            listOf(
                FlexPaneSlot(1, "t1", "https://a.test", "A"),
                FlexPaneSlot(2, "t2", "https://b.test", "B"),
            ),
            layout = FlexWorkspaceLayout.SIDE_BY_SIDE,
            splitRatio = 0.65f,
        )

        controller.setFullscreenPane(2)
        assertEquals(1, controller.state.visiblePanes.size)
        assertEquals(2, controller.state.visiblePanes.first().paneId)
        assertEquals(0.65f, controller.state.splitRatio, 0.001f)

        controller.setFullscreenPane(null)
        assertEquals(2, controller.state.visiblePanes.size)
        assertEquals(0.65f, controller.state.splitRatio, 0.001f)
    }

    @Test
    fun `responsive collapse on narrow window does not overwrite preferred layout`() {
        val controller = FlexFocusController()
        controller.initialize(
            listOf(
                FlexPaneSlot(1, "t1", "https://a.test", "A"),
                FlexPaneSlot(2, "t2", "https://b.test", "B"),
            ),
            layout = FlexWorkspaceLayout.SIDE_BY_SIDE,
        )

        controller.onWindowWidthChanged(412)
        assertTrue(controller.state.isResponsivelyCollapsed)
        assertEquals(1, controller.state.visiblePanes.size)
        assertEquals(FlexWorkspaceLayout.SIDE_BY_SIDE, controller.state.preferredLayout)

        controller.onWindowWidthChanged(900)
        assertFalse(controller.state.isResponsivelyCollapsed)
        assertEquals(2, controller.state.visiblePanes.size)
    }

    @Test
    fun `low memory collapse unloads background sessions, preserves URLs, and restores`() {
        val unloaded = mutableListOf<String>()
        val controller = FlexFocusController(onUnloadEngineSession = { unloaded.add(it) })
        controller.initialize(
            listOf(
                FlexPaneSlot(1, "t1", "https://a.test", "A"),
                FlexPaneSlot(2, "t2", "https://b.test", "B"),
                FlexPaneSlot(3, "t3", "https://c.test", "C"),
            ),
        )

        assertTrue(controller.collapseForLowMemory())
        assertEquals(listOf("t2", "t3"), unloaded)
        assertEquals(1, controller.state.panes.size)
        assertEquals(2, controller.state.collapsedPanes.size)

        assertTrue(controller.restoreCollapsedPanes())
        assertEquals(3, controller.state.panes.size)
        assertTrue(controller.state.collapsedPanes.isEmpty())
    }

    @Test
    fun `bundle round trip preserves split panes, focus, layout, and ratio across process death`() {
        val controller = FlexFocusController()
        controller.initialize(
            listOf(
                FlexPaneSlot(1, "t1", "https://a.test", "A"),
                FlexPaneSlot(2, "t2", "https://b.test", "B"),
            ),
            layout = FlexWorkspaceLayout.SIDE_BY_SIDE,
            splitRatio = 0.6f,
        )
        controller.focusPane(2)

        val bundle = Bundle()
        FlexSplitState.writeToBundle(controller.state, bundle)

        val restored = FlexSplitState.readFromBundle(bundle)
        assertNotNull(restored)
        assertEquals(2, restored!!.panes.size)
        assertEquals(2, restored.focusedPaneId)
        assertEquals(FlexWorkspaceLayout.SIDE_BY_SIDE, restored.preferredLayout)
        assertEquals(0.6f, restored.splitRatio, 0.001f)
    }
}
