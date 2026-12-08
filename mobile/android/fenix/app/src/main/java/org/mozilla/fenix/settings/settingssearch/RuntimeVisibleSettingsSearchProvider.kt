/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.settingssearch

import android.content.Context
import org.mozilla.fenix.R

/** Adds XML rows whose visibility is enabled dynamically after the XML search index is built. */
object RuntimeVisibleSettingsSearchProvider : SettingsSearchProvider {
    override fun getSearchItems(context: Context): List<SettingsSearchItem> =
        listOf(
            item(context, R.string.pref_key_doh_settings, R.string.preference_doh_title, PreferenceFileInformation.GeneralPreferences),
            item(context, R.string.pref_key_translation, R.string.preferences_translations, PreferenceFileInformation.GeneralPreferences),
            item(context, R.string.pref_key_email_masks, R.string.preferences_email_masks, PreferenceFileInformation.GeneralPreferences),
            item(
                context,
                R.string.pref_key_app_lock_edit_security_questions,
                R.string.preferences_app_lock_edit_security_questions,
                PreferenceFileInformation.ExtraSettingsPreferences,
            ),
            item(
                context,
                R.string.pref_key_homepage_search_location_header,
                R.string.preferences_homepage_search_location,
                PreferenceFileInformation.CustomizationPreferences,
            ),
        )

    private fun item(
        context: Context,
        keyResource: Int,
        titleResource: Int,
        fileInformation: PreferenceFileInformation,
    ) = SettingsSearchItem(
        preferenceKey = context.getString(keyResource),
        title = context.getString(titleResource),
        summary = "",
        categoryHeader = context.getString(fileInformation.categoryHeaderResourceId),
        preferenceFileInformation = fileInformation,
    )
}
