/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Room entity for a persistent Flex workspace linked 1:1 to an upstream tab group.
 * Private workspaces are session-only and must never be stored in this table.
 */
@Entity(
    tableName = "flex_workspaces",
    indices = [
        Index(value = ["tabGroupId"], unique = true),
        Index(value = ["sortOrder"]),
    ],
)
data class FlexWorkspaceEntity(
    @PrimaryKey
    val id: String,
    val tabGroupId: String,
    val name: String,
    val accent: String,
    val layout: String = FlexWorkspaceLayout.SINGLE.name,
    val splitRatio: Float = FlexWorkspaceLayout.DEFAULT_SPLIT_RATIO,
    val sidebarSide: String = FlexSidebarSide.LEFT.name,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val lastModified: Long,
    val isArchived: Boolean = false,
)

/**
 * Room entity for a single pane slot (0..[org.mozilla.fenix.flex.FlexEdition.MAX_PANES]-1)
 * inside a Flex workspace.
 */
@Entity(
    tableName = "flex_workspace_panes",
    primaryKeys = ["workspaceId", "paneIndex"],
    foreignKeys = [
        ForeignKey(
            entity = FlexWorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["workspaceId"])],
)
data class FlexWorkspacePaneEntity(
    val workspaceId: String,
    val paneIndex: Int,
    val tabId: String? = null,
    val lastUrl: String? = null,
    val lastTitle: String? = null,
)

/**
 * Persistent owner of one normal tab.
 * Private tabs are never written here. Deleting the workspace cascades these rows.
 */
@Entity(
    tableName = "flex_workspace_tabs",
    foreignKeys = [
        ForeignKey(
            entity = FlexWorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["workspaceId"])],
)
data class FlexWorkspaceTabEntity(
    @PrimaryKey
    val tabId: String,
    val workspaceId: String,
)

/**
 * Room projection joining a workspace row with its ordered pane slots.
 */
data class FlexWorkspaceWithPanesEntity(
    @Embedded
    val workspace: FlexWorkspaceEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "workspaceId",
    )
    val panes: List<FlexWorkspacePaneEntity>,
)

/** Domain model for a Flex workspace pane. */
data class FlexWorkspacePane(
    val workspaceId: String,
    val paneIndex: Int,
    val tabId: String?,
    val lastUrl: String?,
    val lastTitle: String?,
)

/** Domain model for a Flex workspace and its panes. */
data class FlexWorkspace(
    val id: String,
    val tabGroupId: String,
    val name: String,
    val accent: String,
    val layout: FlexWorkspaceLayout,
    val splitRatio: Float,
    val sidebarSide: FlexSidebarSide,
    val sortOrder: Int,
    val createdAt: Long,
    val lastModified: Long,
    val isArchived: Boolean,
    val panes: List<FlexWorkspacePane> = emptyList(),
)

internal fun FlexWorkspacePaneEntity.toDomain(): FlexWorkspacePane = FlexWorkspacePane(
    workspaceId = workspaceId,
    paneIndex = paneIndex,
    tabId = tabId,
    lastUrl = lastUrl,
    lastTitle = lastTitle,
)

internal fun FlexWorkspaceWithPanesEntity.toDomain(): FlexWorkspace = FlexWorkspace(
    id = workspace.id,
    tabGroupId = workspace.tabGroupId,
    name = workspace.name,
    accent = workspace.accent,
    layout = FlexWorkspaceLayout.fromStorage(workspace.layout),
    splitRatio = FlexWorkspaceLayout.clampSplitRatio(workspace.splitRatio),
    sidebarSide = FlexSidebarSide.fromStorage(workspace.sidebarSide),
    sortOrder = workspace.sortOrder,
    createdAt = workspace.createdAt,
    lastModified = workspace.lastModified,
    isArchived = workspace.isArchived,
    panes = panes.sortedBy { it.paneIndex }.map { it.toDomain() },
)
