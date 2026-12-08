/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.debugsettings.autofill

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.theme.Theme
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.debugsettings.store.DebugDrawerStore
import org.mozilla.fenix.theme.FirefoxTheme
import org.mozilla.fenix.utils.Settings

@RunWith(AndroidJUnit4::class)
class AutofillToolsTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `changing secure screen capture setting persists value and refreshes window policy`() {
        val settings = Settings(testContext)
        settings.allowScreenCaptureInSecureScreens = false
        var refreshCount = 0

        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                AutofillTools(
                    debugDrawerStore = DebugDrawerStore(),
                    settings = settings,
                    onSecureWindowPolicyChanged = { refreshCount++ },
                )
            }
        }

        try {
            val label = testContext.getString(R.string.autofill_debug_enable_screen_capture)
            composeTestRule.onNodeWithText(label).performClick()

            assertEquals(true, settings.allowScreenCaptureInSecureScreens)
            assertEquals(1, refreshCount)

            composeTestRule.onNodeWithText(label).performClick()

            assertEquals(false, settings.allowScreenCaptureInSecureScreens)
            assertEquals(2, refreshCount)
        } finally {
            settings.allowScreenCaptureInSecureScreens = false
        }
    }
}
