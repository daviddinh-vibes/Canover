/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mozilla.appservices.places.BookmarkRoot
import mozilla.components.concept.storage.BookmarkNode
import mozilla.components.concept.storage.BookmarkNodeType
import mozilla.components.concept.storage.BookmarksStorage
import mozilla.components.concept.storage.HistoryStorage

/** Lightweight UI projection for a bookmark entry in the Flex Bookmarks library panel. */
data class FlexBookmarkItem(
    val guid: String,
    val title: String,
    val url: String,
)

/** Lightweight UI projection for a history visit in the Flex History library panel. */
data class FlexHistoryItem(
    val url: String,
    val title: String,
    val visitTimeMillis: Long,
)

/**
 * Thin read-only adapters over Canover's existing [BookmarksStorage] and [HistoryStorage].
 * Reuses the flagship data sources directly with zero duplicate stores.
 */
object FlexLibraryLoader {
    private val BOOKMARK_ROOTS = listOf(
        BookmarkRoot.Mobile.id,
        BookmarkRoot.Toolbar.id,
        BookmarkRoot.Menu.id,
        BookmarkRoot.Unfiled.id,
    )

    suspend fun loadBookmarks(
        bookmarksStorage: BookmarksStorage,
        limit: Int = 200,
    ): List<FlexBookmarkItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<FlexBookmarkItem>()
        for (rootGuid in BOOKMARK_ROOTS) {
            val tree = bookmarksStorage.getTree(rootGuid, recursive = true).getOrNull() ?: continue
            collectBookmarkItems(tree, result, limit)
            if (result.size >= limit) break
        }
        result.distinctBy { it.guid }
    }

    private fun collectBookmarkItems(
        node: BookmarkNode,
        out: MutableList<FlexBookmarkItem>,
        limit: Int,
    ) {
        if (out.size >= limit) return
        if (node.type == BookmarkNodeType.ITEM && !node.url.isNullOrBlank()) {
            out.add(
                FlexBookmarkItem(
                    guid = node.guid,
                    title = node.title.orEmpty().ifBlank { node.url.orEmpty() },
                    url = node.url.orEmpty(),
                ),
            )
        }
        node.children.orEmpty().forEach { child ->
            collectBookmarkItems(child, out, limit)
        }
    }

    suspend fun loadHistory(
        historyStorage: HistoryStorage,
        limit: Int = 100,
    ): List<FlexHistoryItem> = withContext(Dispatchers.IO) {
        historyStorage
            .getDetailedVisits(start = 0L, end = Long.MAX_VALUE)
            .sortedByDescending { it.visitTime }
            .filter { it.url.isNotBlank() }
            .distinctBy { it.url }
            .take(limit)
            .map { visit ->
                FlexHistoryItem(
                    url = visit.url,
                    title = visit.title.orEmpty().ifBlank { visit.url },
                    visitTimeMillis = visit.visitTime,
                )
            }
    }
}
