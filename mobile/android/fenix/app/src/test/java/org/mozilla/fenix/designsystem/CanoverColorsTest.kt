/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.designsystem

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import io.mockk.every
import io.mockk.mockk
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.theme.FenixBaseTheme
import org.mozilla.fenix.utils.Settings
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CanoverColorsTest {

    @Test
    fun `forBaseTheme preserves canonical palettes for LIGHT and OLED`() {
        assertEquals(CanoverColors.light, CanoverColors.forBaseTheme(FenixBaseTheme.LIGHT))
        assertEquals(CanoverColors.dark, CanoverColors.forBaseTheme(FenixBaseTheme.OLED))
    }

    @Test
    fun `forBaseTheme derives distinct lock palettes for themed surfaces`() {
        val themedCases = listOf(
            FenixBaseTheme.DARK,
            FenixBaseTheme.SEPIA,
            FenixBaseTheme.SEPIA_DARKER,
            FenixBaseTheme.AQUA,
            FenixBaseTheme.AQUA_DARK,
            FenixBaseTheme.MIDNIGHT,
        )

        themedCases.forEach { theme ->
            val tones = theme.neutralTones!!
            val palette = CanoverColors.forBaseTheme(theme)

            assertEquals(tones.background.toArgb(), palette.background)
            assertEquals(tones.surface.toArgb(), palette.displayFill)
            assertEquals(tones.onSurface.toArgb(), palette.keyText)
            assertEquals(tones.onBackground.toArgb(), palette.dotFilled)
            val baseline = CanoverColors.forNightMode(theme.isDark)
            assertNotEquals(baseline.background, palette.background)
        }
    }

    @Test
    fun `forContext uses configured baseTheme from settings when available`() {
        val settings = mockk<Settings>(relaxed = true)
        every { settings.baseTheme } returns FenixBaseTheme.SEPIA
        every { testContext.components.settings } returns settings

        assertEquals(
            CanoverColors.forBaseTheme(FenixBaseTheme.SEPIA),
            CanoverColors.forContext(testContext),
        )
    }

    @Test
    fun `forContext falls back to night mode when settings lookup throws`() {
        val bareContext = mockk<Context>(relaxed = true)
        val config = Configuration().apply {
            uiMode = Configuration.UI_MODE_NIGHT_YES
        }
        val res = mockk<android.content.res.Resources>(relaxed = true)
        every { res.configuration } returns config
        every { bareContext.resources } returns res
        every { bareContext.applicationContext } throws IllegalStateException("no app")

        assertEquals(CanoverColors.dark, CanoverColors.forContext(bareContext))
    }
}
