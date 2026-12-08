/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for Flex workspaces and their pane slots.
 */
@Dao
interface FlexWorkspaceDao {

    @Transaction
    @Query("SELECT * FROM flex_workspaces WHERE isArchived = 0 ORDER BY sortOrder ASC, createdAt ASC")
    fun observeActiveWorkspaces(): Flow<List<FlexWorkspaceWithPanesEntity>>

    @Transaction
    @Query("SELECT * FROM flex_workspaces WHERE id = :workspaceId LIMIT 1")
    fun observeWorkspaceWithPanes(workspaceId: String): Flow<FlexWorkspaceWithPanesEntity?>

    @Transaction
    @Query("SELECT * FROM flex_workspaces WHERE isArchived = 0 ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getActiveWorkspaces(): List<FlexWorkspaceWithPanesEntity>

    @Transaction
    @Query("SELECT * FROM flex_workspaces ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllWorkspaces(): List<FlexWorkspaceWithPanesEntity>

    @Transaction
    @Query("SELECT * FROM flex_workspaces WHERE id = :workspaceId LIMIT 1")
    suspend fun getWorkspaceWithPanes(workspaceId: String): FlexWorkspaceWithPanesEntity?

    @Query("SELECT * FROM flex_workspaces WHERE tabGroupId = :tabGroupId LIMIT 1")
    suspend fun getWorkspaceByTabGroupId(tabGroupId: String): FlexWorkspaceEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM flex_workspaces")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspace(workspace: FlexWorkspaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPane(pane: FlexWorkspacePaneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPanes(panes: List<FlexWorkspacePaneEntity>)

    @Transaction
    suspend fun upsertWorkspaceWithPanes(
        workspace: FlexWorkspaceEntity,
        panes: List<FlexWorkspacePaneEntity>,
    ) {
        upsertWorkspace(workspace)
        deletePanesForWorkspace(workspace.id)
        if (panes.isNotEmpty()) {
            upsertPanes(panes)
        }
    }

    @Query("UPDATE flex_workspaces SET name = :name, accent = :accent, lastModified = :lastModified WHERE id = :workspaceId")
    suspend fun updateMetadata(workspaceId: String, name: String, accent: String, lastModified: Long)

    @Query(
        "UPDATE flex_workspaces SET layout = :layout, splitRatio = :splitRatio, lastModified = :lastModified " +
            "WHERE id = :workspaceId",
    )
    suspend fun updateLayout(workspaceId: String, layout: String, splitRatio: Float, lastModified: Long)

    @Query("UPDATE flex_workspaces SET sidebarSide = :sidebarSide, lastModified = :lastModified WHERE id = :workspaceId")
    suspend fun updateSidebarSide(workspaceId: String, sidebarSide: String, lastModified: Long)

    @Query("UPDATE flex_workspaces SET sortOrder = :sortOrder, lastModified = :lastModified WHERE id = :workspaceId")
    suspend fun updateSortOrder(workspaceId: String, sortOrder: Int, lastModified: Long)

    @Query("UPDATE flex_workspaces SET isArchived = :isArchived, lastModified = :lastModified WHERE id = :workspaceId")
    suspend fun setArchived(workspaceId: String, isArchived: Boolean, lastModified: Long)

    @Query("DELETE FROM flex_workspace_panes WHERE workspaceId = :workspaceId AND paneIndex = :paneIndex")
    suspend fun deletePane(workspaceId: String, paneIndex: Int)

    @Query("DELETE FROM flex_workspace_panes WHERE workspaceId = :workspaceId")
    suspend fun deletePanesForWorkspace(workspaceId: String)

    @Query("SELECT * FROM flex_workspace_tabs")
    fun observeTabMembership(): Flow<List<FlexWorkspaceTabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabMembership(membership: FlexWorkspaceTabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabMemberships(memberships: List<FlexWorkspaceTabEntity>)

    @Query("DELETE FROM flex_workspace_tabs WHERE tabId = :tabId")
    suspend fun deleteTabMembership(tabId: String)

    @Query("DELETE FROM flex_workspace_tabs WHERE workspaceId = :workspaceId")
    suspend fun deleteTabMembershipForWorkspace(workspaceId: String)

    @Query("DELETE FROM flex_workspaces WHERE id = :workspaceId")
    suspend fun deleteWorkspaceById(workspaceId: String)

    @Query("DELETE FROM flex_workspaces")
    suspend fun deleteAllWorkspaces()
}
