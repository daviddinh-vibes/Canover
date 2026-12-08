/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.mockk.every
import io.mockk.mockk
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.theme.FenixAccentColor
import org.mozilla.fenix.theme.FenixBaseTheme
import org.mozilla.fenix.utils.Settings
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PinEntryPaletteTest {
    @Test
    fun `light palette keeps surfaces neutral and uses accent only for filled dots`() {
        val orange = palette(FenixBaseTheme.LIGHT, FenixAccentColor.ORANGE)
        val violet = palette(FenixBaseTheme.LIGHT, FenixAccentColor.VIOLET)

        assertFalse(orange.isDark)
        assertEquals(0xFFF4F5F7.toInt(), orange.background)
        assertEquals(orange.background, violet.background)
        assertEquals(orange.cardTop, violet.cardTop)
        assertEquals(orange.keyTop, violet.keyTop)
        assertEquals(orange.keyText, violet.keyText)
        assertEquals(0xFF64748B.toInt(), orange.dotEmpty)
        assertEquals(opaque(FenixAccentColor.ORANGE.lightTones.primary.toArgb()), orange.dotFilled)
        assertEquals(opaque(FenixAccentColor.VIOLET.lightTones.primary.toArgb()), violet.dotFilled)
        assertTrue(orange.dotFilled != violet.dotFilled)
    }

    @Test
    fun `dark palette uses dark neutral surfaces and dark accent tone for filled dots`() {
        val palette = palette(FenixBaseTheme.DARK, FenixAccentColor.ORANGE)

        assertTrue(palette.isDark)
        assertEquals(0xFF101113.toInt(), palette.background)
        assertEquals(0xFF22252B.toInt(), palette.cardTop)
        assertEquals(0xFF2B2F36.toInt(), palette.keyTop)
        assertEquals(0xFFF3F4F6.toInt(), palette.keyText)
        assertEquals(0xFF7C8490.toInt(), palette.dotEmpty)
        assertEquals(opaque(FenixAccentColor.ORANGE.darkTones.primary.toArgb()), palette.dotFilled)
    }

    private fun palette(baseTheme: FenixBaseTheme, accentColor: FenixAccentColor): PinEntryPalette {
        val settings = mockk<Settings>(relaxed = true)
        every { testContext.components.settings } returns settings
        every { settings.baseTheme } returns baseTheme
        every { settings.accentColor } returns accentColor
        return PinEntryPalette.forContext(testContext)
    }

    private fun opaque(color: Int): Int = Color.rgb(Color.red(color), Color.green(color), Color.blue(color))
}
