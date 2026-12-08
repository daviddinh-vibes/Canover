/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.browser.tabstrip

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.createTab
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.feature.tabs.TabsUseCases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.appstate.AppState

class TabStripFlowTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `GIVEN isSelectDisabled WHEN appStore toggles private mode without browserStore changing THEN flow emits updated private state`() =
        runTest {
            val normalTab = createTab(url = "https://normal.example.com", id = "normal-1", private = false)
            val privateTab = createTab(url = "https://private.example.com", id = "private-1", private = true)
            val browserStore = BrowserStore(
                BrowserState(
                    tabs = listOf(normalTab, privateTab),
                    selectedTabId = normalTab.id,
                ),
            )
            val appStore = AppStore(AppState(mode = BrowsingMode.Normal))
            val emissions = mutableListOf<TabStripState>()

            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
                tabStripStateFlow(
                    browserStore = browserStore,
                    appStore = appStore,
                    isSelectDisabled = true,
                    tabsUseCases = TabsUseCases(browserStore),
                    onAddTabClick = {},
                    onCloseTabClick = {},
                    onLastTabClose = {},
                )
                    .take(2)
                    .toList(emissions)
            }

            appStore.dispatch(AppAction.BrowsingModeManagerModeChanged(mode = BrowsingMode.Private))
            collectJob.join()

            assertEquals(2, emissions.size)
            assertFalse(emissions[0].isPrivateMode)
            assertEquals(listOf(normalTab.id), emissions[0].tabs.map { it.id })
            assertTrue(emissions[1].isPrivateMode)
            assertEquals(listOf(privateTab.id), emissions[1].tabs.map { it.id })
        }
}
