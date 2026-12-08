/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Built-in and user-added items that can appear in the customizable Canover Flex sidebar rail.
 *
 * Note: The bottom hamburger menu (`☰`) is intentionally excluded from this enum because it is
 * permanently pinned at the bottom of the rail and cannot be removed or reordered.
 */
@Serializable
enum class FlexSidebarItemType {
    RELOAD,
    BACK_FORWARD,
    DEVTOOLS,
    CTRL,
    WEB_APP,
    HISTORY,
    WORKSPACES,
    BOOKMARKS,
    SETTINGS,
    EXTENSIONS,
    SECURITY_LOCK,
    WEBSITE,
    EXTENSION,
}

/**
 * A single customizable entry in the Flex sidebar rail.
 */
@Serializable
data class FlexSidebarItem(
    val id: String,
    val type: FlexSidebarItemType,
    val label: String = "",
    val target: String = "",
)

/**
 * Pure, immutable state & serializer for the customizable Flex sidebar rail.
 */
object FlexSidebarConfig {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Default rail order matching the Flex desktop design direction:
     * Reload, Back/Forward, DevTools, History, Workspaces, Settings, Extensions, HTTPS/HTTP lock.
     * (Hamburger menu `☰` is always rendered separately at the bottom.)
     */
    val defaultItems: List<FlexSidebarItem> = listOf(
        FlexSidebarItem(id = "builtin:reload", type = FlexSidebarItemType.RELOAD),
        FlexSidebarItem(id = "builtin:back_forward", type = FlexSidebarItemType.BACK_FORWARD),
        FlexSidebarItem(id = "builtin:devtools", type = FlexSidebarItemType.DEVTOOLS),
        FlexSidebarItem(id = "builtin:ctrl", type = FlexSidebarItemType.CTRL),
        FlexSidebarItem(id = "builtin:web_app", type = FlexSidebarItemType.WEB_APP),
        FlexSidebarItem(id = "builtin:history", type = FlexSidebarItemType.HISTORY),
        FlexSidebarItem(id = "builtin:workspaces", type = FlexSidebarItemType.WORKSPACES),
        FlexSidebarItem(id = "builtin:settings", type = FlexSidebarItemType.SETTINGS),
        FlexSidebarItem(id = "builtin:extensions", type = FlexSidebarItemType.EXTENSIONS),
        FlexSidebarItem(id = "builtin:security_lock", type = FlexSidebarItemType.SECURITY_LOCK),
    )

    val allBuiltInTypes: List<FlexSidebarItemType> = listOf(
        FlexSidebarItemType.RELOAD,
        FlexSidebarItemType.BACK_FORWARD,
        FlexSidebarItemType.DEVTOOLS,
        FlexSidebarItemType.CTRL,
        FlexSidebarItemType.WEB_APP,
        FlexSidebarItemType.HISTORY,
        FlexSidebarItemType.WORKSPACES,
        FlexSidebarItemType.BOOKMARKS,
        FlexSidebarItemType.SETTINGS,
        FlexSidebarItemType.EXTENSIONS,
        FlexSidebarItemType.SECURITY_LOCK,
    )

    fun builtInItem(type: FlexSidebarItemType): FlexSidebarItem {
        require(type != FlexSidebarItemType.WEBSITE && type != FlexSidebarItemType.EXTENSION) {
            "Use websiteItem() or extensionItem() for custom shortcuts"
        }
        return FlexSidebarItem(id = "builtin:${type.name.lowercase()}", type = type)
    }

    fun websiteItem(label: String, url: String, idSuffix: String = url.hashCode().toString()): FlexSidebarItem {
        val cleanUrl = url.trim().let { raw ->
            if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
        }
        val cleanLabel = label.trim().ifEmpty { cleanUrl.removePrefix("https://").removePrefix("http://") }
        return FlexSidebarItem(
            id = "website:$idSuffix",
            type = FlexSidebarItemType.WEBSITE,
            label = cleanLabel,
            target = cleanUrl,
        )
    }

    fun extensionItem(label: String, extensionId: String): FlexSidebarItem {
        val cleanId = extensionId.trim()
        val cleanLabel = label.trim().ifEmpty { cleanId }
        return FlexSidebarItem(
            id = "extension:$cleanId",
            type = FlexSidebarItemType.EXTENSION,
            label = cleanLabel,
            target = cleanId,
        )
    }

    fun reorder(items: List<FlexSidebarItem>, fromIndex: Int, toIndex: Int): List<FlexSidebarItem> {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return items
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun addItem(items: List<FlexSidebarItem>, item: FlexSidebarItem): List<FlexSidebarItem> {
        if (items.any { it.id == item.id }) return items
        return items + item
    }

    fun removeItem(items: List<FlexSidebarItem>, itemId: String): List<FlexSidebarItem> =
        items.filterNot { it.id == itemId }

    fun encode(items: List<FlexSidebarItem>): String = json.encodeToString(items)

    fun decode(raw: String?): List<FlexSidebarItem> {
        if (raw.isNullOrBlank()) return defaultItems
        return runCatching {
            val decoded = json.decodeFromString<List<FlexSidebarItem>>(raw)
            decoded.distinctBy { it.id }
        }.getOrDefault(defaultItems)
    }
}
