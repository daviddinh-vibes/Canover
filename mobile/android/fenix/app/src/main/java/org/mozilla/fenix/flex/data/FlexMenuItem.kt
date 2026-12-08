/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Built-in and user-added button types that can appear in the Canover Flex `|||` main menu.
 */
@Serializable
enum class FlexMenuItemType {
    SPLIT_PANE,
    SWAP_PANES,
    COMMAND_PALETTE,
    CHANGE_WORKSPACES,
    KUSTOM_THEMES,
    USERSCRIPTS,
    NEW_TAB,
    CLOSE_TAB,
    DEVTOOLS,
    CTRL_CONTROLS,
    BOOKMARKS,
    HISTORY,
    WORKSPACES,
    EXTENSIONS,
    ADDRESS_BAR,
    NEW_WORKSPACE,
    WEBSITE,
}

/**
 * A single customizable button entry inside the Canover Flex `|||` main menu.
 */
@Serializable
data class FlexMenuItem(
    val id: String,
    val type: FlexMenuItemType,
    val label: String = "",
    val target: String = "",
)

/**
 * Pure, immutable state & serializer for the customizable `|||` main menu buttons.
 */
object FlexMenuConfig {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val defaultItems: List<FlexMenuItem> = listOf(
        builtInItem(FlexMenuItemType.CHANGE_WORKSPACES),
        builtInItem(FlexMenuItemType.SPLIT_PANE),
        builtInItem(FlexMenuItemType.SWAP_PANES),
        builtInItem(FlexMenuItemType.COMMAND_PALETTE),
        builtInItem(FlexMenuItemType.KUSTOM_THEMES),
        builtInItem(FlexMenuItemType.USERSCRIPTS),
    )

    val allBuiltInTypes: List<FlexMenuItemType> = listOf(
        FlexMenuItemType.CHANGE_WORKSPACES,
        FlexMenuItemType.SPLIT_PANE,
        FlexMenuItemType.SWAP_PANES,
        FlexMenuItemType.COMMAND_PALETTE,
        FlexMenuItemType.KUSTOM_THEMES,
        FlexMenuItemType.USERSCRIPTS,
        FlexMenuItemType.NEW_TAB,
        FlexMenuItemType.CLOSE_TAB,
        FlexMenuItemType.DEVTOOLS,
        FlexMenuItemType.CTRL_CONTROLS,
        FlexMenuItemType.BOOKMARKS,
        FlexMenuItemType.HISTORY,
        FlexMenuItemType.WORKSPACES,
        FlexMenuItemType.EXTENSIONS,
        FlexMenuItemType.ADDRESS_BAR,
        FlexMenuItemType.NEW_WORKSPACE,
    )

    fun defaultLabel(type: FlexMenuItemType): String = when (type) {
        FlexMenuItemType.CHANGE_WORKSPACES -> "Change workspaces"
        FlexMenuItemType.SPLIT_PANE -> "Split pane (up to 3)"
        FlexMenuItemType.SWAP_PANES -> "Swap panes"
        FlexMenuItemType.COMMAND_PALETTE -> "Command palette (Ctrl+K)"
        FlexMenuItemType.KUSTOM_THEMES -> "Kustom themes"
        FlexMenuItemType.USERSCRIPTS -> "Userscripts"
        FlexMenuItemType.NEW_TAB -> "New tab"
        FlexMenuItemType.CLOSE_TAB -> "Close current tab"
        FlexMenuItemType.DEVTOOLS -> "Web DevTools (Konsole)"
        FlexMenuItemType.CTRL_CONTROLS -> "Desktop controls (Ctrl)"
        FlexMenuItemType.BOOKMARKS -> "Bookmarks"
        FlexMenuItemType.HISTORY -> "History"
        FlexMenuItemType.WORKSPACES -> "Workspaces"
        FlexMenuItemType.EXTENSIONS -> "Extensions"
        FlexMenuItemType.ADDRESS_BAR -> "Show address bar"
        FlexMenuItemType.NEW_WORKSPACE -> "Create workspace"
        FlexMenuItemType.WEBSITE -> "Website"
    }

    fun builtInItem(type: FlexMenuItemType): FlexMenuItem {
        require(type != FlexMenuItemType.WEBSITE) {
            "Use websiteItem() for custom website menu buttons"
        }
        return FlexMenuItem(
            id = "menu:${type.name.lowercase()}",
            type = type,
            label = defaultLabel(type),
        )
    }

    fun websiteItem(label: String, url: String, idSuffix: String = url.trim().hashCode().toString()): FlexMenuItem {
        val cleanUrl = url.trim().let { raw ->
            if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                raw
            } else {
                "https://$raw"
            }
        }
        val cleanLabel = label.trim().ifEmpty {
            cleanUrl.removePrefix("https://").removePrefix("http://").substringBefore('/')
        }
        return FlexMenuItem(
            id = "menu_website:$idSuffix",
            type = FlexMenuItemType.WEBSITE,
            label = cleanLabel,
            target = cleanUrl,
        )
    }

    fun addItem(items: List<FlexMenuItem>, item: FlexMenuItem): List<FlexMenuItem> {
        if (items.any { it.id == item.id }) return items
        return items + item
    }

    fun removeItem(items: List<FlexMenuItem>, itemId: String): List<FlexMenuItem> =
        items.filterNot { it.id == itemId }

    fun encode(items: List<FlexMenuItem>): String = json.encodeToString(items)

    fun decode(raw: String?): List<FlexMenuItem> {
        if (raw == null) return defaultItems
        return runCatching {
            json.decodeFromString<List<FlexMenuItem>>(raw).distinctBy { it.id }
        }.getOrDefault(defaultItems)
    }
}
