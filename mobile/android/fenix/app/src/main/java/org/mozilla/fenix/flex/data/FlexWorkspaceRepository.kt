/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mozilla.components.feature.tabdata.coordinator.TabDataCoordinator
import org.mozilla.fenix.flex.FlexEdition

/**
 * Coordinates persistent Canover Flex workspace CRUD alongside upstream [TabDataCoordinator].
 *
 * All database operations execute on [ioDispatcher]. Private tabs are never persisted.
 */
class FlexWorkspaceRepository(
    private val dao: FlexWorkspaceDao,
    private val tabDataCoordinator: TabDataCoordinator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    private val ensureDefaultMutex = Mutex()

    /** Emits active (non-archived) workspaces ordered by [FlexWorkspace.sortOrder]. */
    fun observeActiveWorkspaces(): Flow<List<FlexWorkspace>> =
        dao.observeActiveWorkspaces().map { list -> list.map { it.toDomain() } }

    /** Emits a single workspace and its ordered pane slots. */
    fun observeWorkspace(workspaceId: String): Flow<FlexWorkspace?> =
        dao.observeWorkspaceWithPanes(workspaceId).map { it?.toDomain() }

    /** Returns all active workspaces on [ioDispatcher]. */
    suspend fun getActiveWorkspaces(): List<FlexWorkspace> = withContext(ioDispatcher) {
        dao.getActiveWorkspaces().map { it.toDomain() }
    }

    /** Returns all workspaces (including archived) for backup export. */
    suspend fun getAllWorkspaces(): List<FlexWorkspace> = withContext(ioDispatcher) {
        dao.getAllWorkspaces().map { it.toDomain() }
    }

    /** Returns one workspace by [workspaceId], or null if missing. */
    suspend fun getWorkspace(workspaceId: String): FlexWorkspace? = withContext(ioDispatcher) {
        dao.getWorkspaceWithPanes(workspaceId)?.toDomain()
    }

    /**
     * Atomically ensures at least one active workspace exists.
     * Never creates a duplicate default workspace if any active workspace is already in the database.
     */
    suspend fun ensureDefaultWorkspace(
        name: String = "Default",
        sidebarSide: FlexSidebarSide = FlexSidebarSide.LEFT,
    ): FlexWorkspace = ensureDefaultMutex.withLock {
        val existing = withContext(ioDispatcher) {
            dao.getActiveWorkspaces().map { it.toDomain() }
        }
        existing.firstOrNull() ?: createWorkspace(
            name = name,
            sidebarSide = sidebarSide,
        )
    }

    /**
     * Creates a new persistent workspace backed by a new tab group via [TabDataCoordinator].
     *
     * @param name Display name for both the workspace and its tab group.
     * @param accent Accent token (shared with tab group theme).
     * @param initialTabIds Non-private tab IDs to assign to the workspace's tab group.
     * @param initialPaneUrls Optional initial URLs for pane slots (capped at [FlexEdition.MAX_PANES]).
     */
    suspend fun createWorkspace(
        name: String,
        accent: String = DEFAULT_ACCENT,
        initialTabIds: List<String> = emptyList(),
        initialPaneUrls: List<Pair<String?, String?>> = emptyList(),
        layout: FlexWorkspaceLayout = FlexWorkspaceLayout.SINGLE,
        sidebarSide: FlexSidebarSide = FlexSidebarSide.LEFT,
    ): FlexWorkspace = withContext(ioDispatcher) {
        val cleanName = name.trim().ifEmpty { DEFAULT_WORKSPACE_NAME }
        val tabGroupId = tabDataCoordinator.createTabGroup(
            title = cleanName,
            theme = accent,
            tabIds = initialTabIds,
        )
        val now = nowMillis()
        val workspaceId = idGenerator()
        val sortOrder = dao.getMaxSortOrder() + 1

        val entity = FlexWorkspaceEntity(
            id = workspaceId,
            tabGroupId = tabGroupId,
            name = cleanName,
            accent = accent,
            layout = layout.name,
            splitRatio = FlexWorkspaceLayout.DEFAULT_SPLIT_RATIO,
            sidebarSide = sidebarSide.name,
            sortOrder = sortOrder,
            createdAt = now,
            lastModified = now,
            isArchived = false,
        )

        val paneCount = maxOf(initialTabIds.size, initialPaneUrls.size, 1).coerceAtMost(FlexEdition.MAX_PANES)
        val panes = (0 until paneCount).map { index ->
            val (url, title) = initialPaneUrls.getOrNull(index) ?: (null to null)
            FlexWorkspacePaneEntity(
                workspaceId = workspaceId,
                paneIndex = index,
                tabId = initialTabIds.getOrNull(index),
                lastUrl = url,
                lastTitle = title,
            )
        }

        dao.upsertWorkspaceWithPanes(entity, panes)
        if (initialTabIds.isNotEmpty()) {
            dao.upsertTabMemberships(
                initialTabIds.distinct().map { tabId ->
                    FlexWorkspaceTabEntity(tabId = tabId, workspaceId = workspaceId)
                },
            )
        }
        FlexWorkspaceWithPanesEntity(entity, panes).toDomain()
    }

    /**
     * Emits `tabId -> workspaceId` for every normal tab assigned to a workspace.
     * Survives process death. Tabs with no row stay unassigned.
     */
    fun observeTabMembership(): Flow<Map<String, String>> =
        dao.observeTabMembership().map { rows -> rows.associate { it.tabId to it.workspaceId } }

    /**
     * Records that [tabId] belongs to [workspaceId] and mirrors the assignment onto the
     * workspace's tab group. Private tabs are never stored.
     */
    suspend fun assignTab(
        workspaceId: String,
        tabId: String,
        isPrivate: Boolean = false,
    ): Boolean {
        if (isPrivate || tabId.isBlank()) return false
        return withContext(ioDispatcher) {
            val workspace = dao.getWorkspaceWithPanes(workspaceId)?.workspace ?: return@withContext false
            dao.upsertTabMembership(
                FlexWorkspaceTabEntity(tabId = tabId, workspaceId = workspaceId),
            )
            runCatching {
                tabDataCoordinator.addTabsToTabGroup(
                    tabGroupId = workspace.tabGroupId,
                    tabIds = listOf(tabId),
                )
            }
            true
        }
    }

    /** Drops a tab's workspace assignment. Closing the tab itself stays with the caller. */
    suspend fun releaseTab(tabId: String) = withContext(ioDispatcher) {
        if (tabId.isBlank()) return@withContext
        dao.deleteTabMembership(tabId)
    }

    /**
     * Renames a workspace and updates its linked tab group title/theme in [TabDataCoordinator].
     */
    suspend fun renameWorkspace(
        workspaceId: String,
        newName: String,
        newAccent: String? = null,
    ): Boolean = withContext(ioDispatcher) {
        val existing = dao.getWorkspaceWithPanes(workspaceId)?.workspace ?: return@withContext false
        val cleanName = newName.trim().ifEmpty { return@withContext false }
        val accent = newAccent ?: existing.accent
        tabDataCoordinator.updateTabGroup(
            tabGroupId = existing.tabGroupId,
            title = cleanName,
            theme = accent,
        )
        dao.updateMetadata(
            workspaceId = workspaceId,
            name = cleanName,
            accent = accent,
            lastModified = nowMillis(),
        )
        true
    }

    /**
     * Deletes a workspace and either closes its tabs ([closeTabs] = true, default) or ungroups them.
     */
    suspend fun deleteWorkspace(
        workspaceId: String,
        closeTabs: Boolean = true,
    ): Boolean = withContext(ioDispatcher) {
        val existing = dao.getWorkspaceWithPanes(workspaceId)?.workspace ?: return@withContext false
        if (closeTabs) {
            tabDataCoordinator.deleteTabGroupAndTabs(existing.tabGroupId)
        } else {
            tabDataCoordinator.ungroupTabGroup(existing.tabGroupId)
        }
        dao.deleteTabMembershipForWorkspace(workspaceId)
        dao.deleteWorkspaceById(workspaceId)
        true
    }

    /** Persists a new rail sort order for [orderedWorkspaceIds]. */
    suspend fun reorderWorkspaces(orderedWorkspaceIds: List<String>) = withContext(ioDispatcher) {
        val now = nowMillis()
        orderedWorkspaceIds.forEachIndexed { index, id ->
            dao.updateSortOrder(workspaceId = id, sortOrder = index, lastModified = now)
        }
    }

    /** Updates pane layout mode and clamped split ratio (`0.2f..0.8f`). */
    suspend fun updateLayout(
        workspaceId: String,
        layout: FlexWorkspaceLayout,
        splitRatio: Float = FlexWorkspaceLayout.DEFAULT_SPLIT_RATIO,
    ) = withContext(ioDispatcher) {
        dao.updateLayout(
            workspaceId = workspaceId,
            layout = layout.name,
            splitRatio = FlexWorkspaceLayout.clampSplitRatio(splitRatio),
            lastModified = nowMillis(),
        )
    }

    /** Updates configurable sidebar placement (`LEFT` default or `RIGHT`). */
    suspend fun updateSidebarSide(
        workspaceId: String,
        sidebarSide: FlexSidebarSide,
    ) = withContext(ioDispatcher) {
        dao.updateSidebarSide(
            workspaceId = workspaceId,
            sidebarSide = sidebarSide.name,
            lastModified = nowMillis(),
        )
    }

    /** Archives or unarchives a workspace without deleting its tab group. */
    suspend fun setArchived(workspaceId: String, archived: Boolean) = withContext(ioDispatcher) {
        dao.setArchived(workspaceId = workspaceId, isArchived = archived, lastModified = nowMillis())
    }

    /**
     * Persists a pane assignment.
     * Enforces two invariants:
     * 1. Private tabs (`isPrivate == true`) are NEVER written to disk.
     * 2. [paneIndex] must be in `0 until FlexEdition.MAX_PANES` (0..2).
     */
    suspend fun updatePane(
        workspaceId: String,
        paneIndex: Int,
        tabId: String?,
        lastUrl: String?,
        lastTitle: String?,
        isPrivate: Boolean = false,
    ): Boolean = withContext(ioDispatcher) {
        if (isPrivate) return@withContext false
        if (paneIndex !in 0 until FlexEdition.MAX_PANES) return@withContext false
        if (dao.getWorkspaceWithPanes(workspaceId) == null) return@withContext false

        dao.upsertPane(
            FlexWorkspacePaneEntity(
                workspaceId = workspaceId,
                paneIndex = paneIndex,
                tabId = tabId,
                lastUrl = lastUrl,
                lastTitle = lastTitle,
            ),
        )
        true
    }

    /** Removes a pane slot from a workspace. */
    suspend fun removePane(workspaceId: String, paneIndex: Int) = withContext(ioDispatcher) {
        dao.deletePane(workspaceId = workspaceId, paneIndex = paneIndex)
    }

    /**
     * Imports a workspace from backup without duplicating an existing [FlexWorkspaceEntity.tabGroupId].
     * Returns true if inserted, false if skipped as duplicate.
     */
    suspend fun importWorkspaceFromBackup(
        workspace: FlexWorkspaceEntity,
        panes: List<FlexWorkspacePaneEntity>,
    ): Boolean = withContext(ioDispatcher) {
        if (dao.getWorkspaceByTabGroupId(workspace.tabGroupId) != null) {
            return@withContext false
        }
        val clampedPanes = panes
            .filter { it.paneIndex in 0 until FlexEdition.MAX_PANES }
            .distinctBy { it.paneIndex }
            .map { it.copy(workspaceId = workspace.id) }
        dao.upsertWorkspaceWithPanes(
            workspace = workspace.copy(
                splitRatio = FlexWorkspaceLayout.clampSplitRatio(workspace.splitRatio),
            ),
            panes = clampedPanes,
        )
        true
    }

    companion object {
        const val DEFAULT_ACCENT = "velvet"
        const val DEFAULT_WORKSPACE_NAME = "Workspace"
    }
}
