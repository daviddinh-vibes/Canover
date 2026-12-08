/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.backup

import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import mozilla.appservices.places.BookmarkRoot
import mozilla.components.browser.state.state.createTab
import mozilla.components.concept.storage.BookmarkInfo
import mozilla.components.concept.storage.BookmarkNode
import mozilla.components.concept.storage.BookmarkNodeType
import mozilla.components.concept.storage.BookmarksStorage
import mozilla.components.concept.storage.FrecencyThresholdOption
import mozilla.components.concept.storage.HistoryStorage
import mozilla.components.concept.storage.bookmarks.InsertableBookmarkTreeRoot
import mozilla.components.concept.storage.PageObservation
import mozilla.components.concept.storage.PageVisit
import mozilla.components.concept.storage.SearchResult
import mozilla.components.concept.storage.TopFrecentSiteInfo
import mozilla.components.concept.storage.VisitInfo
import mozilla.components.concept.storage.VisitType
import mozilla.components.feature.tab.collections.Tab
import mozilla.components.feature.tab.collections.TabCollection
import mozilla.components.feature.top.sites.PinnedSiteStorage
import mozilla.components.feature.top.sites.TopSite
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.bookmarks.InMemoryBookmarkTagsStorage
import org.mozilla.fenix.components.TabCollectionStorage
import org.mozilla.fenix.ext.getPreferenceKey
import org.mozilla.fenix.utils.Settings
import java.io.ByteArrayOutputStream
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CanoverBackupRepositoryTest {

    private lateinit var settings: Settings
    private lateinit var bookmarksStorage: InMemoryBookmarksStorage
    private lateinit var tagsStorage: InMemoryBookmarkTagsStorage
    private lateinit var historyStorage: InMemoryHistoryStorage
    private lateinit var tabCollectionStorage: TabCollectionStorage
    private lateinit var pinnedSiteStorage: PinnedSiteStorage

    @Before
    fun setUp() {
        settings = Settings(testContext)
        settings.preferences.edit(commit = true) { clear() }
        bookmarksStorage = InMemoryBookmarksStorage()
        tagsStorage = InMemoryBookmarkTagsStorage()
        historyStorage = InMemoryHistoryStorage()
        tabCollectionStorage = mockk(relaxed = true)
        pinnedSiteStorage = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        settings.preferences.edit(commit = true) { clear() }
    }

    private fun repository(): CanoverBackupRepository = CanoverBackupRepository(
        context = testContext,
        bookmarksStorage = bookmarksStorage,
        bookmarkTagsStorage = tagsStorage,
        tabCollectionStorage = tabCollectionStorage,
        pinnedSiteStorage = pinnedSiteStorage,
        historyStorage = historyStorage,
        settings = settings,
        nowMillis = { 1_760_000_000_000L },
    )

    @Test
    fun `full encrypted export and restore round-trips bookmarks tags collections shortcuts history and safe prefs`() = runTest {
        val folderGuid = bookmarksStorage.addFolder(BookmarkRoot.Mobile.id, "Reading", null).getOrThrow()
        bookmarksStorage.addItem(folderGuid, "https://example.org", "Example Org", null)
        bookmarksStorage.addItem(BookmarkRoot.Toolbar.id, "https://canover.org", "Canover", null)
        tagsStorage.setTagsForUrl("https://example.org", listOf("research", "reading"))

        val fakeTab = mockk<Tab>(relaxed = true)
        coEvery { fakeTab.title } returns "Saved Tab"
        coEvery { fakeTab.url } returns "https://saved.example"
        val fakeCollection = mockk<TabCollection>(relaxed = true)
        coEvery { fakeCollection.title } returns "Work"
        coEvery { fakeCollection.tabs } returns listOf(fakeTab)
        coEvery { tabCollectionStorage.getCollectionsList() } returnsMany listOf(
            listOf(fakeCollection),
            emptyList(),
        )
        coEvery { tabCollectionStorage.createCollection(any(), any()) } returns 42L

        val pinned = TopSite.Pinned(id = 1L, title = "Pinned One", url = "https://pin.example", createdAt = 1L)
        coEvery { pinnedSiteStorage.getPinnedSites() } returnsMany listOf(
            listOf(pinned),
            emptyList(),
        )

        historyStorage.recordVisit("https://visited.example", PageVisit(VisitType.TYPED))
        historyStorage.recordObservation("https://visited.example", PageObservation(title = "Visited Page"))

        settings.shouldUseSepiaTheme = true
        settings.accentColorKey = "ocean"
        val pinRecordKey = "pref_key_app_lock_pin_record"
        settings.preferences.edit(commit = true) {
            putString(pinRecordKey, "{\"hash\":\"secret\"}")
        }

        val out = ByteArrayOutputStream()
        val exportResult = repository().exportBackup(out, "pass-123".toCharArray())
        assertTrue(exportResult.isSuccess)
        val exportSummary = exportResult.getOrThrow()
        assertEquals(2, exportSummary.bookmarkCount)
        assertEquals(1, exportSummary.tagCount)
        assertEquals(1, exportSummary.collectionCount)
        assertEquals(1, exportSummary.pinnedSiteCount)
        assertEquals(1, exportSummary.historyVisitCount)
        assertEquals(0, exportSummary.customThemeCount)
        assertTrue(exportSummary.encrypted)

        val backupBytes = out.toByteArray()

        // Ensure PIN secret was never serialized in backup payload
        val decodedPayload = CanoverBackupCrypto.decode(backupBytes, "pass-123".toCharArray())
        assertFalse(decodedPayload.preferences.strings.containsKey(pinRecordKey))

        // Wipe everything locally before restoring
        bookmarksStorage.clearAllForTest()
        tagsStorage.removeTagsForUrl("https://example.org")
        historyStorage.deleteEverything()
        settings.shouldUseSepiaTheme = false
        settings.shouldUseLightTheme = true
        settings.accentColorKey = "violet"

        val restoreResult = repository().restoreBackup(backupBytes, "pass-123".toCharArray())
        assertTrue(restoreResult.isSuccess)

        val restoredMobile = bookmarksStorage.getTree(BookmarkRoot.Mobile.id, recursive = true).getOrNull()
        assertEquals(1, restoredMobile?.children?.size)
        assertEquals("Reading", restoredMobile?.children?.first()?.title)
        assertEquals(
            "https://example.org",
            restoredMobile?.children?.first()?.children?.first()?.url,
        )
        assertEquals(listOf("research", "reading"), tagsStorage.getTagsForUrl("https://example.org"))

        coVerify { tabCollectionStorage.createCollection("Work", match { it.size == 1 && it[0].content.url == "https://saved.example" }) }
        coVerify { pinnedSiteStorage.addPinnedSite("Pinned One", "https://pin.example", false) }

        val restoredHistory = historyStorage.getDetailedVisits(0L, Long.MAX_VALUE)
        assertEquals(1, restoredHistory.size)
        assertEquals("https://visited.example", restoredHistory.first().url)
        assertEquals("Visited Page", restoredHistory.first().title)

        assertTrue(settings.shouldUseSepiaTheme)
        assertFalse(settings.shouldUseLightTheme)
        assertEquals("ocean", settings.accentColorKey)
    }

    @Test
    fun `wrong passphrase preserves all existing bookmarks tags and settings`() = runTest {
        bookmarksStorage.addItem(BookmarkRoot.Mobile.id, "https://keep.me", "Keep", null)
        tagsStorage.setTagsForUrl("https://keep.me", listOf("important"))
        settings.shouldUseAquaTheme = true

        val out = ByteArrayOutputStream()
        repository().exportBackup(out, "secret-A".toCharArray()).getOrThrow()

        // Mutate current browser data to confirm failed restore never wipes or overwrites it
        bookmarksStorage.addItem(BookmarkRoot.Mobile.id, "https://newer.local", "Newer", null)
        val result = repository().restoreBackup(out.toByteArray(), "wrong-secret".toCharArray())
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is WrongBackupPassphraseException)

        val mobile = bookmarksStorage.getTree(BookmarkRoot.Mobile.id, recursive = true).getOrThrow()
        assertEquals(2, mobile?.children?.size)
        assertEquals(listOf("important"), tagsStorage.getTagsForUrl("https://keep.me"))
        assertTrue(settings.shouldUseAquaTheme)
    }

    @Test
    fun `crafted backup cannot inject non-allowlisted preferences like app lock`() = runTest {
        val pinPrefKey = "pref_key_app_lock_pin_record"
        val appLockKey = testContext.getPreferenceKey(R.string.pref_key_app_lock)
        val crafted = CanoverBackupPayload(
            createdAtMillis = 1L,
            preferences = BackupPreferences(
                booleans = mapOf(appLockKey to true),
                strings = mapOf(pinPrefKey to "hijacked"),
            ),
        )
        val bytes = CanoverBackupCrypto.encode(crafted, null)
        val result = repository().restoreBackup(bytes, null)
        assertTrue(result.isSuccess)
        assertFalse(settings.preferences.contains(pinPrefKey))
        assertFalse(settings.preferences.contains(appLockKey))
    }

    private class InMemoryBookmarksStorage : BookmarksStorage {
        private val roots = linkedMapOf(
            BookmarkRoot.Mobile.id to mutableListOf<BookmarkNode>(),
            BookmarkRoot.Menu.id to mutableListOf<BookmarkNode>(),
            BookmarkRoot.Toolbar.id to mutableListOf<BookmarkNode>(),
            BookmarkRoot.Unfiled.id to mutableListOf<BookmarkNode>(),
        )
        private val foldersByGuid = linkedMapOf<String, BookmarkNode>()

        fun clearAllForTest() {
            roots.values.forEach { it.clear() }
            foldersByGuid.clear()
        }

        override suspend fun warmUp() = Unit
        override fun cleanup() = Unit
        override fun cancelWrites() = Unit
        override fun cancelReads() = Unit

        override suspend fun getTree(guid: String, recursive: Boolean): Result<BookmarkNode?> {
            val children = roots[guid] ?: foldersByGuid[guid]?.let { findChildrenList(guid) } ?: return Result.success(null)
            return Result.success(
                BookmarkNode(
                    type = BookmarkNodeType.FOLDER,
                    guid = guid,
                    parentGuid = null,
                    position = 0u,
                    title = guid,
                    url = null,
                    dateAdded = 0L,
                    lastModified = 0L,
                    children = if (recursive) children.map { materializeRecursive(it) } else children.toList(),
                ),
            )
        }

        private fun materializeRecursive(node: BookmarkNode): BookmarkNode =
            if (node.type == BookmarkNodeType.FOLDER) {
                node.copy(children = findChildrenList(node.guid).orEmpty().map { materializeRecursive(it) })
            } else {
                node
            }

        private fun findChildrenList(guid: String): MutableList<BookmarkNode>? {
            roots[guid]?.let { return it }
            return folderChildren[guid]
        }

        private val folderChildren = linkedMapOf<String, MutableList<BookmarkNode>>()

        override suspend fun addItem(parentGuid: String, url: String, title: String, position: UInt?): Result<String> {
            val target = findChildrenList(parentGuid) ?: return Result.failure(IllegalArgumentException("Missing parent"))
            val guid = UUID.randomUUID().toString()
            target.add(
                BookmarkNode(BookmarkNodeType.ITEM, guid, parentGuid, target.size.toUInt(), title, url, 0L, 0L, null),
            )
            return Result.success(guid)
        }

        override suspend fun addFolder(parentGuid: String, title: String, position: UInt?): Result<String> {
            val target = findChildrenList(parentGuid) ?: return Result.failure(IllegalArgumentException("Missing parent"))
            val guid = UUID.randomUUID().toString()
            val folder = BookmarkNode(BookmarkNodeType.FOLDER, guid, parentGuid, target.size.toUInt(), title, null, 0L, 0L, emptyList())
            target.add(folder)
            foldersByGuid[guid] = folder
            folderChildren[guid] = mutableListOf()
            return Result.success(guid)
        }

        override suspend fun addSeparator(parentGuid: String, position: UInt?): Result<String> {
            val target = findChildrenList(parentGuid) ?: return Result.failure(IllegalArgumentException("Missing parent"))
            val guid = UUID.randomUUID().toString()
            target.add(BookmarkNode(BookmarkNodeType.SEPARATOR, guid, parentGuid, target.size.toUInt(), null, null, 0L, 0L, null))
            return Result.success(guid)
        }

        override suspend fun deleteNode(guid: String): Result<Boolean> {
            var removed = false
            roots.values.forEach { list -> if (list.removeAll { it.guid == guid }) removed = true }
            folderChildren.values.forEach { list -> if (list.removeAll { it.guid == guid }) removed = true }
            foldersByGuid.remove(guid)
            folderChildren.remove(guid)
            return Result.success(removed)
        }

        override suspend fun getBookmark(guid: String): Result<BookmarkNode?> = Result.success(null)
        override suspend fun getBookmarksWithUrl(url: String): Result<List<BookmarkNode>> = Result.success(emptyList())
        override suspend fun getRecentBookmarks(limit: Int, maxAge: Long?): Result<List<BookmarkNode>> = Result.success(emptyList())
        override suspend fun searchBookmarks(query: String, limit: Int): Result<List<BookmarkNode>> = Result.success(emptyList())
        override suspend fun updateNode(guid: String, info: BookmarkInfo): Result<Unit> = Result.success(Unit)
        override suspend fun countBookmarksInTrees(guids: List<String>): UInt = 0u
        override suspend fun insertTree(tree: InsertableBookmarkTreeRoot): Result<String> =
            Result.failure(UnsupportedOperationException())
        override suspend fun runMaintenance(dbSizeLimit: UInt) = Unit
    }

    private class InMemoryHistoryStorage : HistoryStorage {
        private val visits = mutableListOf<VisitInfo>()

        override suspend fun warmUp() = Unit
        override fun cleanup() = Unit
        override fun cancelWrites() = Unit
        override fun cancelReads() = Unit

        override fun canAddUri(uri: String): Boolean = true

        override suspend fun recordVisit(uri: String, visit: PageVisit) {
            visits.add(VisitInfo(uri, null, System.currentTimeMillis(), visit.visitType, null, false))
        }

        override suspend fun recordObservation(uri: String, observation: PageObservation) {
            val idx = visits.indexOfLast { it.url == uri }
            if (idx >= 0) {
                visits[idx] = visits[idx].copy(title = observation.title)
            }
        }

        override suspend fun getVisited(uris: List<String>): List<Boolean> = emptyList()
        override suspend fun getVisited(): List<String> = visits.map { it.url }
        override suspend fun getDetailedVisits(start: Long, end: Long, excludeTypes: List<VisitType>): List<VisitInfo> =
            visits.toList()
        override suspend fun getVisitsPaginated(offset: Long, count: Long, excludeTypes: List<VisitType>): List<VisitInfo> =
            visits.toList()
        override suspend fun getTopFrecentSites(numItems: Int, frecencyThreshold: FrecencyThresholdOption): List<TopFrecentSiteInfo> =
            emptyList()
        override fun getSuggestions(query: String, limit: Int): List<SearchResult> = emptyList()
        override suspend fun deleteVisitsSince(since: Long) = Unit
        override suspend fun deleteVisitsBetween(startTime: Long, endTime: Long) = Unit
        override suspend fun deleteVisitsFor(url: String) = Unit
        override suspend fun deleteVisit(url: String, timestamp: Long) = Unit
        override suspend fun deleteEverything() {
            visits.clear()
        }
        override suspend fun runMaintenance(dbSizeLimit: UInt) = Unit
    }
}
