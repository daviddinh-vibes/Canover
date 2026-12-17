/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.backup

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.getPreferenceKey

/**
 * Explicit allowlist of portable Canover preferences safe to include in local backups.
 *
 * Security-sensitive, device-bound, and secret keys (such as App Lock PIN hashes, security questions,
 * debug switches, or internal migration counters) are intentionally excluded.
 */
internal object BackupPreferenceAllowlist {

    private val BOOLEAN_KEY_RESOURCES = listOf(
        // Appearance & themes
        R.string.pref_key_light_theme,
        R.string.pref_key_dark_theme,
        R.string.pref_key_oled_theme,
        R.string.pref_key_follow_device_theme,
        R.string.pref_key_auto_battery_theme,
        R.string.pref_key_sepia_theme,
        R.string.pref_key_sepia_darker_theme,
        R.string.pref_key_aqua_theme,
        R.string.pref_key_aqua_dark_theme,
        R.string.pref_key_midnight_theme,
        R.string.pref_key_velvet_theme,
        R.string.pref_key_astro_stardust_theme,
        R.string.pref_key_moss_theme,
        R.string.pref_key_silver_purple_theme,
        // Toolbars & navigation
        R.string.pref_key_toolbar_top,
        R.string.pref_key_toolbar_bottom,
        R.string.pref_key_toolbar_expanded,
        R.string.pref_key_tab_bar_bottom,
        R.string.pref_key_tab_strip_show,
        R.string.pref_key_dynamic_toolbar,
        R.string.pref_key_swipe_toolbar_switch_tabs,
        R.string.pref_key_swipe_toolbar_show_tabs,
        R.string.pref_key_website_pull_to_refresh,
        // Homepage & browsing
        R.string.pref_key_show_top_sites,
        R.string.pref_key_customization_bookmarks,
        R.string.pref_key_recent_tabs,
        // Privacy & protection
        R.string.pref_key_save_browsing_history,
        R.string.pref_key_https_only,
        R.string.pref_key_https_only_in_all_tabs,
        R.string.pref_key_https_only_in_private_tabs,
        R.string.pref_key_tracking_protection,
        // Sound & motion
        R.string.pref_key_pin_key_sounds,
        R.string.pref_key_canover_reduce_motion,
        R.string.pref_key_fab_bolt,
    )

    private val STRING_KEY_RESOURCES = listOf(
        R.string.pref_key_accent_color,
        R.string.pref_key_history_retention_days,
        R.string.pref_key_tab_strip_location,
        R.string.pref_key_open_links_in_apps,
        R.string.pref_key_open_links_in_apps_exceptions,
    )

    /** Reads present allowlisted boolean and string preferences from [preferences]. */
    fun exportFrom(
        context: Context,
        preferences: SharedPreferences,
    ): BackupPreferences {
        val all = preferences.all
        val booleans = buildMap {
            for (resId in BOOLEAN_KEY_RESOURCES) {
                val key = context.getPreferenceKey(resId)
                val value = all[key] as? Boolean ?: continue
                put(key, value)
            }
        }
        val strings = buildMap {
            for (resId in STRING_KEY_RESOURCES) {
                val key = context.getPreferenceKey(resId)
                val value = all[key] as? String ?: continue
                put(key, value)
            }
        }
        return BackupPreferences(booleans = booleans, strings = strings)
    }

    /**
     * Restores only keys present in the local allowlist, removing cleared allowlisted entries first
     * so restored theme/layout flags replace current settings without retaining conflicting toggles.
     */
    fun restoreInto(
        context: Context,
        preferences: SharedPreferences,
        backup: BackupPreferences,
    ): Int {
        val allowedBooleans = BOOLEAN_KEY_RESOURCES.mapTo(hashSetOf(), context::getPreferenceKey)
        val allowedStrings = STRING_KEY_RESOURCES.mapTo(hashSetOf(), context::getPreferenceKey)

        var restoredCount = 0
        preferences.edit(commit = true) {
            allowedBooleans.forEach { remove(it) }
            allowedStrings.forEach { remove(it) }

            backup.booleans.forEach { (key, value) ->
                if (key in allowedBooleans) {
                    putBoolean(key, value)
                    restoredCount++
                }
            }
            backup.strings.forEach { (key, value) ->
                if (key in allowedStrings) {
                    putString(key, value)
                    restoredCount++
                }
            }
        }
        return restoredCount
    }
}
