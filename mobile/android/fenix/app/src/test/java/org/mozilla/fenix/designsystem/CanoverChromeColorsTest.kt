/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.designsystem

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanoverChromeColorsTest {

    @Test
    fun `address surface receives a subtle selected accent tint`() {
        val source =
            lightColorScheme(
                primary = Color(0xFF6750A4),
                surfaceContainerHighest = Color(0xFFE6E0EC),
            )

        val result = source.withCanoverChromeTint()

        assertEquals(lerp(source.surfaceContainerHighest, source.primary, 0.06f), result.surfaceContainerHighest)
        assertNotEquals(source.surfaceContainerHighest, result.surfaceContainerHighest)
    }

    @Test
    fun `tint leaves text and custom theme roles untouched`() {
        val source =
            lightColorScheme(
                primary = Color(0xFF6750A4),
                surfaceContainerHighest = Color(0xFFE6E0EC),
            )

        val result = source.withCanoverChromeTint()

        assertEquals(source.onSurface, result.onSurface)
        assertEquals(source.surface, result.surface)
        assertEquals(source.primary, result.primary)
    }

    @Test
    fun `text contrast remains at least 4_5 to 1 on tinted light and dark surfaces`() {
        val schemes =
            listOf(
                lightColorScheme(
                    primary = Color(0xFFFFD600),
                    surfaceContainerHighest = Color(0xFFF3F0F8),
                    onSurface = Color(0xFF201A24),
                ),
                androidx.compose.material3.darkColorScheme(
                    primary = Color(0xFFFFD600),
                    surfaceContainerHighest = Color(0xFF242326),
                    onSurface = Color(0xFFF4F0F7),
                ),
            )

        schemes.forEach { source ->
            val tinted = source.withCanoverChromeTint()
            assertTrue(contrast(source.onSurface.toArgb(), tinted.surfaceContainerHighest.toArgb()) >= 4.5)
        }
    }

    @Test
    fun `release tint maintains at least 4_5 to 1 text contrast and capsule style adapts to surface luminance`() {
        val light =
            lightColorScheme(
                primary = Color(0xFFFFD600),
                surface = Color(0xFFFAF8FF),
                surfaceContainerHigh = Color(0xFFECE6F0),
                surfaceContainerHighest = Color(0xFFF3F0F8),
                onSurface = Color(0xFF201A24),
            )
        val dark =
            androidx.compose.material3.darkColorScheme(
                primary = Color(0xFFFFD600),
                surface = Color(0xFF141218),
                surfaceContainerHigh = Color(0xFF2B2930),
                surfaceContainerHighest = Color(0xFF242326),
                onSurface = Color(0xFFF4F0F7),
            )

        listOf(light, dark).forEach { source ->
            val tinted = source.withCanoverReleaseChromeTint()
            assertTrue(contrast(source.onSurface.toArgb(), tinted.surfaceContainerHighest.toArgb()) >= 4.5)
        }

        val lightStyle = light.canoverChromeCapsuleStyle()
        val darkStyle = dark.canoverChromeCapsuleStyle()
        assertTrue(darkStyle.borderColor.alpha > lightStyle.borderColor.alpha)
        assertTrue(lightStyle.focusedBorderColor.alpha > lightStyle.borderColor.alpha)
    }

    @Test
    fun `docked toolbar and compact menu chrome styles preserve contrast and adapt border alpha`() {
        val light =
            lightColorScheme(
                primary = Color(0xFF6750A4),
                surface = Color(0xFFFAF8FF),
                surfaceContainerHigh = Color(0xFFECE6F0),
                surfaceContainerHighest = Color(0xFFF3F0F8),
                onSurface = Color(0xFF201A24),
            )
        val dark =
            androidx.compose.material3.darkColorScheme(
                primary = Color(0xFFD0BCFF),
                surface = Color(0xFF141218),
                surfaceContainerHigh = Color(0xFF2B2930),
                surfaceContainerHighest = Color(0xFF242326),
                onSurface = Color(0xFFF4F0F7),
            )

        listOf(light, dark).forEach { source ->
            val docked = source.canoverDockedToolbarStyle()
            val menu = source.canoverMenuChromeStyle()
            assertTrue(contrast(source.onSurface.toArgb(), docked.containerColor.toArgb()) >= 4.5)
            assertTrue(contrast(source.onSurface.toArgb(), menu.sheetContainerColor.toArgb()) >= 4.5)
            assertTrue(contrast(source.onSurface.toArgb(), menu.groupContainerColor.toArgb()) >= 4.5)
            assertTrue(contrast(source.onSurface.toArgb(), menu.quickTileContainerColor.toArgb()) >= 4.5)
        }

        val lightMenu = light.canoverMenuChromeStyle()
        val darkMenu = dark.canoverMenuChromeStyle()
        assertTrue(darkMenu.borderColor.alpha > lightMenu.borderColor.alpha)
        assertTrue(lightMenu.handleColor.alpha > 0f && darkMenu.handleColor.alpha > 0f)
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
}
