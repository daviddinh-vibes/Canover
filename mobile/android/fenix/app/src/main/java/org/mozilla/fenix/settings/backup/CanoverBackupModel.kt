/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.backup

import kotlinx.serialization.Serializable

/** Current schema version for Canover local backup payloads. */
internal const val BACKUP_PAYLOAD_SCHEMA_VERSION = 1

/** Current schema version for the Flex workspace section of backup payloads. */
internal const val FLEX_BACKUP_SCHEMA_VERSION = 1

/** Current outer envelope format marker and version. */
internal const val BACKUP_FORMAT_MAGIC = "canover-backup"
internal const val BACKUP_ENVELOPE_VERSION = 1

/** Maximum supported history visits per backup to keep exports fast and bounded. */
internal const val MAX_BACKUP_HISTORY_VISITS = 5_000

/** Outer envelope written to `.canoverbackup` files via Android Storage Access Framework. */
@Serializable
internal data class CanoverBackupEnvelope(
    val format: String = BACKUP_FORMAT_MAGIC,
    val version: Int = BACKUP_ENVELOPE_VERSION,
    val encrypted: Boolean,
    val kdf: String? = null,
    val iterations: Int? = null,
    val saltBase64: String? = null,
    val nonceBase64: String? = null,
    val payloadBase64: String,
)

/** Metadata read safely from a backup header before prompting for a decryption passphrase. */
internal data class CanoverBackupMetadata(
    val version: Int,
    val encrypted: Boolean,
)

/** Complete local backup payload covering browser data, themes, and portable preferences. */
@Serializable
internal data class CanoverBackupPayload(
    val schemaVersion: Int = BACKUP_PAYLOAD_SCHEMA_VERSION,
    val edition: String = "flagship",
    val flexSchemaVersion: Int = 0,
    val createdAtMillis: Long,
    val appVersion: String = "",
    val bookmarks: List<BackupBookmarkRootTree> = emptyList(),
    val bookmarkTags: Map<String, List<String>> = emptyMap(),
    val collections: List<BackupCollection> = emptyList(),
    val pinnedSites: List<BackupPinnedSite> = emptyList(),
    val historyVisits: List<BackupHistoryVisit> = emptyList(),
    val preferences: BackupPreferences = BackupPreferences(),
    val flexWorkspaces: List<BackupFlexWorkspace> = emptyList(),
)

/** Serializable Canover Flex workspace metadata and pane URLs (normal mode only). */
@Serializable
internal data class BackupFlexWorkspace(
    val id: String,
    val tabGroupId: String,
    val name: String,
    val accent: String,
    val layout: String = "SINGLE",
    val splitRatio: Float = 0.5f,
    val sidebarSide: String = "LEFT",
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
    val lastModified: Long = 0L,
    val isArchived: Boolean = false,
    val panes: List<BackupFlexPane> = emptyList(),
)

/** Serializable pane entry inside a [BackupFlexWorkspace]. */
@Serializable
internal data class BackupFlexPane(
    val paneIndex: Int,
    val lastUrl: String? = null,
    val lastTitle: String? = null,
)

/** Serializable bookmark tree rooted at one system bookmark root (`mobile`, `menu`, `toolbar`, `unfiled`). */
@Serializable
internal data class BackupBookmarkRootTree(
    val rootGuid: String,
    val children: List<BackupBookmarkNode> = emptyList(),
)

/** Serializable bookmark item, folder, or separator node. */
@Serializable
internal data class BackupBookmarkNode(
    val type: String,
    val title: String? = null,
    val url: String? = null,
    val children: List<BackupBookmarkNode> = emptyList(),
)

/** Serializable saved collection and its ordered tab entries. */
@Serializable
internal data class BackupCollection(
    val title: String,
    val tabs: List<BackupCollectionTab> = emptyList(),
)

/** Serializable saved tab inside a [BackupCollection]. */
@Serializable
internal data class BackupCollectionTab(
    val title: String,
    val url: String,
)

/** Serializable pinned shortcut / top site entry. */
@Serializable
internal data class BackupPinnedSite(
    val title: String,
    val url: String,
    val isDefault: Boolean = false,
)

/** Serializable browsing history visit entry. */
@Serializable
internal data class BackupHistoryVisit(
    val url: String,
    val title: String? = null,
    val visitType: String,
    val visitTimeMillis: Long,
)

/** Allowlisted portable Canover preferences backed up without secrets or device-bound state. */
@Serializable
internal data class BackupPreferences(
    val booleans: Map<String, Boolean> = emptyMap(),
    val strings: Map<String, String> = emptyMap(),
)

/** Counts returned to the UI after a successful backup export or restore. */
internal data class CanoverBackupSummary(
    val bookmarkCount: Int,
    val tagCount: Int,
    val collectionCount: Int,
    val pinnedSiteCount: Int,
    val historyVisitCount: Int,
    val customThemeCount: Int,
    val preferenceCount: Int,
    val encrypted: Boolean,
)

/** Raised when a selected file is not a valid Canover backup container or fails payload bounds. */
internal class InvalidBackupFileException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

/** Raised when a backup envelope specifies a newer incompatible version. */
internal class UnsupportedBackupVersionException(version: Int) :
    IllegalArgumentException("Unsupported backup version: $version")

/** Raised when an encrypted backup requires a valid passphrase or the supplied passphrase is wrong. */
internal class WrongBackupPassphraseException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

/** Raised when restoring a backup created by a different Canover edition (e.g. Flex into Flagship). */
internal class BackupEditionMismatchException(
    val backupEdition: String,
    val targetEdition: String,
) : IllegalArgumentException(
    "Cannot restore a '$backupEdition' backup into Canover '$targetEdition' edition.",
)
