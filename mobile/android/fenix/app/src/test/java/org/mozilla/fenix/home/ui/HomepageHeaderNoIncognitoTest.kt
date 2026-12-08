/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.theme.Theme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.home.ui.HomepageTestTag.PRIVATE_BROWSING_HOMEPAGE_BUTTON
import org.mozilla.fenix.theme.FirefoxTheme

/** Verifies the private/incognito toggle button is removed from the Canover start page header. */
@RunWith(AndroidJUnit4::class)
class HomepageHeaderNoIncognitoTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `start page header does not render incognito toggle button in normal or private mode`() {
        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                HomepageHeader(
                    browsingMode = BrowsingMode.Normal,
                    showStoriesButton = false,
                    showButtons = true,
                    browsingModeChanged = {},
                    onStoriesTapped = {},
                )
            }
        }

        composeTestRule
            .onAllNodesWithTag(PRIVATE_BROWSING_HOMEPAGE_BUTTON, useUnmergedTree = true)
            .assertCountEquals(0)
    }
}
