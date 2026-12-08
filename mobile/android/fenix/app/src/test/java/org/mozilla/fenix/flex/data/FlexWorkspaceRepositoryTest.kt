/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mozilla.components.feature.tabdata.coordinator.TabDataCoordinator
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.flex.FlexEdition

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class FlexWorkspaceRepositoryTest {

    private lateinit var database: FlexWorkspaceDatabase
    private lateinit var coordinator: TabDataCoordinator
    private lateinit var repository: FlexWorkspaceRepository
    private var groupCounter = 0
    private var idCounter = 0
    private var clock = 1_000L

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(testContext, FlexWorkspaceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        coordinator = mockk(relaxed = true)
        coEvery { coordinator.createTabGroup(any(), any(), any(), any()) } answers {
            "group-${++groupCounter}"
        }
        repository = FlexWorkspaceRepository(
            dao = database.workspaceDao(),
            tabDataCoordinator = coordinator,
            ioDispatcher = UnconfinedTestDispatcher(),
            nowMillis = { ++clock },
            idGenerator = { "ws-${++idCounter}" },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `edition flags match active flavor and enforce 3-pane Flex identity`() {
        assertEquals(3, FlexEdition.MAX_PANES)
        assertEquals("Canover Flex", FlexEdition.APP_DISPLAY_NAME)
        if (FlexEdition.isFlexEdition) {
            assertEquals(FlexEdition.EDITION_FLEX, FlexEdition.currentEdition)
            assertTrue(FlexEdition.isWorkspacesEnabled)
        } else {
            assertEquals(FlexEdition.EDITION_FLAGSHIP, FlexEdition.currentEdition)
            assertFalse(FlexEdition.isWorkspacesEnabled)
        }
    }

    @Test
    fun `create, rename, reorder, layout, sidebar side, and delete persist cleanly`() = runTest {
        val ws1 = repository.createWorkspace(
            name = "Research",
            accent = "velvet",
            initialTabIds = listOf("t1", "t2"),
            initialPaneUrls = listOf("https://a.test" to "A", "https://b.test" to "B"),
            layout = FlexWorkspaceLayout.SIDE_BY_SIDE,
        )
        val ws2 = repository.createWorkspace(name = "Shopping", accent = "mint")

        assertEquals("group-1", ws1.tabGroupId)
        assertEquals(2, ws1.panes.size)
        assertEquals(FlexSidebarSide.LEFT, ws1.sidebarSide)

        assertTrue(repository.renameWorkspace(ws1.id, "Deep Research", "cobalt"))
        coVerify { coordinator.updateTabGroup("group-1", "Deep Research", "cobalt") }

        repository.updateLayout(ws1.id, FlexWorkspaceLayout.STACKED, 0.95f)
        repository.updateSidebarSide(ws1.id, FlexSidebarSide.RIGHT)
        repository.reorderWorkspaces(listOf(ws2.id, ws1.id))

        val active = repository.observeActiveWorkspaces().first()
        assertEquals(listOf(ws2.id, ws1.id), active.map { it.id })

        val updated = repository.getWorkspace(ws1.id)
        assertNotNull(updated)
        assertEquals("Deep Research", updated!!.name)
        assertEquals("cobalt", updated.accent)
        assertEquals(FlexWorkspaceLayout.STACKED, updated.layout)
        assertEquals(FlexWorkspaceLayout.MAX_SPLIT_RATIO, updated.splitRatio, 0.001f)
        assertEquals(FlexSidebarSide.RIGHT, updated.sidebarSide)

        // Delete with closeTabs = true
        assertTrue(repository.deleteWorkspace(ws1.id, closeTabs = true))
        coVerify { coordinator.deleteTabGroupAndTabs("group-1") }
        assertNull(repository.getWorkspace(ws1.id))

        // Delete with closeTabs = false (ungroup)
        assertTrue(repository.deleteWorkspace(ws2.id, closeTabs = false))
        coVerify { coordinator.ungroupTabGroup("group-2") }
        assertTrue(repository.getActiveWorkspaces().isEmpty())
    }

    @Test
    fun `updatePane enforces 3-pane limit and never persists private tabs`() = runTest {
        val ws = repository.createWorkspace(name = "Multi")

        assertTrue(repository.updatePane(ws.id, 0, "t1", "https://one.test", "One", isPrivate = false))
        assertTrue(repository.updatePane(ws.id, 1, "t2", "https://two.test", "Two", isPrivate = false))
        assertTrue(repository.updatePane(ws.id, 2, "t3", "https://three.test", "Three", isPrivate = false))

        // 4th pane (index 3) rejected under 3-pane limit
        assertFalse(repository.updatePane(ws.id, 3, "t4", "https://four.test", "Four", isPrivate = false))

        // Private tab must NEVER be written to DB
        assertFalse(repository.updatePane(ws.id, 0, "priv-1", "https://secret.test", "Secret", isPrivate = true))

        val loaded = repository.getWorkspace(ws.id)!!
        assertEquals(3, loaded.panes.size)
        assertEquals("https://one.test", loaded.panes[0].lastUrl)
        assertEquals("https://two.test", loaded.panes[1].lastUrl)
        assertEquals("https://three.test", loaded.panes[2].lastUrl)
    }

    @Test
    fun `ensureDefaultWorkspace creates only one workspace and never duplicates when one exists`() = runTest {
        val first = repository.ensureDefaultWorkspace(name = "Default")
        val second = repository.ensureDefaultWorkspace(name = "Default")
        val third = repository.ensureDefaultWorkspace(name = "Default")

        assertEquals(first.id, second.id)
        assertEquals(first.id, third.id)
        assertEquals(1, repository.getActiveWorkspaces().size)
    }
}
