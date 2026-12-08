/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.bookmarks

import mozilla.components.browser.state.state.createTab
import mozilla.components.feature.tab.collections.TabCollection
import mozilla.components.feature.tabs.TabsUseCases
import org.mozilla.fenix.components.TabCollectionStorage
import org.mozilla.fenix.components.usecases.FenixBrowserUseCases

/** State-friendly representation of a saved tab inside a [SavedCollectionItem]. */
internal data class SavedCollectionTab(
    val id: Long,
    val title: String,
    val url: String,
)

/** State-friendly representation of a saved tab collection. */
internal data class SavedCollectionItem(
    val id: Long,
    val title: String,
    val tabs: List<SavedCollectionTab>,
)

/** Abstraction for loading, mutating, and opening collections from Bookmarks & Saved Pages. */
internal interface SavedCollectionsRepository {
    /** Returns current saved collections mapped to [SavedCollectionItem]s. */
    suspend fun getCollections(): List<SavedCollectionItem>

    /** Creates a collection named [title] with optional [bookmarks] as initial pages. */
    suspend fun createCollection(
        title: String,
        bookmarks: List<BookmarkItem.Bookmark> = emptyList(),
    ): SavedCollectionItem?

    /** Adds [bookmark] into the existing collection identified by [collectionId]. */
    suspend fun addBookmarkToCollection(
        collectionId: Long,
        bookmark: BookmarkItem.Bookmark,
    ): SavedCollectionItem?

    /** Renames collection [collectionId] to [newTitle]. */
    suspend fun renameCollection(
        collectionId: Long,
        newTitle: String,
    )

    /** Removes [tabId] from collection [collectionId] (deletes collection if it was the last tab). */
    suspend fun removeTabFromCollection(
        collectionId: Long,
        tabId: Long,
    )

    /** Deletes collection [collectionId]. */
    suspend fun deleteCollection(collectionId: Long)

    /** Opens a saved [tab] in normal or private browsing mode. */
    suspend fun openTab(
        tab: SavedCollectionTab,
        private: Boolean,
    )

    /** Opens all tabs in collection [collectionId] in normal or private browsing mode. */
    suspend fun openAllTabs(
        collectionId: Long,
        private: Boolean,
    )
}

internal object EmptySavedCollectionsRepository : SavedCollectionsRepository {
    override suspend fun getCollections(): List<SavedCollectionItem> = emptyList()

    override suspend fun createCollection(
        title: String,
        bookmarks: List<BookmarkItem.Bookmark>,
    ): SavedCollectionItem? = null

    override suspend fun addBookmarkToCollection(
        collectionId: Long,
        bookmark: BookmarkItem.Bookmark,
    ): SavedCollectionItem? = null

    override suspend fun renameCollection(collectionId: Long, newTitle: String) = Unit

    override suspend fun removeTabFromCollection(collectionId: Long, tabId: Long) = Unit

    override suspend fun deleteCollection(collectionId: Long) = Unit

    override suspend fun openTab(tab: SavedCollectionTab, private: Boolean) = Unit

    override suspend fun openAllTabs(collectionId: Long, private: Boolean) = Unit
}

internal class DefaultSavedCollectionsRepository(
    private val tabCollectionStorage: TabCollectionStorage,
    private val addNewTabUseCase: TabsUseCases.AddNewTabUseCase,
    private val fenixBrowserUseCases: FenixBrowserUseCases,
    private val openBookmarksInNewTab: Boolean,
) : SavedCollectionsRepository {

    override suspend fun getCollections(): List<SavedCollectionItem> =
        loadRawCollections().map { it.toSavedCollectionItem() }

    override suspend fun createCollection(
        title: String,
        bookmarks: List<BookmarkItem.Bookmark>,
    ): SavedCollectionItem? {
        val cleanedTitle = title.trim()
        if (cleanedTitle.isEmpty()) return null
        val sessions = bookmarks.map { createTab(url = it.url, title = it.title.ifBlank { it.url }) }
        val newId = tabCollectionStorage.createCollection(title = cleanedTitle, sessions = sessions)
        return loadRawCollections().firstOrNull { it.id == newId }?.toSavedCollectionItem()
    }

    override suspend fun addBookmarkToCollection(
        collectionId: Long,
        bookmark: BookmarkItem.Bookmark,
    ): SavedCollectionItem? {
        val collection = loadRawCollections().firstOrNull { it.id == collectionId } ?: return null
        val session = createTab(url = bookmark.url, title = bookmark.title.ifBlank { bookmark.url })
        tabCollectionStorage.addTabsToCollection(collection, listOf(session))
        return loadRawCollections().firstOrNull { it.id == collectionId }?.toSavedCollectionItem()
    }

    override suspend fun renameCollection(
        collectionId: Long,
        newTitle: String,
    ) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        val collection = loadRawCollections().firstOrNull { it.id == collectionId } ?: return
        tabCollectionStorage.renameCollection(collection, cleaned)
    }

    override suspend fun removeTabFromCollection(
        collectionId: Long,
        tabId: Long,
    ) {
        val collection = loadRawCollections().firstOrNull { it.id == collectionId } ?: return
        val tab = collection.tabs.firstOrNull { it.id == tabId } ?: return
        if (collection.tabs.size <= 1) {
            tabCollectionStorage.removeCollection(collection)
        } else {
            tabCollectionStorage.removeTabFromCollection(collection, tab)
        }
    }

    override suspend fun deleteCollection(collectionId: Long) {
        val collection = loadRawCollections().firstOrNull { it.id == collectionId } ?: return
        tabCollectionStorage.removeCollection(collection)
    }

    override suspend fun openTab(
        tab: SavedCollectionTab,
        private: Boolean,
    ) {
        fenixBrowserUseCases.loadUrlOrSearch(
            searchTermOrURL = tab.url,
            newTab = openBookmarksInNewTab,
            private = private,
        )
    }

    override suspend fun openAllTabs(
        collectionId: Long,
        private: Boolean,
    ) {
        val collection = loadRawCollections().firstOrNull { it.id == collectionId } ?: return
        collection.tabs.forEach { tab ->
            addNewTabUseCase(url = tab.url, private = private)
        }
    }

    private suspend fun loadRawCollections(): List<TabCollection> =
        runCatching { tabCollectionStorage.getCollectionsList() }.getOrDefault(emptyList())

    private fun TabCollection.toSavedCollectionItem(): SavedCollectionItem =
        SavedCollectionItem(
            id = id,
            title = title,
            tabs =
                tabs.map { tab ->
                    SavedCollectionTab(
                        id = tab.id,
                        title = tab.title.ifBlank { tab.url },
                        url = tab.url,
                    )
                },
        )
}
