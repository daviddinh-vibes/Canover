/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FenixBaseThemeTest {

    @Test
    fun `selected preference resolves to matching base theme`() {
        FenixBaseTheme.entries.forEach { theme ->
            assertEquals(theme, theme.resolveFromPreferences())
        }
    }

    @Test
    fun `device theme is used when no explicit preference is selected`() {
        assertEquals(FenixBaseTheme.LIGHT, resolveBaseTheme())
        assertEquals(FenixBaseTheme.DARK, resolveBaseTheme(isDeviceThemeDark = true))
    }

    @Test
    fun `stardust theme exposes expected dark light mode and variant`() {
        assertEquals(StardustVariant.ASTRO, FenixBaseTheme.ASTRO_STARDUST.stardustVariant)
        assertFalse(FenixBaseTheme.ASTRO_STARDUST.isDark)
        assertNull(FenixBaseTheme.DARK.stardustVariant)
        assertNull(FenixBaseTheme.LIGHT.stardustVariant)
    }

    @Test
    fun `moss uses dedicated fuzzy texture with no velvet leak and silver purple is matte`() {
        assertTrue(FenixBaseTheme.MOSS.hasFuzzyTexture)
        assertFalse(FenixBaseTheme.MOSS.hasVelvetTexture)
        assertNull(FenixBaseTheme.MOSS.stardustVariant)

        assertFalse(FenixBaseTheme.SILVER_PURPLE.hasVelvetTexture)
        assertFalse(FenixBaseTheme.SILVER_PURPLE.hasFuzzyTexture)
        assertNull(FenixBaseTheme.SILVER_PURPLE.stardustVariant)

        assertTrue(FenixBaseTheme.VELVET.hasVelvetTexture)
        assertFalse(FenixBaseTheme.VELVET.hasFuzzyTexture)
    }

    @Test
    fun `first theme in precedence order wins if preferences are inconsistent`() {
        assertEquals(
            FenixBaseTheme.SEPIA_DARKER,
            FenixBaseTheme.fromPreferences(
                shouldUseSepiaDarkerTheme = true,
                shouldUseSepiaTheme = true,
                shouldUseAquaTheme = true,
                shouldUseAquaDarkTheme = true,
                shouldUseMidnightTheme = true,
                shouldUseAstroStardustTheme = true,
                shouldUseOledTheme = true,
                shouldUseLightTheme = true,
                shouldUseDarkTheme = true,
                isDeviceThemeDark = true,
            ),
        )
    }

    private fun FenixBaseTheme.resolveFromPreferences(): FenixBaseTheme =
        FenixBaseTheme.fromPreferences(
            shouldUseSepiaDarkerTheme = this == FenixBaseTheme.SEPIA_DARKER,
            shouldUseSepiaTheme = this == FenixBaseTheme.SEPIA,
            shouldUseAquaTheme = this == FenixBaseTheme.AQUA,
            shouldUseAquaDarkTheme = this == FenixBaseTheme.AQUA_DARK,
            shouldUseMidnightTheme = this == FenixBaseTheme.MIDNIGHT,
            shouldUseVelvetTheme = this == FenixBaseTheme.VELVET,
            shouldUseAstroStardustTheme = this == FenixBaseTheme.ASTRO_STARDUST,
            shouldUseMossTheme = this == FenixBaseTheme.MOSS,
            shouldUseSilverPurpleTheme = this == FenixBaseTheme.SILVER_PURPLE,
            shouldUseOledTheme = this == FenixBaseTheme.OLED,
            shouldUseLightTheme = this == FenixBaseTheme.LIGHT,
            shouldUseDarkTheme = this == FenixBaseTheme.DARK,
            isDeviceThemeDark = false,
        )

    private fun resolveBaseTheme(isDeviceThemeDark: Boolean = false): FenixBaseTheme =
        FenixBaseTheme.fromPreferences(
            shouldUseSepiaDarkerTheme = false,
            shouldUseSepiaTheme = false,
            shouldUseAquaTheme = false,
            shouldUseAquaDarkTheme = false,
            shouldUseMidnightTheme = false,
            shouldUseVelvetTheme = false,
            shouldUseAstroStardustTheme = false,
            shouldUseOledTheme = false,
            shouldUseLightTheme = false,
            shouldUseDarkTheme = false,
            isDeviceThemeDark = isDeviceThemeDark,
        )
}
