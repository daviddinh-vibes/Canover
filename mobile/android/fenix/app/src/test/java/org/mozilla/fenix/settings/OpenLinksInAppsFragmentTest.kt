/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.ComponentName
import android.content.Intent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.google.android.material.R as materialR
import io.mockk.every
import io.mockk.mockk
import mozilla.components.concept.engine.EngineSession
import mozilla.components.concept.engine.request.RequestInterceptor
import mozilla.components.feature.app.links.AppLinkRedirect
import mozilla.components.feature.app.links.AppLinksInterceptor
import mozilla.components.feature.app.links.AppLinksUseCases
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.utils.Settings
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OpenLinksInAppsFragmentTest {

    private lateinit var settings: Settings
    private lateinit var fragment: OpenLinksInAppsFragment

    @Before
    fun setUp() {
        settings = Settings(testContext)
        settings.preferences.edit { clear() }
        settings.lastKnownMode = BrowsingMode.Normal
        every { testContext.components.settings } returns settings

        val activity = Robolectric.buildActivity(AppCompatActivity::class.java)
            .create()
            .start()
            .resume()
            .get()
        activity.setTheme(materialR.style.Theme_Material3_DayNight_NoActionBar)

        fragment = OpenLinksInAppsFragment()
        activity.supportFragmentManager
            .beginTransaction()
            .add(android.R.id.content, fragment, "OpenLinksInAppsFragmentTest")
            .commitNow()
        fragment.listView?.apply {
            measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.AT_MOST),
            )
            layout(0, 0, measuredWidth, measuredHeight)
        }
    }

    @After
    fun tearDown() {
        settings.preferences.edit { clear() }
    }

    @Test
    fun `open links in apps defaults to Never on a fresh install`() {
        val freshSettings = Settings(testContext)
        freshSettings.preferences.edit { clear() }

        assertEquals(
            testContext.getString(R.string.pref_key_open_links_in_apps_never),
            freshSettings.openLinksInExternalApp,
        )
        assertEquals("Never", freshSettings.getOpenLinksInAppsString())
        assertFalse(freshSettings.shouldOpenLinksInApp(isCustomTab = false))
        assertFalse(freshSettings.shouldOpenLinksInApp(isCustomTab = false, url = "https://www.youtube.com/watch?v=123"))

        val neverRadio = fragment.requirePreference<RadioButtonPreference>(R.string.pref_key_open_links_in_apps_never)
        assertTrue(neverRadio.isChecked)
    }

    @Test
    fun `adding editing and removing domain exceptions updates UI and Settings`() {
        val view = fragment.requireView()
        val domainInput = view.findViewById<EditText>(R.id.open_links_exception_domain_input)
        val modeAlways = view.findViewById<Button>(R.id.open_links_exception_mode_always)
        val modeAsk = view.findViewById<Button>(R.id.open_links_exception_mode_ask)
        val addButton = view.findViewById<Button>(R.id.open_links_exception_add_button)
        val errorView = view.findViewById<TextView>(R.id.open_links_exception_error)
        val emptyView = view.findViewById<TextView>(R.id.open_links_exceptions_empty_view)
        val listContainer = view.findViewById<LinearLayout>(R.id.open_links_exceptions_list_container)

        assertEquals(View.VISIBLE, emptyView.visibility)
        assertEquals(0, listContainer.childCount)
        assertTrue(modeAlways.isSelected)

        // Invalid domain shows inline error without adding a row.
        domainInput.setText("not a domain")
        addButton.performClick()
        assertEquals(View.VISIBLE, errorView.visibility)
        assertEquals(0, listContainer.childCount)

        // Adding a full URL normalizes to the bare domain and saves with the selected mode (Ask).
        modeAsk.performClick()
        assertTrue(modeAsk.isSelected)
        domainInput.setText("https://www.YouTube.com/watch?v=abc")
        addButton.performClick()

        assertEquals(View.GONE, errorView.visibility)
        assertEquals(View.GONE, emptyView.visibility)
        assertEquals("", domainInput.text.toString())
        assertEquals(1, listContainer.childCount)

        val row = listContainer.getChildAt(0)
        assertEquals("youtube.com", row.findViewById<TextView>(R.id.open_links_exception_row_domain).text.toString())
        assertEquals(
            fragment.getString(R.string.preferences_open_links_in_apps_ask),
            row.findViewById<TextView>(R.id.open_links_exception_row_summary).text.toString(),
        )
        assertTrue(settings.shouldOpenLinksInApp(isCustomTab = false, url = "https://m.youtube.com/watch?v=abc"))
        assertTrue(settings.shouldPromptOpenLinksInApp(url = "https://m.youtube.com/watch?v=abc"))
        assertFalse(settings.shouldOpenLinksInApp(isCustomTab = false, url = "https://reddit.com/r/all"))

        // Switching the row mode inline to Always updates the summary and bypasses the prompt.
        row.findViewById<Button>(R.id.open_links_exception_row_mode_always).performClick()
        val updatedRow = listContainer.getChildAt(0)
        assertEquals(
            fragment.getString(R.string.preferences_open_links_in_apps_always),
            updatedRow.findViewById<TextView>(R.id.open_links_exception_row_summary).text.toString(),
        )
        assertTrue(settings.shouldOpenLinksInApp(isCustomTab = false, url = "https://www.youtube.com/watch?v=abc"))
        assertFalse(settings.shouldPromptOpenLinksInApp(url = "https://www.youtube.com/watch?v=abc"))

        // Removing the exception restores the empty state and falls back to the global Never setting.
        updatedRow.findViewById<Button>(R.id.open_links_exception_row_remove_button).performClick()
        assertEquals(0, listContainer.childCount)
        assertEquals(View.VISIBLE, emptyView.visibility)
        assertFalse(settings.shouldOpenLinksInApp(isCustomTab = false, url = "https://www.youtube.com/watch?v=abc"))
    }

    @Test
    fun `AppLinksInterceptor honors global Never default and per-domain overrides`() {
        val alwaysKey = testContext.getString(R.string.pref_key_open_links_in_apps_always)
        val neverKey = testContext.getString(R.string.pref_key_open_links_in_apps_never)

        settings.openLinksInExternalApp = neverKey
        settings.setOpenLinksInAppsException("youtube.com", alwaysKey)
        settings.setOpenLinksInAppsException("music.youtube.com", neverKey)

        val engineSession = mockk<EngineSession>(relaxed = true)
        val mockUseCases = mockk<AppLinksUseCases>(relaxed = true)
        val mockGetRedirect = mockk<AppLinksUseCases.GetAppLinkRedirect>()
        every { mockUseCases.interceptedAppLinkRedirect } returns mockGetRedirect
        every { mockGetRedirect.invoke(any()) } answers {
            val url = firstArg<String>()
            val intent = Intent.parseUri(url, 0).apply {
                component = ComponentName("com.google.android.youtube", "com.google.android.youtube.WatchActivity")
            }
            AppLinkRedirect(
                appIntent = intent,
                appName = "TestApp",
                fallbackUrl = null,
                marketplaceIntent = null,
            )
        }

        val interceptor = AppLinksInterceptor(
            context = testContext,
            launchInApp = { url -> settings.shouldOpenLinksInApp(isCustomTab = false, url = url) },
            useCases = mockUseCases,
        )

        // Unlisted domain follows global Never -> not intercepted.
        val redditResponse = interceptor.onLoadRequest(
            engineSession = engineSession,
            uri = "https://www.reddit.com/r/android",
            lastUri = "https://www.google.com",
            hasUserGesture = true,
            isSameDomain = false,
            isRedirect = false,
            isDirectNavigation = false,
            isSubframeRequest = false,
        )
        assertNull(redditResponse)

        // Exception domain youtube.com (Always) -> intercepted into AppIntent.
        val youtubeResponse = interceptor.onLoadRequest(
            engineSession = engineSession,
            uri = "https://m.youtube.com/watch?v=123",
            lastUri = "https://www.google.com",
            hasUserGesture = true,
            isSameDomain = false,
            isRedirect = false,
            isDirectNavigation = false,
            isSubframeRequest = false,
        )
        assertTrue(youtubeResponse is RequestInterceptor.InterceptionResponse.AppIntent)

        // More specific subdomain music.youtube.com (Never) overrides parent youtube.com (Always) -> not intercepted.
        val musicYoutubeResponse = interceptor.onLoadRequest(
            engineSession = engineSession,
            uri = "https://music.youtube.com/watch?v=123",
            lastUri = "https://www.google.com",
            hasUserGesture = true,
            isSameDomain = false,
            isRedirect = false,
            isDirectNavigation = false,
            isSubframeRequest = false,
        )
        assertNull(musicYoutubeResponse)
    }
}
