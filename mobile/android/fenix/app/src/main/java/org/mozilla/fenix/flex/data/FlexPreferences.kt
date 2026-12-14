/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Docked panel tabs available in FlexPanelHost. */
enum class FlexPanelType {
    TABS,
    WORKSPACES,
    BOOKMARKS,
    HISTORY,
    ;

    companion object {
        fun fromStorage(raw: String?): FlexPanelType = when (raw) {
            // Stored WORKSPACES used to hold both lists. Migrate it to the new TABS panel.
            "WORKSPACES" -> TABS
            else -> entries.firstOrNull { it.name == raw } ?: TABS
        }
    }
}

/** Where the Fast action button sits on screen. Middle is the demo default. */
enum class FlexFastActionSide {
    MIDDLE,
    LEFT,
    RIGHT,
    ;

    companion object {
        fun fromStorage(raw: String?): FlexFastActionSide =
            entries.firstOrNull { it.name == raw } ?: MIDDLE
    }
}

/** What a quick tap on the Fast action button does. Recent is the demo default. */
enum class FlexFastActionTap {
    RECENT,
    NEXT,
    ;

    companion object {
        fun fromStorage(raw: String?): FlexFastActionTap =
            entries.firstOrNull { it.name == raw } ?: RECENT
    }
}

/**
 * Persistent shell preferences for Canover Flex:
 * last workspace, open-last-workspace behavior, sidebar side (Left default / Right),
 * rail & panel dimensions, panel visibility, and customizable sidebar items.
 */
class FlexPreferences(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        // Opening the prefs file touches disk; on emulator/API levels where StrictMode flags that
        // intentional read, allow it so debug builds do not die when this runs during view creation.
        run {
            val oldPolicy = android.os.StrictMode.allowThreadDiskReads()
            try {
                context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            } finally {
                android.os.StrictMode.setThreadPolicy(oldPolicy)
            }
        },
    )

    var lastWorkspaceId: String?
        get() = prefs.getString(KEY_LAST_WORKSPACE_ID, null)
        set(value) = prefs.edit { putString(KEY_LAST_WORKSPACE_ID, value) }

    var openLastWorkspaceOnLaunch: Boolean
        get() = prefs.getBoolean(KEY_OPEN_LAST_WORKSPACE, true)
        set(value) = prefs.edit { putBoolean(KEY_OPEN_LAST_WORKSPACE, value) }

    var sidebarSide: FlexSidebarSide
        get() = FlexSidebarSide.fromStorage(prefs.getString(KEY_SIDEBAR_SIDE, FlexSidebarSide.LEFT.name))
        set(value) = prefs.edit { putString(KEY_SIDEBAR_SIDE, value.name) }

    var autoHideSidebar: Boolean
        get() = prefs.getBoolean(KEY_AUTO_HIDE_SIDEBAR, false)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_HIDE_SIDEBAR, value) }

    var bringBackVelvetTheme: Boolean
        get() = prefs.getBoolean(KEY_BRING_BACK_VELVET, false)
        set(value) = prefs.edit { putBoolean(KEY_BRING_BACK_VELVET, value) }

    var railWidthDp: Int
        get() = prefs.getInt(KEY_RAIL_WIDTH_DP, DEFAULT_RAIL_WIDTH_DP).coerceIn(MIN_RAIL_WIDTH_DP, MAX_RAIL_WIDTH_DP)
        set(value) = prefs.edit { putInt(KEY_RAIL_WIDTH_DP, value.coerceIn(MIN_RAIL_WIDTH_DP, MAX_RAIL_WIDTH_DP)) }

    var panelVisible: Boolean
        get() = prefs.getBoolean(KEY_PANEL_VISIBLE, false)
        set(value) = prefs.edit { putBoolean(KEY_PANEL_VISIBLE, value) }

    var panelWidthDp: Int
        get() = prefs.getInt(KEY_PANEL_WIDTH_DP, DEFAULT_PANEL_WIDTH_DP).coerceIn(MIN_PANEL_WIDTH_DP, MAX_PANEL_WIDTH_DP)
        set(value) = prefs.edit { putInt(KEY_PANEL_WIDTH_DP, value.coerceIn(MIN_PANEL_WIDTH_DP, MAX_PANEL_WIDTH_DP)) }

    var activePanel: FlexPanelType
        get() = FlexPanelType.fromStorage(prefs.getString(KEY_ACTIVE_PANEL, FlexPanelType.TABS.name))
        set(value) = prefs.edit { putString(KEY_ACTIVE_PANEL, value.name) }

    var sidebarItems: List<FlexSidebarItem>
        get() {
            val decoded = FlexSidebarConfig.decode(prefs.getString(KEY_SIDEBAR_ITEMS, null))
            if (!prefs.getBoolean(KEY_MIGRATED_CTRL_WEBAPP, false) && prefs.contains(KEY_SIDEBAR_ITEMS)) {
                var migrated = decoded
                if (migrated.none { it.type == FlexSidebarItemType.CTRL }) {
                    val insertIdx = (migrated.indexOfFirst { it.type == FlexSidebarItemType.DEVTOOLS } + 1)
                        .coerceIn(0, migrated.size)
                    migrated = migrated.toMutableList().apply {
                        add(insertIdx, FlexSidebarConfig.builtInItem(FlexSidebarItemType.CTRL))
                    }
                }
                if (migrated.none { it.type == FlexSidebarItemType.WEB_APP }) {
                    val insertIdx = (migrated.indexOfFirst { it.type == FlexSidebarItemType.CTRL } + 1)
                        .coerceIn(0, migrated.size)
                    migrated = migrated.toMutableList().apply {
                        add(insertIdx, FlexSidebarConfig.builtInItem(FlexSidebarItemType.WEB_APP))
                    }
                }
                prefs.edit {
                    putString(KEY_SIDEBAR_ITEMS, FlexSidebarConfig.encode(migrated))
                    putBoolean(KEY_MIGRATED_CTRL_WEBAPP, true)
                }
                return migrated
            }
            return decoded
        }
        set(value) = prefs.edit {
            putString(KEY_SIDEBAR_ITEMS, FlexSidebarConfig.encode(value))
            putBoolean(KEY_MIGRATED_CTRL_WEBAPP, true)
        }

    var fastActionEnabled: Boolean
        get() = prefs.getBoolean(KEY_FAST_ACTION_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_FAST_ACTION_ENABLED, value) }

    var fastActionSide: FlexFastActionSide
        get() = FlexFastActionSide.fromStorage(prefs.getString(KEY_FAST_ACTION_SIDE, FlexFastActionSide.MIDDLE.name))
        set(value) = prefs.edit { putString(KEY_FAST_ACTION_SIDE, value.name) }

    var fastActionBolt: Boolean
        get() = prefs.getBoolean(KEY_FAST_ACTION_BOLT, false)
        set(value) = prefs.edit { putBoolean(KEY_FAST_ACTION_BOLT, value) }

    var fastActionTap: FlexFastActionTap
        get() = FlexFastActionTap.fromStorage(prefs.getString(KEY_FAST_ACTION_TAP, FlexFastActionTap.RECENT.name))
        set(value) = prefs.edit { putString(KEY_FAST_ACTION_TAP, value.name) }

    var menuItems: List<FlexMenuItem>
        get() = FlexMenuConfig.decode(prefs.getString(KEY_MENU_ITEMS, null))
        set(value) = prefs.edit { putString(KEY_MENU_ITEMS, FlexMenuConfig.encode(value)) }

    var workspaceIcons: Map<String, String>
        get() {
            val raw = prefs.getString(KEY_WORKSPACE_ICONS, null) ?: return emptyMap()
            return runCatching { Json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
        }
        set(value) = prefs.edit { putString(KEY_WORKSPACE_ICONS, Json.encodeToString(value)) }

    fun getWorkspaceIcon(workspaceId: String): String? = workspaceIcons[workspaceId]

    fun setWorkspaceIcon(workspaceId: String, iconKey: String?) {
        val mutable = workspaceIcons.toMutableMap()
        if (iconKey.isNullOrBlank()) {
            mutable.remove(workspaceId)
        } else {
            mutable[workspaceId] = iconKey
        }
        workspaceIcons = mutable
    }

    companion object {
        const val PREFS_NAME = "canover_flex_prefs"
        const val DEFAULT_RAIL_WIDTH_DP = 60
        const val MIN_RAIL_WIDTH_DP = 52
        const val MAX_RAIL_WIDTH_DP = 88
        const val DEFAULT_PANEL_WIDTH_DP = 280
        const val MIN_PANEL_WIDTH_DP = 220
        const val MAX_PANEL_WIDTH_DP = 420

        private const val KEY_LAST_WORKSPACE_ID = "flex_last_workspace_id"
        private const val KEY_OPEN_LAST_WORKSPACE = "flex_open_last_workspace"
        private const val KEY_SIDEBAR_SIDE = "flex_sidebar_side"
        private const val KEY_AUTO_HIDE_SIDEBAR = "flex_auto_hide_sidebar"
        private const val KEY_BRING_BACK_VELVET = "flex_bring_back_velvet"
        private const val KEY_RAIL_WIDTH_DP = "flex_rail_width_dp"
        private const val KEY_PANEL_VISIBLE = "flex_panel_visible"
        private const val KEY_PANEL_WIDTH_DP = "flex_panel_width_dp"
        private const val KEY_ACTIVE_PANEL = "flex_active_panel"
        private const val KEY_SIDEBAR_ITEMS = "flex_sidebar_items"
        private const val KEY_MIGRATED_CTRL_WEBAPP = "flex_migrated_ctrl_webapp_v1"
        private const val KEY_MENU_ITEMS = "flex_menu_items"
        private const val KEY_WORKSPACE_ICONS = "flex_workspace_icons"
        private const val KEY_FAST_ACTION_ENABLED = "flex_fast_action_enabled"
        private const val KEY_FAST_ACTION_SIDE = "flex_fast_action_side"
        private const val KEY_FAST_ACTION_BOLT = "flex_fast_action_bolt"
        private const val KEY_FAST_ACTION_TAP = "flex_fast_action_tap"
    }
}
