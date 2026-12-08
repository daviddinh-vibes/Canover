/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.browser.state.reducer

import mozilla.components.browser.state.action.DefaultDesktopModeAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.createTab
import mozilla.components.concept.engine.utils.ABOUT_HOME_URL
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopModeReducerTest {

    @Test
    fun `GIVEN desktop mode is disabled WHEN ToggleDesktopMode is dispatched THEN desktop mode is enabled`() {
        val state = BrowserState(desktopMode = false)
        val result = DesktopModeReducer.reduce(state = state, DefaultDesktopModeAction.ToggleDesktopMode)

        assertTrue(result.desktopMode)
    }

    @Test
    fun `GIVEN desktop mode is enabled WHEN ToggleDesktopMode is dispatched THEN desktop mode is disabled`() {
        val state = BrowserState(desktopMode = true)
        val result = DesktopModeReducer.reduce(state = state, DefaultDesktopModeAction.ToggleDesktopMode)

        assertFalse(result.desktopMode)
    }

    @Test
    fun `WHEN DesktopModeDefaultUpdated is dispatched THEN desktop mode is updated`() {
        val resultTrue =
            DesktopModeReducer.reduce(
                state = BrowserState(),
                action = DefaultDesktopModeAction.DesktopModeUpdated(newValue = true),
            )
        val resultFalse =
            DesktopModeReducer.reduce(
                state = BrowserState(),
                action = DefaultDesktopModeAction.DesktopModeUpdated(newValue = false),
            )

        assertTrue(resultTrue.desktopMode)
        assertFalse(resultFalse.desktopMode)
    }

    @Test
    fun `WHEN DesktopModeUpdated or ToggleDesktopMode is dispatched THEN existing about home tabs update desktopMode`() {
        val homeTab = createTab(url = ABOUT_HOME_URL, id = "home", desktopMode = false)
        val webTab = createTab(url = "https://example.com", id = "web", desktopMode = false)
        val initialState = BrowserState(tabs = listOf(homeTab, webTab), desktopMode = false)

        val updatedState =
            DesktopModeReducer.reduce(
                state = initialState,
                action = DefaultDesktopModeAction.DesktopModeUpdated(newValue = true),
            )

        assertTrue(updatedState.desktopMode)
        assertTrue(updatedState.tabs.first { it.id == "home" }.content.desktopMode)
        assertFalse(updatedState.tabs.first { it.id == "web" }.content.desktopMode)
    }
}
