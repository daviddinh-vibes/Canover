/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed

import androidx.navigation.NavController
import androidx.navigation.NavOptions
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.assertNotNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.RecentlyClosedAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.feature.recentlyclosed.RecentlyClosedTabsStorage
import mozilla.components.feature.tabs.TabsUseCases
import mozilla.components.support.test.middleware.CaptureActionsMiddleware
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppState
import org.mozilla.fenix.components.share.ShareSheetChooserAction
import org.mozilla.fenix.components.share.ShareSource
import org.mozilla.fenix.components.usecases.ShareUseCases
import org.mozilla.fenix.ext.directionsEq
import org.mozilla.fenix.ext.optionsEq
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultRecentlyClosedControllerTest {
    private val navController: NavController = mockk(relaxed = true)
    private var currentMode: BrowsingMode = BrowsingMode.Normal

    private val captureActionsMiddleware = CaptureActionsMiddleware<BrowserState, BrowserAction>()
    private val browserStore: BrowserStore = BrowserStore(middleware = listOf(captureActionsMiddleware))
    private val recentlyClosedStore: RecentlyClosedFragmentStore = mockk(relaxed = true)
    private val tabsUseCases: TabsUseCases = mockk(relaxed = true)
    private val shareUseCases: ShareUseCases = mockk(relaxed = true)


    @Before
    fun setUp() {
        coJustRun { tabsUseCases.restore.invoke(any(), any(), true) }
    }

    @Test
    fun handleOpen() {
        val item: TabState = mockk(relaxed = true)

        var tabUrl: String? = null

        val controller =
            createController(
                openToBrowser = { url ->
                    tabUrl = url
                }
            )

        controller.handleOpen(item)
        assertEquals(item.url, tabUrl)
    }

    @Test
    fun `open multiple tabs`() {
        val tabs = createFakeTabList(2)

        val tabUrls = mutableListOf<String>()

        currentMode = BrowsingMode.Normal
        var controller = createController(openToBrowser = { url -> tabUrls.add(url) })

        controller.handleOpen(tabs.toSet())

        assertEquals(2, tabUrls.size)
        assertEquals(tabs[0].url, tabUrls[0])
        assertEquals(tabs[1].url, tabUrls[1])

        tabUrls.clear()

        currentMode = BrowsingMode.Private
        controller = createController(openToBrowser = { url -> tabUrls.add(url) })

        controller.handleOpen(tabs.toSet())

        assertEquals(2, tabUrls.size)
        assertEquals(tabs[0].url, tabUrls[0])
        assertEquals(tabs[1].url, tabUrls[1])
    }

    @Test
    fun `handle selecting first tab`() {
        val selectedTab = createFakeTab()
        every { recentlyClosedStore.state.selectedTabs } returns emptySet()

        createController().handleSelect(selectedTab)

        verify { recentlyClosedStore.dispatch(RecentlyClosedFragmentAction.Select(selectedTab)) }
    }

    @Test
    fun `handle selecting a successive tab`() {
        val selectedTab = createFakeTab()
        every { recentlyClosedStore.state.selectedTabs } returns setOf(mockk())

        createController().handleSelect(selectedTab)

        verify { recentlyClosedStore.dispatch(RecentlyClosedFragmentAction.Select(selectedTab)) }
    }

    @Test
    fun `handle deselect last tab`() {
        val deselectedTab = createFakeTab()
        every { recentlyClosedStore.state.selectedTabs } returns setOf(deselectedTab)

        createController().handleDeselect(deselectedTab)

        verify { recentlyClosedStore.dispatch(RecentlyClosedFragmentAction.Deselect(deselectedTab)) }
    }

    @Test
    fun `handle deselect a tab from others still selected`() {
        val deselectedTab = createFakeTab()
        every { recentlyClosedStore.state.selectedTabs } returns setOf(deselectedTab, mockk())

        createController().handleDeselect(deselectedTab)

        verify { recentlyClosedStore.dispatch(RecentlyClosedFragmentAction.Deselect(deselectedTab)) }
    }

    @Test
    fun handleDelete() {
        val item: TabState = mockk(relaxed = true)

        createController().handleDelete(item)

        captureActionsMiddleware.assertFirstAction(RecentlyClosedAction.RemoveClosedTabAction::class) { action ->
            assertEquals(item, action.tab)
        }

    }

    @Test
    fun `delete multiple tabs`() {
        val tabs = createFakeTabList(2)

        createController().handleDelete(tabs.toSet())

        captureActionsMiddleware.assertFirstAction(RecentlyClosedAction.RemoveClosedTabAction::class) { action ->
            assertEquals(tabs[0], action.tab)
        }

        captureActionsMiddleware.assertLastAction(RecentlyClosedAction.RemoveClosedTabAction::class) { action ->
            assertEquals(tabs[1], action.tab)
        }

    }

    @Test
    fun handleNavigateToHistory() {

        createController().handleNavigateToHistory()

        verify {
            navController.navigate(
                directionsEq(RecentlyClosedFragmentDirections.actionGlobalHistoryFragment()),
                optionsEq(NavOptions.Builder().setPopUpTo(R.id.historyFragment, true).build()),
            )
        }
    }

    @Test
    fun `WHEN a single tab is shared THEN record telemetry and call share use cases with send to devices and QR code chooser actions`() {
        val tabs = createFakeTabList(1)

        createController().handleShare(tabs.toSet())

        val items = listOf(ShareData(url = tabs[0].url, title = tabs[0].title, private = tabs[0].private))
        verify {
            shareUseCases.shareItems(
                items = items,
                source = ShareSource.RECENTLY_CLOSED,
                chooserActions = listOf(ShareSheetChooserAction.QR_CODE),
                navigateToShareFragment = any(),
            )
        }
    }

    @Test
    fun `WHEN multiple tabs are shared THEN record telemetry and call share use cases with send to devices chooser action`() {
        val tabs = createFakeTabList(2)

        createController().handleShare(tabs.toSet())

        val items =
            listOf(
                ShareData(url = tabs[0].url, title = tabs[0].title, private = tabs[0].private),
                ShareData(url = tabs[1].url, title = tabs[1].title, private = tabs[1].private),
            )
        verify {
            shareUseCases.shareItems(
                items = items,
                source = ShareSource.RECENTLY_CLOSED,
                chooserActions = listOf(),
                navigateToShareFragment = any(),
            )
        }
    }

    @Test
    fun handleRestore() = runTest {
        val item: TabState = mockk(relaxed = true)
        currentMode = BrowsingMode.Normal


        createController(scope = this).handleRestore(item)
        testScheduler.advanceUntilIdle()

        coVerify { tabsUseCases.restore.invoke(eq(item), any(), true) }
        verify { navController.navigate(R.id.browserFragment) }
    }

    @Test
    fun `GIVEN normal browsing mode WHEN handleRestore is called THEN restore and nav to browser`() = runTest {
        val item: TabState = mockk(relaxed = true)
        val controller = createController(scope = this)


        currentMode = BrowsingMode.Normal

        controller.handleRestore(item)

        testScheduler.advanceUntilIdle()

        coVerify { tabsUseCases.restore.invoke(eq(item), any(), true) }

        captureActionsMiddleware.assertFirstAction(RecentlyClosedAction.RemoveClosedTabAction::class) { action ->
            assertEquals(item, action.tab)
        }

        verify { navController.navigate(R.id.browserFragment) }
    }

    @Test
    fun `GIVEN private browsing mode WHEN handleRestore is called THEN handleOpen is invoked with private mode`() =
        runTest {
            val item: TabState = mockk(relaxed = true)
            var capturedUrl: String? = null
            currentMode = BrowsingMode.Private
            val controller =
                createController(
                    scope = this,
                    openToBrowser = { url ->
                        capturedUrl = url
                    },
                )


            controller.handleRestore(item)

            testScheduler.advanceUntilIdle()

            assertEquals(item.url, capturedUrl)
        }

    @Test
    fun `exist multi-select mode when back is pressed`() {
        every { recentlyClosedStore.state.selectedTabs } returns createFakeTabList(3).toSet()

        createController().handleBackPressed()

        verify { recentlyClosedStore.dispatch(RecentlyClosedFragmentAction.DeselectAll) }
    }

    @Test
    fun `report closing the fragment when back is pressed`() {
        every { recentlyClosedStore.state.selectedTabs } returns emptySet()

        createController().handleBackPressed()

        verify(exactly = 0) { recentlyClosedStore.dispatch(RecentlyClosedFragmentAction.DeselectAll) }
    }

    private fun createController(
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        openToBrowser: (String) -> Unit = { _ -> },
    ): RecentlyClosedController {
        val appStore = AppStore(initialState = AppState(mode = currentMode))
        return DefaultRecentlyClosedController(
            appStore = appStore,
            navController = navController,
            browserStore = browserStore,
            recentlyClosedStore = recentlyClosedStore,
            recentlyClosedTabsStorage = RecentlyClosedTabsStorage(testContext, mockk(), mockk()),
            tabsUseCases = tabsUseCases,
            shareUseCases = shareUseCases,
            lifecycleScope = scope,
            openToBrowser = openToBrowser,
        )
    }

    private fun createFakeTab(id: String = "FakeId", url: String = "www.fake.com"): TabState = TabState(id, url)

    private fun createFakeTabList(size: Int): List<TabState> {
        val fakeTabs = mutableListOf<TabState>()
        for (i in 0 until size) {
            fakeTabs.add(createFakeTab(id = "FakeId$i"))
        }

        return fakeTabs
    }
}
