/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.browser.state.reducer

import mozilla.components.browser.state.action.DefaultDesktopModeAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.concept.engine.utils.ABOUT_HOME_URL

/** An [DefaultDesktopModeAction] reducer that updates [BrowserState.desktopMode]. */
internal object DesktopModeReducer {
    fun reduce(state: BrowserState, action: DefaultDesktopModeAction): BrowserState {
        val updatedDesktopMode =
            when (action) {
                is DefaultDesktopModeAction.ToggleDesktopMode -> !state.desktopMode
                is DefaultDesktopModeAction.DesktopModeUpdated -> action.newValue
            }
        val updatedTabs =
            if (state.tabs.any { it.content.url == ABOUT_HOME_URL && it.content.desktopMode != updatedDesktopMode }) {
                state.tabs.map { tab ->
                    if (tab.content.url == ABOUT_HOME_URL) {
                        tab.copy(content = tab.content.copy(desktopMode = updatedDesktopMode))
                    } else {
                        tab
                    }
                }
            } else {
                state.tabs
            }
        return state.copy(
            desktopMode = updatedDesktopMode,
            tabs = updatedTabs,
        )
    }
}
