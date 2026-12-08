/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.input

import android.view.KeyEvent

/** Semantic actions mapped from desktop hardware keyboard shortcuts in Canover Flex (Phase F4). */
sealed class FlexShortcutAction {
    data object OpenCommandPalette : FlexShortcutAction()
    data object RevealAddressBar : FlexShortcutAction()
    data object NewTab : FlexShortcutAction()
    data object Reload : FlexShortcutAction()
    data object SplitPane : FlexShortcutAction()
    data object NextTab : FlexShortcutAction()
    data object PreviousTab : FlexShortcutAction()
    data class FocusPane(val oneBasedIndex: Int) : FlexShortcutAction()
    data class MoveTabToPane(val oneBasedIndex: Int) : FlexShortcutAction()
    data object ToggleBookmarksPanel : FlexShortcutAction()
    data object ToggleHistoryPanel : FlexShortcutAction()
    data object RequestCloseWorkspace : FlexShortcutAction()
    data object Escape : FlexShortcutAction()
}

/**
 * Pure hardware-keyboard shortcut mapper for Canover Flex.
 */
object FlexShortcutDispatcher {

    fun mapKeyDown(
        keyCode: Int,
        isCtrlPressed: Boolean,
        isShiftPressed: Boolean,
        isAltPressed: Boolean = false,
    ): FlexShortcutAction? {
        if (isAltPressed) return null

        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            return FlexShortcutAction.Escape
        }

        if (!isCtrlPressed) return null

        return when (keyCode) {
            KeyEvent.KEYCODE_K -> FlexShortcutAction.OpenCommandPalette
            KeyEvent.KEYCODE_P -> if (isShiftPressed) FlexShortcutAction.OpenCommandPalette else null
            KeyEvent.KEYCODE_L -> FlexShortcutAction.RevealAddressBar
            KeyEvent.KEYCODE_T -> FlexShortcutAction.NewTab
            KeyEvent.KEYCODE_R -> FlexShortcutAction.Reload
            KeyEvent.KEYCODE_BACKSLASH -> FlexShortcutAction.SplitPane
            KeyEvent.KEYCODE_B -> FlexShortcutAction.ToggleBookmarksPanel
            KeyEvent.KEYCODE_H -> FlexShortcutAction.ToggleHistoryPanel
            KeyEvent.KEYCODE_W -> if (isShiftPressed) FlexShortcutAction.RequestCloseWorkspace else null
            KeyEvent.KEYCODE_TAB -> if (isShiftPressed) FlexShortcutAction.PreviousTab else FlexShortcutAction.NextTab
            KeyEvent.KEYCODE_1 -> if (isShiftPressed) FlexShortcutAction.MoveTabToPane(1) else FlexShortcutAction.FocusPane(1)
            KeyEvent.KEYCODE_2 -> if (isShiftPressed) FlexShortcutAction.MoveTabToPane(2) else FlexShortcutAction.FocusPane(2)
            KeyEvent.KEYCODE_3 -> if (isShiftPressed) FlexShortcutAction.MoveTabToPane(3) else FlexShortcutAction.FocusPane(3)
            else -> null
        }
    }

    fun fromKeyEvent(event: KeyEvent): FlexShortcutAction? {
        if (event.action != KeyEvent.ACTION_DOWN) return null
        return mapKeyDown(
            keyCode = event.keyCode,
            isCtrlPressed = event.isCtrlPressed,
            isShiftPressed = event.isShiftPressed,
            isAltPressed = event.isAltPressed,
        )
    }
}
