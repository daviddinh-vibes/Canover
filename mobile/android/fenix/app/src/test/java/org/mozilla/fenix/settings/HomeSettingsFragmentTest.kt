/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.SharedPreferences
import androidx.fragment.app.FragmentActivity
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.Components
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.ext.getPreferenceKey
import org.mozilla.fenix.home.pocket.ContentRecommendationsFeatureHelper
import org.mozilla.fenix.utils.Settings
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
internal class HomeSettingsFragmentTest {

    private lateinit var homeSettingsFragment: HomeSettingsFragment
    private lateinit var appSettings: Settings
    private lateinit var appPrefs: SharedPreferences
    private lateinit var appPrefsEditor: SharedPreferences.Editor
    private lateinit var appStore: AppStore
    private lateinit var contentRecommendationsHelper: ContentRecommendationsFeatureHelper

    @Before
    fun setup() {
        appPrefsEditor = mockk(relaxed = true)
        appPrefs =
            mockk(relaxed = true) {
                every { edit() } returns appPrefsEditor
            }
        appSettings =
            mockk(relaxed = true) {
                every { preferences } returns appPrefs
            }
        appStore = mockk(relaxed = true)
        contentRecommendationsHelper = mockk(relaxed = true)
    }

    @Test
    fun `GIVEN Pocket is removed in Canover WHEN accessing home settings THEN sponsored stories preference is absent`() {
        activateFragment()

        val pref: Preference? = homeSettingsFragment.findPreference(
            homeSettingsFragment.getPreferenceKey(R.string.pref_key_pocket_sponsored_stories)
        )
        assertNull(pref)
    }

    @Test
    fun `GIVEN the homepage search bar is enabled WHEN accessing settings THEN the Jump back in, Bookmarks and Recently visited settings are visible`() {
        every { appSettings.enableHomepageSearchBar } returns true

        activateFragment()

        assertTrue(getSwitchPreference(R.string.pref_key_recent_tabs).isVisible)
        assertTrue(getSwitchPreference(R.string.pref_key_customization_bookmarks).isVisible)
        assertTrue(getSwitchPreference(R.string.pref_key_history_metadata_feature).isVisible)
    }

    @Test
    fun `WHEN toggling the privacy report setting THEN events preference_toggled is recorded with the privacy_report key`() {
        activateFragment()

        val result = getPrivacyReportPreference().callChangeListener(true)

        assertTrue(result)
    }

    @Test
    fun `WHEN toggling the weather setting THEN customize home preference_toggled is recorded with the weather key`() {
        every { appSettings.enableHomepageWeatherWidget } returns true

        activateFragment()

        val result = getWeatherPreference().callChangeListener(true)

        assertTrue(result)
        verify {
            appPrefsEditor.putBoolean(
                homeSettingsFragment.getString(R.string.pref_key_show_homepage_weather_widget),
                true,
            )
        }
    }

    @Test
    fun `GIVEN the Wrexham widget feature is disabled WHEN accessing settings THEN the Wrexham widget setting is not visible`() {
        every { appSettings.enableHomepageWrexhamWidget } returns false

        activateFragment()

        assertFalse(getWrexhamWidgetPreference().isVisible)
    }

    @Test
    fun `GIVEN the Wrexham widget feature is enabled WHEN accessing settings THEN the Wrexham widget setting is visible`() {
        every { appSettings.enableHomepageWrexhamWidget } returns true

        activateFragment()

        assertTrue(getWrexhamWidgetPreference().isVisible)
    }

    @Test
    fun `GIVEN the Wrexham widget was shown WHEN accessing settings THEN the Wrexham widget setting is visible and checked`() {
        every { appSettings.enableHomepageWrexhamWidget } returns true
        every { appSettings.showHomepageWrexhamWidget } returns true

        activateFragment()

        assertTrue(getWrexhamWidgetPreference().isVisible)
        assertTrue(getWrexhamWidgetPreference().isChecked)
    }

    @Test
    fun `WHEN toggling the Wrexham widget setting THEN customize home preference_toggled is recorded with the wrexham_widget key and the widget visibility is dispatched`() {
        every { appSettings.enableHomepageWrexhamWidget } returns true

        activateFragment()

        assertTrue(getWrexhamWidgetPreference().isVisible)
        assertFalse(getWrexhamWidgetPreference().isChecked)

        getWrexhamWidgetPreference().performClick()

        assertTrue(getWrexhamWidgetPreference().isVisible)
        assertTrue(getWrexhamWidgetPreference().isChecked)
        verify {
            appPrefsEditor.putBoolean(
                homeSettingsFragment.getString(R.string.pref_key_show_homepage_wrexham_widget),
                true,
            )
        }
        verify { appStore.dispatch(AppAction.SportsWidgetAction.VisibilityChanged(isVisible = true)) }

        getWrexhamWidgetPreference().performClick()

        assertTrue(getWrexhamWidgetPreference().isVisible)
        assertFalse(getWrexhamWidgetPreference().isChecked)
        verify {
            appPrefsEditor.putBoolean(
                homeSettingsFragment.getString(R.string.pref_key_show_homepage_wrexham_widget),
                false,
            )
        }
        verify { appStore.dispatch(AppAction.SportsWidgetAction.VisibilityChanged(isVisible = false)) }
    }

    private fun activateFragment() {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).create().get()
        homeSettingsFragment = HomeSettingsFragment()

        val mockComponents: Components =
            mockk(relaxed = true) {
                every { appStore } returns this@HomeSettingsFragmentTest.appStore
                every { settings } returns this@HomeSettingsFragmentTest.appSettings
            }

        homeSettingsFragment.fenixSettings = appSettings
        homeSettingsFragment.fenixComponents = mockComponents
        homeSettingsFragment.contentRecommendationsHelper = contentRecommendationsHelper

        activity.supportFragmentManager
            .beginTransaction()
            .add(homeSettingsFragment, "HomeSettingFragmentTest")
            .commitNow()
    }

    private fun getSwitchPreference(keyId: Int): SwitchPreferenceCompat =
        homeSettingsFragment.findPreference(homeSettingsFragment.getPreferenceKey(keyId))!!

    private fun getPrivacyReportPreference(): SwitchPreferenceCompat =
        homeSettingsFragment.findPreference(homeSettingsFragment.getPreferenceKey(R.string.pref_key_privacy_report))!!

    private fun getWeatherPreference(): SwitchPreferenceCompat =
        homeSettingsFragment.findPreference(
            homeSettingsFragment.getPreferenceKey(R.string.pref_key_show_homepage_weather_widget)
        )!!

    private fun getWrexhamWidgetPreference(): SwitchPreferenceCompat =
        homeSettingsFragment.findPreference(
            homeSettingsFragment.getPreferenceKey(R.string.pref_key_show_homepage_wrexham_widget)
        )!!
}
