/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.bookmarks

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap

private const val BOOKMARK_TAGS_PREFS_NAME = "canover_bookmark_tags"
private const val MAX_BOOKMARK_TAG_LENGTH = 32

/** Summary of a tag and how many saved bookmarks use it. */
data class TagSummary(
    val name: String,
    val count: Int,
)

/** Persistence interface for user-defined bookmark tags keyed by bookmark URL. */
interface BookmarkTagsStorage {
    /** Returns normalized tags assigned to [url] in insertion order. */
    fun getTagsForUrl(url: String): List<String>

    /** Replaces all tags for [url] with normalized, deduplicated [tags]. */
    fun setTagsForUrl(url: String, tags: List<String>)

    /** Moves tags from [oldUrl] to [newUrl] when a bookmark URL changes. */
    fun migrateUrlTags(oldUrl: String, newUrl: String)

    /** Removes all tags associated with [url]. */
    fun removeTagsForUrl(url: String)

    /** Returns all distinct tags ordered alphabetically (case-insensitive). */
    fun getAllTags(): List<String>

    /** Returns tag summaries counted over [knownUrls] (or all tagged URLs if null). */
    fun getTagSummaries(knownUrls: Set<String>? = null): List<TagSummary>

    /** Returns normalized URL keys tagged with [tag] (case-insensitive match). */
    fun getUrlsWithTag(tag: String): Set<String>

    /** Returns URL keys that have any tag matching [query] (case-insensitive substring match). */
    fun getUrlsMatchingTagQuery(query: String): Set<String>
}

/** Normalizes a single bookmark tag input or returns null if blank after normalization. */
internal fun normalizeBookmarkTag(raw: String): String? {
    val cleaned =
        raw.trim()
            .trimStart('#')
            .replace(Regex("\\s+"), " ")
            .take(MAX_BOOKMARK_TAG_LENGTH)
            .trim()
    return cleaned.takeIf { it.isNotEmpty() }
}

/** Splits comma- or newline-delimited input into deduplicated normalized tags. */
internal fun parseBookmarkTagInput(rawInput: String): List<String> =
    deduplicateBookmarkTags(
        rawInput.split(',', '\n').mapNotNull(::normalizeBookmarkTag),
    )

/** Deduplicates tags case-insensitively while preserving the first seen display casing and order. */
internal fun deduplicateBookmarkTags(tags: List<String>): List<String> {
    val byLowercase = linkedMapOf<String, String>()
    for (raw in tags) {
        val normalized = normalizeBookmarkTag(raw) ?: continue
        val key = normalized.lowercase()
        if (!byLowercase.containsKey(key)) {
            byLowercase[key] = normalized
        }
    }
    return byLowercase.values.toList()
}

/** Merges committed tags with any pending text currently typed into the tag input field. */
internal fun mergeBookmarkTags(
    committedTags: List<String>,
    pendingInput: String,
): List<String> = deduplicateBookmarkTags(committedTags + parseBookmarkTagInput(pendingInput))

internal fun normalizeBookmarkTagUrlKey(url: String): String = url.trim()

/** Shared base implementation over an abstract URL -> tag list map. */
abstract class BaseBookmarkTagsStorage : BookmarkTagsStorage {

    protected abstract fun readAllMap(): Map<String, List<String>>

    protected abstract fun writeTagsForNormalizedUrl(normalizedUrl: String, tags: List<String>)

    override fun getTagsForUrl(url: String): List<String> {
        val key = normalizeBookmarkTagUrlKey(url)
        if (key.isEmpty()) return emptyList()
        return readAllMap()[key].orEmpty()
    }

    override fun setTagsForUrl(url: String, tags: List<String>) {
        val key = normalizeBookmarkTagUrlKey(url)
        if (key.isEmpty()) return
        writeTagsForNormalizedUrl(key, deduplicateBookmarkTags(tags))
    }

    override fun migrateUrlTags(oldUrl: String, newUrl: String) {
        val oldKey = normalizeBookmarkTagUrlKey(oldUrl)
        val newKey = normalizeBookmarkTagUrlKey(newUrl)
        if (oldKey.isEmpty() || newKey.isEmpty() || oldKey == newKey) return
        val existingOld = getTagsForUrl(oldKey)
        if (existingOld.isNotEmpty()) {
            val merged = deduplicateBookmarkTags(getTagsForUrl(newKey) + existingOld)
            writeTagsForNormalizedUrl(newKey, merged)
            writeTagsForNormalizedUrl(oldKey, emptyList())
        }
    }

    override fun removeTagsForUrl(url: String) {
        val key = normalizeBookmarkTagUrlKey(url)
        if (key.isEmpty()) return
        writeTagsForNormalizedUrl(key, emptyList())
    }

    override fun getAllTags(): List<String> {
        val displayByLowercase = linkedMapOf<String, String>()
        for (tags in readAllMap().values) {
            for (tag in tags) {
                val key = tag.lowercase()
                if (!displayByLowercase.containsKey(key)) {
                    displayByLowercase[key] = tag
                }
            }
        }
        return displayByLowercase.values.sortedBy { it.lowercase() }
    }

    override fun getTagSummaries(knownUrls: Set<String>?): List<TagSummary> {
        val normalizedKnown = knownUrls?.mapTo(hashSetOf(), ::normalizeBookmarkTagUrlKey)
        val displayByLowercase = linkedMapOf<String, String>()
        val countsByLowercase = linkedMapOf<String, Int>()
        for ((urlKey, tags) in readAllMap()) {
            if (normalizedKnown != null && urlKey !in normalizedKnown) continue
            for (tag in tags) {
                val lower = tag.lowercase()
                if (!displayByLowercase.containsKey(lower)) {
                    displayByLowercase[lower] = tag
                }
                countsByLowercase[lower] = (countsByLowercase[lower] ?: 0) + 1
            }
        }
        return displayByLowercase.entries
            .map { (lower, display) ->
                TagSummary(
                    name = display,
                    count = countsByLowercase[lower] ?: 0,
                )
            }
            .sortedWith(compareByDescending<TagSummary> { it.count }.thenBy { it.name.lowercase() })
    }

    override fun getUrlsWithTag(tag: String): Set<String> {
        val target = normalizeBookmarkTag(tag)?.lowercase() ?: return emptySet()
        return readAllMap()
            .filterValues { tags -> tags.any { it.equals(target, ignoreCase = true) } }
            .keys
    }

    override fun getUrlsMatchingTagQuery(query: String): Set<String> {
        val cleanedQuery = query.trim().trimStart('#').lowercase()
        if (cleanedQuery.isEmpty()) return emptySet()
        return readAllMap()
            .filterValues { tags -> tags.any { it.lowercase().contains(cleanedQuery) } }
            .keys
    }
}

/** Thread-safe in-memory implementation used by tests and previews. */
class InMemoryBookmarkTagsStorage(
    initial: Map<String, List<String>> = emptyMap(),
) : BaseBookmarkTagsStorage() {
    private val map = ConcurrentHashMap<String, List<String>>().apply {
        initial.forEach { (url, tags) ->
            val key = normalizeBookmarkTagUrlKey(url)
            val cleaned = deduplicateBookmarkTags(tags)
            if (key.isNotEmpty() && cleaned.isNotEmpty()) {
                put(key, cleaned)
            }
        }
    }

    override fun readAllMap(): Map<String, List<String>> = map.toMap()

    override fun writeTagsForNormalizedUrl(normalizedUrl: String, tags: List<String>) {
        if (tags.isEmpty()) {
            map.remove(normalizedUrl)
        } else {
            map[normalizedUrl] = tags
        }
    }
}

/** [SharedPreferences]-backed implementation storing JSON arrays of tags per URL key. */
class SharedPreferencesBookmarkTagsStorage(
    context: Context,
) : BaseBookmarkTagsStorage() {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(BOOKMARK_TAGS_PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    override fun readAllMap(): Map<String, List<String>> {
        val result = linkedMapOf<String, List<String>>()
        for ((urlKey, rawValue) in prefs.all) {
            val jsonString = rawValue as? String ?: continue
            val tags = decodeTagArray(jsonString)
            if (urlKey.isNotEmpty() && tags.isNotEmpty()) {
                result[urlKey] = tags
            }
        }
        return result
    }

    @Synchronized
    override fun writeTagsForNormalizedUrl(normalizedUrl: String, tags: List<String>) {
        prefs.edit {
            if (tags.isEmpty()) {
                remove(normalizedUrl)
            } else {
                val jsonArray = JSONArray()
                tags.forEach { jsonArray.put(it) }
                putString(normalizedUrl, jsonArray.toString())
            }
        }
    }

    private fun decodeTagArray(raw: String): List<String> =
        runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    normalizeBookmarkTag(array.optString(i))?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
}
