/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.bookmarks

import androidx.navigation.NavController
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mozilla.appservices.places.BookmarkRoot
import mozilla.components.concept.storage.BookmarkNode
import mozilla.components.concept.storage.BookmarkNodeType
import mozilla.components.concept.storage.BookmarksStorage
import mozilla.components.feature.tabs.TabsUseCases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.bookmarks.BookmarksUseCase
import org.mozilla.fenix.components.bookmarks.LastSavedFolderCache
import org.mozilla.fenix.components.usecases.FenixBrowserUseCases

@OptIn(ExperimentalCoroutinesApi::class)
class CanoverBookmarksOrganizationTest {

    @Test
    fun `InMemoryBookmarkTagsStorage normalizes, deduplicates, migrates, and summarizes tags`() {
        val storage = InMemoryBookmarkTagsStorage()

        storage.setTagsForUrl(
            "https://example.com",
            listOf("  #Research ", "research", " Reading List ", ""),
        )
        assertEquals(listOf("Research", "Reading List"), storage.getTagsForUrl("https://example.com"))

        storage.setTagsForUrl("https://canover.org", listOf("research", "browser"))
        val summaries = storage.getTagSummaries()
        assertEquals(
            listOf(
                TagSummary("Research", 2),
                TagSummary("browser", 1),
                TagSummary("Reading List", 1),
            ),
            summaries,
        )

        assertEquals(setOf("https://example.com", "https://canover.org"), storage.getUrlsWithTag("RESEARCH"))
        assertEquals(setOf("https://canover.org"), storage.getUrlsMatchingTagQuery("#brow"))

        storage.migrateUrlTags("https://example.com", "https://example.org")
        assertEquals(emptyList<String>(), storage.getTagsForUrl("https://example.com"))
        assertEquals(listOf("Research", "Reading List"), storage.getTagsForUrl("https://example.org"))

        storage.removeTagsForUrl("https://example.org")
        assertEquals(emptyList<String>(), storage.getTagsForUrl("https://example.org"))
    }

    @Test
    fun `bookmarksReducer commits comma-delimited tags and supports tag removal`() {
        val bookmark = BookmarkItem.Bookmark("https://example.com", "Example", "https://example.com", "guid-1", null)
        val initial =
            BookmarksState.default.copy(
                bookmarksEditBookmarkState = BookmarksEditBookmarkState(bookmark = bookmark, folder = mobileFolder()),
            )

        val afterComma = bookmarksReducer(initial, EditBookmarkAction.TagInputChanged("work,"))
        assertEquals(listOf("work"), afterComma.bookmarksEditBookmarkState?.tags)
        assertEquals("", afterComma.bookmarksEditBookmarkState?.tagInput)

        val afterSecond = bookmarksReducer(afterComma, EditBookmarkAction.TagAdded("#Design"))
        assertEquals(listOf("work", "Design"), afterSecond.bookmarksEditBookmarkState?.tags)

        val afterRemoved = bookmarksReducer(afterSecond, EditBookmarkAction.TagRemoved("WORK"))
        assertEquals(listOf("Design"), afterRemoved.bookmarksEditBookmarkState?.tags)
    }

    @Test
    fun `bookmarksReducer transitions sections, clears search on tag selection, and tracks collections`() {
        val bookmark = BookmarkItem.Bookmark("https://example.com", "Example", "https://example.com", "guid-1", null)
        val collection = SavedCollectionItem(id = 42L, title = "Weekend", tabs = emptyList())
        val searching =
            BookmarksState.default.copy(
                searchState = SearchState("work"),
                activeSection = SavedPagesSection.FOLDERS,
                collections = listOf(collection),
            )

        val afterTag = bookmarksReducer(searching, SavedPagesAction.TagSelected("work"))
        assertEquals(SavedPagesSection.TAGS, afterTag.activeSection)
        assertEquals("work", afterTag.selectedTag)
        assertNull(afterTag.searchState)

        val afterExpand = bookmarksReducer(afterTag, CollectionAction.ToggleExpanded(42L))
        assertEquals(setOf(42L), afterExpand.expandedCollectionIds)

        val afterSave =
            bookmarksReducer(
                afterExpand,
                CollectionAction.SaveBookmarkToExistingCollection(bookmark = bookmark, collection = collection),
            )
        assertEquals(BookmarksSnackbarState.SavedToCollection("Weekend"), afterSave.bookmarksSnackbarState)
        assertNull(afterSave.collectionPickerState)
    }

    @Test
    fun `middleware persists tags on edit, matches tags during search, and cleans up orphaned tags`() = runTest {
        val bookmarkNode =
            BookmarkNode(
                type = BookmarkNodeType.ITEM,
                guid = "bm-1",
                parentGuid = BookmarkRoot.Mobile.id,
                position = 0u,
                title = "Portal",
                url = "https://portal.invalid",
                dateAdded = 100L,
                lastModified = 100L,
                children = null,
            )
        val mobileNode =
            BookmarkNode(
                type = BookmarkNodeType.FOLDER,
                guid = BookmarkRoot.Mobile.id,
                parentGuid = BookmarkRoot.Root.id,
                position = 0u,
                title = "Bookmarks",
                url = null,
                dateAdded = 100L,
                lastModified = 100L,
                children = listOf(bookmarkNode),
            )

        val storage = mockk<BookmarksStorage>(relaxed = true)
        coEvery { storage.countBookmarksInTrees(any()) } returns 0u
        coEvery { storage.getBookmark(BookmarkRoot.Mobile.id) } returns Result.success(mobileNode)
        coEvery { storage.getBookmark("bm-1") } returns Result.success(bookmarkNode)
        coEvery { storage.getTree(BookmarkRoot.Mobile.id) } returns Result.success(mobileNode)
        coEvery { storage.updateNode(any(), any()) } returns Result.success(Unit)
        coEvery { storage.searchBookmarks("docs", any()) } returns Result.success(emptyList())
        coEvery { storage.getBookmarksWithUrl("https://portal.invalid") } returns Result.success(listOf(bookmarkNode))
        coEvery { storage.deleteNode("bm-1") } returns Result.success(true)

        val tagsStorage = InMemoryBookmarkTagsStorage()
        val collectionsRepo = FakeSavedCollectionsRepository()
        val middleware = buildTestMiddleware(this, storage, tagsStorage, collectionsRepo)

        val store = BookmarksStore(initialState = BookmarksState.default, middleware = listOf(middleware))
        store.dispatch(ViewAppeared())
        advanceUntilIdle()

        val loaded = store.state.bookmarkItems.filterIsInstance<BookmarkItem.Bookmark>().single()
        store.dispatch(BookmarksListMenuAction.Bookmark.EditClicked(loaded))
        store.dispatch(EditBookmarkAction.TagAdded("docs"))
        store.dispatch(BackClicked)
        advanceUntilIdle()

        assertEquals(listOf("docs"), tagsStorage.getTagsForUrl("https://portal.invalid"))
        assertTrue(store.state.allTags.any { it.name == "docs" && it.count == 1 })

        store.dispatch(SearchAction.SearchClicked)
        store.dispatch(SearchAction.SearchQueryChanged("docs"))
        advanceTimeBy(300L)
        advanceUntilIdle()

        val searchResults = store.state.bookmarkItems.filterIsInstance<BookmarkItem.Bookmark>()
        assertEquals(1, searchResults.size)
        assertEquals(listOf("docs"), searchResults.single().tags)

        store.dispatch(SearchAction.SearchDismissed)
        advanceUntilIdle()
        coEvery { storage.getBookmarksWithUrl("https://portal.invalid") } returns Result.success(emptyList())
        store.dispatch(BookmarksListMenuAction.Bookmark.DeleteClicked(searchResults.single()))
        advanceUntilIdle()

        assertEquals(emptyList<String>(), tagsStorage.getTagsForUrl("https://portal.invalid"))
    }

    @Test
    fun `middleware creates renames opens and deletes saved collections`() = runTest {
        val storage = mockk<BookmarksStorage>(relaxed = true)
        val collectionsRepo = FakeSavedCollectionsRepository()
        var browserOpened = false
        var trayOpened = false
        val middleware =
            buildTestMiddleware(
                scope = this,
                bookmarksStorage = storage,
                tagsStorage = InMemoryBookmarkTagsStorage(),
                collectionsRepo = collectionsRepo,
                onNavigateToBrowser = { browserOpened = true },
                onShowTabsTray = { trayOpened = true },
            )
        val store = BookmarksStore(initialState = BookmarksState.default, middleware = listOf(middleware))

        store.dispatch(CollectionAction.CreateRequested)
        store.dispatch(CollectionAction.CreateTitleChanged("Reading"))
        store.dispatch(CollectionAction.CreateConfirmed)
        advanceUntilIdle()
        assertEquals(1, store.state.collections.size)

        val bookmark = BookmarkItem.Bookmark("https://example.com", "Example", "https://example.com", "bm-1", null)
        val created = store.state.collections.single()
        store.dispatch(CollectionAction.SaveBookmarkToExistingCollection(bookmark, created))
        advanceUntilIdle()
        assertEquals(1, store.state.collections.single().tabs.size)

        store.dispatch(CollectionAction.RenameRequested(created))
        store.dispatch(CollectionAction.RenameTitleChanged("Research"))
        store.dispatch(CollectionAction.RenameConfirmed)
        advanceUntilIdle()
        assertEquals("Research", store.state.collections.single().title)

        val savedTab = store.state.collections.single().tabs.single()
        store.dispatch(CollectionAction.OpenTabClicked(savedTab))
        advanceUntilIdle()
        assertTrue(browserOpened)

        store.dispatch(CollectionAction.OpenAllClicked(store.state.collections.single(), isPrivate = false))
        advanceUntilIdle()
        assertTrue(trayOpened)

        store.dispatch(CollectionAction.DeleteCollectionClicked(store.state.collections.single()))
        advanceUntilIdle()
        assertEquals(0, store.state.collections.size)
    }

    private fun mobileFolder() = BookmarkItem.Folder("Bookmarks", BookmarkRoot.Mobile.id, null)

    private fun buildTestMiddleware(
        scope: TestScope,
        bookmarksStorage: BookmarksStorage,
        tagsStorage: BookmarkTagsStorage,
        collectionsRepo: SavedCollectionsRepository,
        onNavigateToBrowser: () -> Unit = {},
        onShowTabsTray: (Boolean) -> Unit = {},
    ): BookmarksMiddleware {
        val cache =
            object : LastSavedFolderCache {
                private var guid: String? = null

                override suspend fun getGuid(): String? = guid

                override suspend fun setGuid(guid: String?) {
                    this.guid = guid
                }
            }
        return BookmarksMiddleware(
            bookmarksStorage = bookmarksStorage,
            addNewTabUseCase = mockk<TabsUseCases.AddNewTabUseCase>(relaxed = true),
            fenixBrowserUseCases = mockk<FenixBrowserUseCases>(relaxed = true),
            openBookmarksInNewTab = false,
            getNavController = { mockk<NavController>(relaxed = true) },
            exitBookmarks = {},
            navigateToBrowser = onNavigateToBrowser,
            navigateToImportDialog = {},
            shareBookmarks = {},
            showTabsTray = onShowTabsTray,
            resolveFolderTitle = { it.title ?: "Bookmarks" },
            getBrowsingMode = { BrowsingMode.Normal },
            saveBookmarkSortOrder = {},
            editBookmarkUseCase = BookmarksUseCase.EditBookmarkUseCase(bookmarksStorage, cache),
            reportResultGlobally = {},
            importEvents = { emptyFlow() },
            lifecycleScope = scope,
            bookmarkTagsStorage = tagsStorage,
            collectionsRepository = collectionsRepo,
        )
    }

    private class FakeSavedCollectionsRepository : SavedCollectionsRepository {
        private var nextId = 1L
        private val collections = mutableListOf<SavedCollectionItem>()

        override suspend fun getCollections(): List<SavedCollectionItem> = collections.toList()

        override suspend fun createCollection(
            title: String,
            bookmarks: List<BookmarkItem.Bookmark>,
        ): SavedCollectionItem? {
            val item =
                SavedCollectionItem(
                    id = nextId++,
                    title = title,
                    tabs = bookmarks.map { SavedCollectionTab(nextId++, it.title, it.url) },
                )
            collections += item
            return item
        }

        override suspend fun addBookmarkToCollection(
            collectionId: Long,
            bookmark: BookmarkItem.Bookmark,
        ): SavedCollectionItem? {
            val idx = collections.indexOfFirst { it.id == collectionId }
            if (idx == -1) return null
            val current = collections[idx]
            val updated = current.copy(tabs = current.tabs + SavedCollectionTab(nextId++, bookmark.title, bookmark.url))
            collections[idx] = updated
            return updated
        }

        override suspend fun renameCollection(collectionId: Long, newTitle: String) {
            val idx = collections.indexOfFirst { it.id == collectionId }
            if (idx != -1) {
                collections[idx] = collections[idx].copy(title = newTitle)
            }
        }

        override suspend fun removeTabFromCollection(collectionId: Long, tabId: Long) {
            val idx = collections.indexOfFirst { it.id == collectionId }
            if (idx != -1) {
                val remaining = collections[idx].tabs.filterNot { it.id == tabId }
                if (remaining.isEmpty()) {
                    collections.removeAt(idx)
                } else {
                    collections[idx] = collections[idx].copy(tabs = remaining)
                }
            }
        }

        override suspend fun deleteCollection(collectionId: Long) {
            collections.removeAll { it.id == collectionId }
        }

        override suspend fun openTab(tab: SavedCollectionTab, private: Boolean) = Unit

        override suspend fun openAllTabs(collectionId: Long, private: Boolean) = Unit
    }
}
