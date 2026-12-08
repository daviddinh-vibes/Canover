/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.input

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlexShortcutDispatcherTest {

    @Test
    fun `maps pane focus and move shortcuts for 1 to 3 panes`() {
        assertEquals(
            FlexShortcutAction.FocusPane(1),
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_1, isCtrlPressed = true, isShiftPressed = false),
        )
        assertEquals(
            FlexShortcutAction.FocusPane(2),
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_2, isCtrlPressed = true, isShiftPressed = false),
        )
        assertEquals(
            FlexShortcutAction.FocusPane(3),
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_3, isCtrlPressed = true, isShiftPressed = false),
        )
        assertEquals(
            FlexShortcutAction.MoveTabToPane(1),
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_1, isCtrlPressed = true, isShiftPressed = true),
        )
        assertEquals(
            FlexShortcutAction.MoveTabToPane(3),
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_3, isCtrlPressed = true, isShiftPressed = true),
        )
    }

    @Test
    fun `maps command palette, tabs, panels, workspace close, and escape`() {
        assertEquals(
            FlexShortcutAction.OpenCommandPalette,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_K, isCtrlPressed = true, isShiftPressed = false),
        )
        assertEquals(
            FlexShortcutAction.OpenCommandPalette,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_P, isCtrlPressed = true, isShiftPressed = true),
        )
        assertEquals(
            FlexShortcutAction.NextTab,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_TAB, isCtrlPressed = true, isShiftPressed = false),
        )
        assertEquals(
            FlexShortcutAction.PreviousTab,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_TAB, isCtrlPressed = true, isShiftPressed = true),
        )
        assertEquals(
            FlexShortcutAction.ToggleBookmarksPanel,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_B, isCtrlPressed = true, isShiftPressed = false),
        )
        assertEquals(
            FlexShortcutAction.ToggleHistoryPanel,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_H, isCtrlPressed = true, isShiftPressed = false),
        )
        assertEquals(
            FlexShortcutAction.RequestCloseWorkspace,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_W, isCtrlPressed = true, isShiftPressed = true),
        )
        assertEquals(
            FlexShortcutAction.Escape,
            FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_ESCAPE, isCtrlPressed = false, isShiftPressed = false),
        )
        // Non-Ctrl normal typing must not be intercepted
        assertNull(FlexShortcutDispatcher.mapKeyDown(KeyEvent.KEYCODE_K, isCtrlPressed = false, isShiftPressed = false))
    }
}
