/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.backup

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mozilla.components.feature.tabdata.coordinator.TabDataCoordinator
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.data.FlexWorkspaceDatabase
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout
import org.mozilla.fenix.flex.data.FlexWorkspaceRepository
import org.mozilla.fenix.settings.backup.BackupEditionMismatchException
import org.mozilla.fenix.settings.backup.CanoverBackupCrypto
import org.mozilla.fenix.settings.backup.CanoverBackupPayload
import org.mozilla.fenix.settings.backup.FLEX_BACKUP_SCHEMA_VERSION

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class FlexBackupAdapterTest {

    private lateinit var database: FlexWorkspaceDatabase
    private lateinit var repository: FlexWorkspaceRepository
    private var groupCounter = 0

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(testContext, FlexWorkspaceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val coordinator: TabDataCoordinator = mockk(relaxed = true)
        coEvery { coordinator.createTabGroup(any(), any(), any(), any()) } answers {
            "grp-${++groupCounter}"
        }
        repository = FlexWorkspaceRepository(
            dao = database.workspaceDao(),
            tabDataCoordinator = coordinator,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `rejects cross-edition restore between flagship and flex`() {
        assertThrows(BackupEditionMismatchException::class.java) {
            FlexBackupAdapter.requireMatchingEdition(
                backupEdition = FlexEdition.EDITION_FLEX,
                targetEdition = FlexEdition.EDITION_FLAGSHIP,
            )
        }
        assertThrows(BackupEditionMismatchException::class.java) {
            FlexBackupAdapter.requireMatchingEdition(
                backupEdition = FlexEdition.EDITION_FLAGSHIP,
                targetEdition = FlexEdition.EDITION_FLEX,
            )
        }
        // Same edition passes cleanly
        FlexBackupAdapter.requireMatchingEdition(
            backupEdition = FlexEdition.EDITION_FLEX,
            targetEdition = FlexEdition.EDITION_FLEX,
        )
    }

    @Test
    fun `round trips flex workspaces through backup crypto without duplicating on repeat restore`() = runTest {
        val created = repository.createWorkspace(
            name = "Weekend",
            accent = "velvet",
            initialTabIds = listOf("t1", "t2"),
            initialPaneUrls = listOf("https://maps.test" to "Maps", "https://food.test" to "Food"),
            layout = FlexWorkspaceLayout.SIDE_BY_SIDE,
            sidebarSide = FlexSidebarSide.RIGHT,
        )
        repository.updateLayout(created.id, FlexWorkspaceLayout.SIDE_BY_SIDE, 0.6f)

        val exported = FlexBackupAdapter.exportWorkspaces(repository)
        val payload = CanoverBackupPayload(
            edition = FlexEdition.EDITION_FLEX,
            flexSchemaVersion = FLEX_BACKUP_SCHEMA_VERSION,
            createdAtMillis = 123456L,
            flexWorkspaces = exported,
        )
        val encoded = CanoverBackupCrypto.encode(payload, passphrase = null)
        val decoded = CanoverBackupCrypto.decode(encoded, passphrase = null)

        assertEquals(FlexEdition.EDITION_FLEX, decoded.edition)
        assertEquals(FLEX_BACKUP_SCHEMA_VERSION, decoded.flexSchemaVersion)
        assertEquals(1, decoded.flexWorkspaces.size)

        // Wipe DB and restore
        database.workspaceDao().deleteAllWorkspaces()
        val firstCount = FlexBackupAdapter.restoreWorkspaces(
            repository = repository,
            workspaces = decoded.flexWorkspaces,
            flexSchemaVersion = decoded.flexSchemaVersion,
        )
        assertEquals(1, firstCount)

        // Second restore of the same backup must not duplicate the existing tabGroupId
        val secondCount = FlexBackupAdapter.restoreWorkspaces(
            repository = repository,
            workspaces = decoded.flexWorkspaces,
            flexSchemaVersion = decoded.flexSchemaVersion,
        )
        assertEquals(0, secondCount)

        val restored = repository.getWorkspace(created.id)!!
        assertEquals("Weekend", restored.name)
        assertEquals(FlexWorkspaceLayout.SIDE_BY_SIDE, restored.layout)
        assertEquals(0.6f, restored.splitRatio, 0.001f)
        assertEquals(FlexSidebarSide.RIGHT, restored.sidebarSide)
        assertEquals(2, restored.panes.size)
        // tabIds are cleared on restore so FlexRestoreResolver resolves/recreates safely
        assertNull(restored.panes[0].tabId)
        assertEquals("https://maps.test", restored.panes[0].lastUrl)
        assertEquals("https://food.test", restored.panes[1].lastUrl)
    }
}
