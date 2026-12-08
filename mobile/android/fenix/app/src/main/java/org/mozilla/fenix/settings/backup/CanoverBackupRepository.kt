/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.backup

import android.content.Context
import mozilla.appservices.places.BookmarkRoot
import mozilla.components.browser.state.state.createTab
import mozilla.components.concept.storage.BookmarkNode
import mozilla.components.concept.storage.BookmarkNodeType
import mozilla.components.concept.storage.BookmarksStorage
import mozilla.components.concept.storage.HistoryStorage
import mozilla.components.concept.storage.PageObservation
import mozilla.components.concept.storage.PageVisit
import mozilla.components.concept.storage.VisitType
import mozilla.components.feature.top.sites.PinnedSiteStorage
import mozilla.components.feature.top.sites.TopSite
import org.mozilla.fenix.bookmarks.BookmarkTagsStorage
import org.mozilla.fenix.components.TabCollectionStorage
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.backup.FlexBackupAdapter
import org.mozilla.fenix.utils.Settings
import java.io.InputStream
import java.io.OutputStream

private val BACKUP_BOOKMARK_ROOTS = listOf(
    BookmarkRoot.Mobile.id,
    BookmarkRoot.Menu.id,
    BookmarkRoot.Toolbar.id,
    BookmarkRoot.Unfiled.id,
)

private const val TYPE_FOLDER = "folder"
private const val TYPE_ITEM = "item"
private const val TYPE_SEPARATOR = "separator"

/**
 * Coordinates full local browser-data export and restore across bookmarks, tags, collections,
 * pinned shortcuts, browsing history, and portable preferences.
 */
@Suppress("LongParameterList")
internal class CanoverBackupRepository(
    private val context: Context,
    private val bookmarksStorage: BookmarksStorage,
    private val bookmarkTagsStorage: BookmarkTagsStorage,
    private val tabCollectionStorage: TabCollectionStorage,
    private val pinnedSiteStorage: PinnedSiteStorage,
    private val historyStorage: HistoryStorage,
    private val settings: Settings,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) {
    /** Production factory bound to [context]'s core storage components. */
    constructor(context: Context) : this(
        context = context.applicationContext,
        bookmarksStorage = context.applicationContext.components.core.bookmarksStorage,
        bookmarkTagsStorage = context.applicationContext.components.core.bookmarkTagsStorage,
        tabCollectionStorage = context.applicationContext.components.core.tabCollectionStorage,
        pinnedSiteStorage = context.applicationContext.components.core.pinnedSiteStorage,
        historyStorage = context.applicationContext.components.core.historyStorage,
        settings = context.applicationContext.components.settings,
    )

    /** Exports browser data into [outputStream], encrypting with [passphrase] when non-empty. */
    suspend fun exportBackup(
        outputStream: OutputStream,
        passphrase: CharArray?,
    ): Result<CanoverBackupSummary> = runCatching {
        val payload = collectPayload()
        val encoded = CanoverBackupCrypto.encode(payload, passphrase)
        outputStream.use { it.write(encoded) }

        CanoverBackupSummary(
            bookmarkCount = payload.bookmarks.sumOf { countBookmarkItems(it.children) },
            tagCount = payload.bookmarkTags.size,
            collectionCount = payload.collections.size,
            pinnedSiteCount = payload.pinnedSites.size,
            historyVisitCount = payload.historyVisits.size,
            customThemeCount = 0,
            preferenceCount = payload.preferences.booleans.size + payload.preferences.strings.size,
            encrypted = passphrase != null && passphrase.isNotEmpty(),
        )
    }

    /** Inspects the backup file envelope from [bytes] before asking the user for a passphrase. */
    fun inspectEnvelope(bytes: ByteArray): Result<CanoverBackupMetadata> = runCatching {
        CanoverBackupCrypto.inspect(bytes)
    }

    /** Reads bounded backup bytes from [inputStream]. */
    fun readEnvelopeBytes(inputStream: InputStream): Result<ByteArray> = runCatching {
        inputStream.use(CanoverBackupCrypto::readBounded)
    }

    /** Decodes and verifies [envelopeBytes] first, then restores all local data cleanly. */
    suspend fun restoreBackup(
        envelopeBytes: ByteArray,
        passphrase: CharArray?,
    ): Result<CanoverBackupSummary> = runCatching {
        val metadata = CanoverBackupCrypto.inspect(envelopeBytes)
        val payload = CanoverBackupCrypto.decode(envelopeBytes, passphrase)
        FlexBackupAdapter.requireMatchingEdition(payload.edition)

        val restoredBookmarks = restoreBookmarks(payload.bookmarks)
        val restoredTags = restoreBookmarkTags(payload.bookmarkTags)
        val restoredCollections = restoreCollections(payload.collections)
        val restoredPinnedSites = restorePinnedSites(payload.pinnedSites)
        val restoredHistory = restoreHistory(payload.historyVisits)
        val restoredPrefs = BackupPreferenceAllowlist.restoreInto(context, settings.preferences, payload.preferences)
        if (FlexEdition.isWorkspacesEnabled && payload.flexWorkspaces.isNotEmpty()) {
            FlexBackupAdapter.restoreWorkspaces(
                repository = context.applicationContext.components.flexWorkspaceRepository,
                workspaces = payload.flexWorkspaces,
                flexSchemaVersion = payload.flexSchemaVersion,
            )
        }

        CanoverBackupSummary(
            bookmarkCount = restoredBookmarks,
            tagCount = restoredTags,
            collectionCount = restoredCollections,
            pinnedSiteCount = restoredPinnedSites,
            historyVisitCount = restoredHistory,
            customThemeCount = 0,
            preferenceCount = restoredPrefs,
            encrypted = metadata.encrypted,
        )
    }

    private suspend fun collectPayload(): CanoverBackupPayload {
        val bookmarkTrees = BACKUP_BOOKMARK_ROOTS.mapNotNull { rootGuid ->
            val root = bookmarksStorage.getTree(rootGuid, recursive = true).getOrNull() ?: return@mapNotNull null
            BackupBookmarkRootTree(
                rootGuid = rootGuid,
                children = root.children.orEmpty().map { it.toBackupNode() },
            )
        }

        val allTags = buildMap {
            val taggedUrls = bookmarkTagsStorage.getAllTags()
                .flatMap { bookmarkTagsStorage.getUrlsWithTag(it) }
                .distinct()
            for (url in taggedUrls) {
                val tags = bookmarkTagsStorage.getTagsForUrl(url)
                if (tags.isNotEmpty()) {
                    put(url, tags)
                }
            }
        }

        val collections = tabCollectionStorage.getCollectionsList().map { collection ->
            BackupCollection(
                title = collection.title,
                tabs = collection.tabs.map { BackupCollectionTab(title = it.title, url = it.url) },
            )
        }

        val pinnedSites = pinnedSiteStorage.getPinnedSites().map { site ->
            BackupPinnedSite(
                title = site.title.orEmpty(),
                url = site.url,
                isDefault = site is TopSite.Default,
            )
        }

        val historyVisits = historyStorage
            .getDetailedVisits(start = 0L, end = Long.MAX_VALUE)
            .sortedByDescending { it.visitTime }
            .take(MAX_BACKUP_HISTORY_VISITS)
            .mapNotNull { visit ->
                if (visit.url.isBlank()) return@mapNotNull null
                BackupHistoryVisit(
                    url = visit.url,
                    title = visit.title,
                    visitType = visit.visitType.name,
                    visitTimeMillis = visit.visitTime,
                )
            }

        val appVersion = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("")

        val flexWorkspaces = if (FlexEdition.isWorkspacesEnabled) {
            FlexBackupAdapter.exportWorkspaces(context.applicationContext.components.flexWorkspaceRepository)
        } else {
            emptyList()
        }

        return CanoverBackupPayload(
            edition = FlexEdition.currentEdition,
            flexSchemaVersion = if (FlexEdition.isWorkspacesEnabled) FLEX_BACKUP_SCHEMA_VERSION else 0,
            createdAtMillis = nowMillis(),
            appVersion = appVersion,
            bookmarks = bookmarkTrees,
            bookmarkTags = allTags,
            collections = collections,
            pinnedSites = pinnedSites,
            historyVisits = historyVisits,
            preferences = BackupPreferenceAllowlist.exportFrom(context, settings.preferences),
            flexWorkspaces = flexWorkspaces,
        )
    }

    private suspend fun restoreBookmarks(trees: List<BackupBookmarkRootTree>): Int {
        for (rootGuid in BACKUP_BOOKMARK_ROOTS) {
            val existing = bookmarksStorage.getTree(rootGuid, recursive = false).getOrNull() ?: continue
            for (child in existing.children.orEmpty()) {
                bookmarksStorage.deleteNode(child.guid)
            }
        }

        var count = 0
        for (tree in trees) {
            if (tree.rootGuid !in BACKUP_BOOKMARK_ROOTS) continue
            count += insertBookmarkNodes(tree.rootGuid, tree.children)
        }
        return count
    }

    private suspend fun insertBookmarkNodes(
        parentGuid: String,
        nodes: List<BackupBookmarkNode>,
    ): Int {
        var count = 0
        for (node in nodes) {
            when (node.type) {
                TYPE_FOLDER -> {
                    val folderGuid = bookmarksStorage.addFolder(
                        parentGuid = parentGuid,
                        title = node.title.orEmpty(),
                        position = null,
                    ).getOrNull() ?: continue
                    count += insertBookmarkNodes(folderGuid, node.children)
                }
                TYPE_ITEM -> {
                    val url = node.url?.takeIf { it.isNotBlank() } ?: continue
                    if (bookmarksStorage.addItem(parentGuid, url, node.title.orEmpty(), null).isSuccess) {
                        count++
                    }
                }
                TYPE_SEPARATOR -> {
                    bookmarksStorage.addSeparator(parentGuid, null)
                }
            }
        }
        return count
    }

    private fun restoreBookmarkTags(tagsByUrl: Map<String, List<String>>): Int {
        val existingUrls = bookmarkTagsStorage.getAllTags()
            .flatMap { bookmarkTagsStorage.getUrlsWithTag(it) }
            .distinct()
        existingUrls.forEach(bookmarkTagsStorage::removeTagsForUrl)

        var count = 0
        for ((url, tags) in tagsByUrl) {
            if (url.isNotBlank() && tags.isNotEmpty()) {
                bookmarkTagsStorage.setTagsForUrl(url, tags)
                if (bookmarkTagsStorage.getTagsForUrl(url).isNotEmpty()) {
                    count++
                }
            }
        }
        return count
    }

    private suspend fun restoreCollections(collections: List<BackupCollection>): Int {
        tabCollectionStorage.getCollectionsList().forEach { tabCollectionStorage.removeCollection(it) }
        var count = 0
        for (collection in collections) {
            val title = collection.title.trim()
            if (title.isEmpty()) continue
            val sessions = collection.tabs
                .filter { it.url.isNotBlank() }
                .map { createTab(url = it.url, title = it.title.ifBlank { it.url }) }
            if (sessions.isEmpty()) continue
            if (tabCollectionStorage.createCollection(title, sessions) != null) {
                count++
            }
        }
        return count
    }

    private suspend fun restorePinnedSites(pinnedSites: List<BackupPinnedSite>): Int {
        pinnedSiteStorage.getPinnedSites().forEach { pinnedSiteStorage.removePinnedSite(it) }
        var count = 0
        for (site in pinnedSites) {
            if (site.url.isBlank()) continue
            pinnedSiteStorage.addPinnedSite(
                title = site.title.ifBlank { site.url },
                url = site.url,
                isDefault = site.isDefault,
            )
            count++
        }
        return count
    }

    private suspend fun restoreHistory(visits: List<BackupHistoryVisit>): Int {
        historyStorage.deleteEverything()
        var count = 0
        for (visit in visits.take(MAX_BACKUP_HISTORY_VISITS).asReversed()) {
            if (visit.url.isBlank()) continue
            val visitType = runCatching { VisitType.valueOf(visit.visitType) }.getOrDefault(VisitType.LINK)
            historyStorage.recordVisit(visit.url, PageVisit(visitType = visitType))
            if (!visit.title.isNullOrBlank()) {
                historyStorage.recordObservation(visit.url, PageObservation(title = visit.title))
            }
            count++
        }
        return count
    }

    private fun BookmarkNode.toBackupNode(): BackupBookmarkNode =
        when (type) {
            BookmarkNodeType.FOLDER -> BackupBookmarkNode(
                type = TYPE_FOLDER,
                title = title,
                children = children.orEmpty().map { it.toBackupNode() },
            )
            BookmarkNodeType.ITEM -> BackupBookmarkNode(
                type = TYPE_ITEM,
                title = title,
                url = url,
            )
            BookmarkNodeType.SEPARATOR -> BackupBookmarkNode(type = TYPE_SEPARATOR)
        }

    private fun countBookmarkItems(nodes: List<BackupBookmarkNode>): Int =
        nodes.sumOf { node ->
            when (node.type) {
                TYPE_ITEM -> 1
                TYPE_FOLDER -> countBookmarkItems(node.children)
                else -> 0
            }
        }
}
