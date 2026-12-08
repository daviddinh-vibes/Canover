/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FenixAccentColorTest {

    @Test
    fun `light and dark accent text roles meet WCAG AA contrast`() {
        FenixAccentColor.entries.forEach { accent ->
            listOf("light" to accent.lightTones, "dark" to accent.darkTones).forEach { (mode, tones) ->
                assertContrast(accent, mode, "primary", tones.primary.toArgb(), tones.onPrimary.toArgb())
                assertContrast(
                    accent,
                    mode,
                    "primaryContainer",
                    tones.primaryContainer.toArgb(),
                    tones.onPrimaryContainer.toArgb(),
                )
                assertContrast(
                    accent,
                    mode,
                    "secondaryContainer",
                    tones.secondaryContainer.toArgb(),
                    tones.onSecondaryContainer.toArgb(),
                )
                assertContrast(accent, mode, "tertiary", tones.tertiary.toArgb(), tones.onTertiary.toArgb())
                assertContrast(
                    accent,
                    mode,
                    "tertiaryContainer",
                    tones.tertiaryContainer.toArgb(),
                    tones.onTertiaryContainer.toArgb(),
                )
            }
        }
    }

    @Test
    fun `unknown persisted keys recover to defaults`() {
        assertEquals(FenixBaseTheme.LIGHT, FenixBaseTheme.fromKey("unknown-theme"))
        assertEquals(FenixAccentColor.VIOLET, FenixAccentColor.fromKey("unknown-accent"))
    }

    private fun assertContrast(
        accent: FenixAccentColor,
        mode: String,
        role: String,
        background: Int,
        foreground: Int,
    ) {
        val ratio = contrast(background, foreground)
        assertTrue("$accent $mode $role contrast was $ratio:1", ratio >= WCAG_AA_TEXT_CONTRAST)
    }

    private fun contrast(first: Int, second: Int): Double {
        val lighter = maxOf(relativeLuminance(first), relativeLuminance(second))
        val darker = minOf(relativeLuminance(first), relativeLuminance(second))
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Int): Double {
        fun linear(channel: Int): Double {
            val srgb = channel / 255.0
            return if (srgb <= 0.04045) srgb / 12.92 else Math.pow((srgb + 0.055) / 1.055, 2.4)
        }

        val red = linear((color shr 16) and 0xFF)
        val green = linear((color shr 8) and 0xFF)
        val blue = linear(color and 0xFF)
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }

    private companion object {
        const val WCAG_AA_TEXT_CONTRAST = 4.5
    }
}
