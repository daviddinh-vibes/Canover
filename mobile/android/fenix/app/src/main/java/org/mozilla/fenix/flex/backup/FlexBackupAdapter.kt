/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.backup

import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.data.FlexWorkspaceEntity
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout
import org.mozilla.fenix.flex.data.FlexWorkspacePaneEntity
import org.mozilla.fenix.flex.data.FlexWorkspaceRepository
import org.mozilla.fenix.settings.backup.BackupEditionMismatchException
import org.mozilla.fenix.settings.backup.BackupFlexPane
import org.mozilla.fenix.settings.backup.BackupFlexWorkspace
import org.mozilla.fenix.settings.backup.FLEX_BACKUP_SCHEMA_VERSION

/**
 * Edition-aware adapter bridging [FlexWorkspaceRepository] and Canover's backup payload schema.
 *
 * Enforces:
 * - Cross-edition restore rejection (`flagship` backups rejected in `flex` and vice versa).
 * - No private tabs, cookies, passwords, or engine caches in backup payloads.
 * - Duplicate tab-group prevention on restore.
 */
internal object FlexBackupAdapter {

    /**
     * Validates that a backup payload's [backupEdition] matches [targetEdition].
     * Throws [BackupEditionMismatchException] on mismatch.
     */
    fun requireMatchingEdition(
        backupEdition: String,
        targetEdition: String = FlexEdition.currentEdition,
    ) {
        if (backupEdition != targetEdition) {
            throw BackupEditionMismatchException(
                backupEdition = backupEdition,
                targetEdition = targetEdition,
            )
        }
    }

    /** Exports persistent Flex workspaces into serializable [BackupFlexWorkspace] records. */
    suspend fun exportWorkspaces(repository: FlexWorkspaceRepository): List<BackupFlexWorkspace> =
        repository.getAllWorkspaces().map { it.toBackupModel() }

    /**
     * Restores [workspaces] into [repository] without duplicating existing tab groups.
     * Returns the count of newly imported workspaces.
     */
    suspend fun restoreWorkspaces(
        repository: FlexWorkspaceRepository,
        workspaces: List<BackupFlexWorkspace>,
        flexSchemaVersion: Int,
    ): Int {
        if (flexSchemaVersion > FLEX_BACKUP_SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported Flex backup schema version: $flexSchemaVersion")
        }
        var imported = 0
        workspaces.forEach { backup ->
            val entity = FlexWorkspaceEntity(
                id = backup.id,
                tabGroupId = backup.tabGroupId,
                name = backup.name.trim().ifEmpty { FlexWorkspaceRepository.DEFAULT_WORKSPACE_NAME },
                accent = backup.accent.ifEmpty { FlexWorkspaceRepository.DEFAULT_ACCENT },
                layout = FlexWorkspaceLayout.fromStorage(backup.layout).name,
                splitRatio = FlexWorkspaceLayout.clampSplitRatio(backup.splitRatio),
                sidebarSide = FlexSidebarSide.fromStorage(backup.sidebarSide).name,
                sortOrder = backup.sortOrder,
                createdAt = backup.createdAt,
                lastModified = backup.lastModified,
                isArchived = backup.isArchived,
            )
            val panes = backup.panes
                .filter { it.paneIndex in 0 until FlexEdition.MAX_PANES }
                .map { pane ->
                    FlexWorkspacePaneEntity(
                        workspaceId = backup.id,
                        paneIndex = pane.paneIndex,
                        tabId = null, // tabIds are recreated/resolved on open, never blindly reused across devices
                        lastUrl = pane.lastUrl,
                        lastTitle = pane.lastTitle,
                    )
                }
            if (repository.importWorkspaceFromBackup(entity, panes)) {
                imported++
            }
        }
        return imported
    }

    internal fun FlexWorkspace.toBackupModel(): BackupFlexWorkspace = BackupFlexWorkspace(
        id = id,
        tabGroupId = tabGroupId,
        name = name,
        accent = accent,
        layout = layout.name,
        splitRatio = FlexWorkspaceLayout.clampSplitRatio(splitRatio),
        sidebarSide = sidebarSide.name,
        sortOrder = sortOrder,
        createdAt = createdAt,
        lastModified = lastModified,
        isArchived = isArchived,
        panes = panes
            .filter { it.paneIndex in 0 until FlexEdition.MAX_PANES }
            .sortedBy { it.paneIndex }
            .map { pane ->
                BackupFlexPane(
                    paneIndex = pane.paneIndex,
                    lastUrl = pane.lastUrl,
                    lastTitle = pane.lastTitle,
                )
            },
    )
}
