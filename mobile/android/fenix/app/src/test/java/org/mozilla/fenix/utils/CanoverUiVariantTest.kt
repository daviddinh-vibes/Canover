/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.BuildConfig
import org.mozilla.fenix.components.toolbar.ToolbarPosition

@RunWith(AndroidJUnit4::class)
class CanoverUiVariantTest {
    @Test
    fun `debug variant keeps the current UI, version name, and privacy settings`() {
        assertFalse(BuildConfig.CANOVER_FINAL_UI)
        assertFalse(BuildConfig.TELEMETRY)
        assertTrue(BuildConfig.CRASH_REPORTING)
        assertEquals("1.0.0-beta.1-debug", BuildConfig.VERSION_NAME)
    }

    @Test
    fun `AI feature flags stay permanently disabled in Canover`() {
        val settings = Settings(appContext = testContext, packageName = "com.canover.browser.debug", isBenchmarkBuild = false)
        settings.shakeToSummarizeFeatureFlagEnabled = true
        settings.aiControlsFeatureFlagEnabled = true

        assertFalse(settings.shakeToSummarizeFeatureFlagEnabled)
        assertFalse(settings.aiControlsFeatureFlagEnabled)
    }

    @Test
    fun `bottom toolbar and top-only tab bar stay lock-gated to CANOVER_FINAL_UI`() {
        val settings = Settings(appContext = testContext, packageName = "com.canover.browser.debug", isBenchmarkBuild = false)
        assertEquals(BuildConfig.CANOVER_FINAL_UI, settings.isToolbarPositionLocked)

        settings.shouldUseBottomToolbar = true
        settings.isTabStripEnabled = true

        settings.shouldUseBottomTabStrip = false
        assertTrue(settings.shouldShowTabStripAtTop)
        assertFalse(settings.shouldShowTabStripAtBottom)
        assertEquals(ToolbarPosition.BOTTOM, settings.toolbarPosition)

        settings.shouldUseBottomTabStrip = true
        assertEquals(BuildConfig.CANOVER_FINAL_UI, settings.shouldShowTabStripAtTop)
        assertEquals(!BuildConfig.CANOVER_FINAL_UI, settings.shouldShowTabStripAtBottom)
        assertEquals(
            if (BuildConfig.CANOVER_FINAL_UI) ToolbarPosition.TOP else ToolbarPosition.BOTTOM,
            settings.tabStripPosition,
        )
        assertEquals(ToolbarPosition.BOTTOM, settings.toolbarPosition)
    }
}
