/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.browser.tabstrip

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R

@RunWith(AndroidJUnit4::class)
class TabStripCanoverMenuButtonTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `C menu button opens tab actions and has an accessible label`() {
        val menuItem = TabCounterMenuItem.IconItem.NewTab {}.toMenuItem()

        composeTestRule.setContent {
            MaterialTheme {
                TabStripCanoverMenuButton(size = 48.dp, menuItems = listOf(menuItem))
            }
        }

        composeTestRule
            .onNodeWithContentDescription(testContext.getString(R.string.canover_tab_strip_menu))
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithText(testContext.getString(R.string.add_tab)).assertIsDisplayed()
    }

    @Test
    fun `active tab card is slightly more opaque than inactive tab card and dot uses accent`() {
        var activeColor = Color.Unspecified
        var inactiveColor = Color.Unspecified
        var dotColor = Color.Unspecified
        var primaryColor = Color.Unspecified

        composeTestRule.setContent {
            MaterialTheme {
                primaryColor = MaterialTheme.colorScheme.primary
                val tabStripColors = TabStripColors.default()
                activeColor = tabStripColors.tabItemBackgroundColors.get(isActive = true)
                inactiveColor = tabStripColors.tabItemBackgroundColors.get(isActive = false)
                dotColor = tabStripColors.selectedTabIndicatorColor
            }
        }
        composeTestRule.waitForIdle()

        org.junit.Assert.assertTrue(activeColor.alpha > inactiveColor.alpha)
        assertEquals(primaryColor, dotColor)
    }
}
