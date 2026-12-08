/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.e2e

import android.view.View
import androidx.fragment.app.DialogFragment
import androidx.navigation.fragment.NavHostFragment
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.addons.AddonsManagementFragment
import org.mozilla.fenix.bookmarks.BookmarkFragment
import org.mozilla.fenix.browser.BrowserFragment
import org.mozilla.fenix.downloads.listscreen.DownloadFragment
import org.mozilla.fenix.home.HomeFragment
import org.mozilla.fenix.library.history.HistoryFragment
import org.mozilla.fenix.settings.AppPinSetupFragment
import org.mozilla.fenix.settings.CustomizationFragment
import org.mozilla.fenix.settings.ExtraSettingsFragment
import org.mozilla.fenix.settings.SettingsFragment
import org.mozilla.fenix.settings.about.AboutFragment

@RunWith(AndroidJUnit4::class)
class CanoverTabletContentWidthCallbacksTest {

    @Test
    fun `computeCenteredHorizontalPaddingPx centers only when container exceeds max width`() {
        assertEquals(0, CanoverTabletContentWidthCallbacks.computeCenteredHorizontalPaddingPx(1200, 1330))
        assertEquals(0, CanoverTabletContentWidthCallbacks.computeCenteredHorizontalPaddingPx(1330, 1330))
        assertEquals(0, CanoverTabletContentWidthCallbacks.computeCenteredHorizontalPaddingPx(0, 1330))
        assertEquals(295, CanoverTabletContentWidthCallbacks.computeCenteredHorizontalPaddingPx(1920, 1330))
    }

    @Test
    fun `applyCenteredTabletPadding preserves base padding without accumulating across resizes`() {
        val view = View(testContext).apply {
            setPadding(16, 24, 20, 32)
        }

        // Landscape tablet width (~1097dp at density 1.75 -> 1920px vs 1330px max width => +295px each side).
        CanoverTabletContentWidthCallbacks.applyCenteredTabletPadding(
            target = view,
            containerWidthPx = 1920,
            density = 1.75f,
        )
        assertEquals(16 + 295, view.paddingLeft)
        assertEquals(24, view.paddingTop)
        assertEquals(20 + 295, view.paddingRight)
        assertEquals(32, view.paddingBottom)

        // Repeated call at same width must not accumulate extra padding.
        CanoverTabletContentWidthCallbacks.applyCenteredTabletPadding(
            target = view,
            containerWidthPx = 1920,
            density = 1.75f,
        )
        assertEquals(16 + 295, view.paddingLeft)
        assertEquals(20 + 295, view.paddingRight)

        // Rotating back to portrait (~685dp -> 1200px <= 1330px) restores base padding.
        CanoverTabletContentWidthCallbacks.applyCenteredTabletPadding(
            target = view,
            containerWidthPx = 1200,
            density = 1.75f,
        )
        assertEquals(16, view.paddingLeft)
        assertEquals(20, view.paddingRight)
    }

    @Test
    fun `isTabletWidthConstrainedFragment targets settings and excludes browser home and compose-topbar screens`() {
        assertTrue(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(SettingsFragment()))
        assertTrue(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(CustomizationFragment()))
        assertTrue(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(ExtraSettingsFragment()))
        assertTrue(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(AboutFragment()))
        assertTrue(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(HistoryFragment()))
        assertTrue(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(AddonsManagementFragment()))

        assertFalse(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(DialogFragment()))
        assertFalse(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(NavHostFragment()))
        assertFalse(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(BrowserFragment()))
        assertFalse(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(HomeFragment()))
        assertFalse(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(AppPinSetupFragment()))
        assertFalse(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(BookmarkFragment()))
        assertFalse(CanoverTabletContentWidthCallbacks.isTabletWidthConstrainedFragment(DownloadFragment()))
    }
}
