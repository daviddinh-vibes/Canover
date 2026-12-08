/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.iconpicker

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.theme.Theme
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.iconpicker.ui.AppIconSelection
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * Verifies the restart warning dialog behavior before applying an app icon change (`D-05`).
 */
@RunWith(AndroidJUnit4::class)
class AppIconRestartWarningTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `selecting a new app icon prompts restart warning before applying or restarting`() {
        var appliedIcons: Pair<AppIcon, AppIcon>? = null
        val store =
            AppIconStore(
                initialState =
                    AppIconState(
                        currentAppIcon = AppIcon.AppDefault,
                        groupedIconOptions =
                            mapOf(
                                IconGroupTitle(R.string.alternative_app_icon_group_featured) to
                                    listOf(AppIcon.AppDefault, AppIcon.AppCozy),
                            ),
                    ),
                middleware =
                    listOf(
                        AppIconMiddleware(
                            updateAppIcon = { newIcon, currentIcon ->
                                appliedIcons = newIcon to currentIcon
                                true
                            },
                            updateSearchWidgets = {},
                        ),
                    ),
            )

        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                AppIconSelection(
                    store = store,
                    shortcutRemovalWarning = { false },
                )
            }
        }

        val cozyLabel = testContext.getString(AppIcon.AppCozy.titleId)
        composeTestRule.onNodeWithText(cozyLabel).performClick()

        val expectedTitle = testContext.getString(R.string.restart_warning_dialog_title)
        val expectedBody =
            testContext.getString(
                R.string.restart_warning_dialog_body_2,
                testContext.getString(R.string.app_name),
            )
        val positiveLabel = testContext.getString(R.string.restart_warning_dialog_button_positive_2)
        val negativeLabel = testContext.getString(R.string.restart_warning_dialog_button_negative)

        composeTestRule.onNodeWithText(expectedTitle).assertExists()
        composeTestRule.onNodeWithText(expectedBody).assertExists()
        assertEquals(null, appliedIcons)

        // Dismissing keeps the current icon untouched.
        composeTestRule.onNodeWithText(negativeLabel).performClick()
        assertEquals(null, appliedIcons)
        assertEquals(AppIcon.AppDefault, store.state.currentAppIcon)

        // Confirming proceeds with updating the icon.
        composeTestRule.onNodeWithText(cozyLabel).performClick()
        composeTestRule.onNodeWithText(positiveLabel).performClick()
        assertEquals(AppIcon.AppCozy to AppIcon.AppDefault, appliedIcons)
        assertEquals(AppIcon.AppCozy, store.state.currentAppIcon)
    }

    @Test
    fun `shortcut removal warning variant mentions Canover restart and lost shortcuts`() {
        val store =
            AppIconStore(
                initialState =
                    AppIconState(
                        currentAppIcon = AppIcon.AppDefault,
                        userSelectedAppIcon = AppIcon.AppCozy,
                        warningDialogState = AppIconWarningDialog.Presenting(AppIcon.AppCozy),
                        groupedIconOptions = mapOf(),
                    ),
            )

        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Light) {
                AppIconSelection(
                    store = store,
                    shortcutRemovalWarning = { true },
                )
            }
        }

        val expectedBody =
            testContext.getString(
                R.string.restart_and_shortcuts_removal_warning_dialog_body,
                testContext.getString(R.string.app_name),
            )
        assertTrue(expectedBody.contains(testContext.getString(R.string.app_name)))
        composeTestRule.onNodeWithText(expectedBody).assertExists()
    }
}
