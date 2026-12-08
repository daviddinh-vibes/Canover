/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import mozilla.components.compose.base.theme.acornDarkColorScheme
import mozilla.components.compose.base.theme.acornLightColorScheme
import mozilla.components.compose.base.theme.acornOledColorScheme
import mozilla.components.compose.base.theme.acornPrivateColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.designsystem.CanoverColors

class CanoverContrastAuditTest {

    @Test
    fun `custom base theme neutral palettes satisfy WCAG AA contrast`() {
        FenixBaseTheme.entries.forEach { theme ->
            val tones = theme.neutralTones ?: return@forEach
            val label = "FenixBaseTheme.${theme.name}"

            assertContrastAtLeast(tones.onBackground, tones.background, WCAG_AA_NORMAL_TEXT, "$label onBackground/background")
            assertContrastAtLeast(tones.onSurface, tones.surface, WCAG_AA_NORMAL_TEXT, "$label onSurface/surface")
            assertContrastAtLeast(tones.onSurface, tones.surfaceContainer, WCAG_AA_NORMAL_TEXT, "$label onSurface/surfaceContainer")
            assertContrastAtLeast(tones.onSurface, tones.surfaceContainerHighest, WCAG_AA_NORMAL_TEXT, "$label onSurface/surfaceContainerHighest")
            assertContrastAtLeast(tones.onSurfaceVariant, tones.surface, WCAG_AA_NORMAL_TEXT, "$label onSurfaceVariant/surface")
            assertContrastAtLeast(tones.onSurfaceVariant, tones.surfaceContainerHighest, WCAG_AA_NORMAL_TEXT, "$label onSurfaceVariant/surfaceContainerHighest")
            assertContrastAtLeast(tones.inverseOnSurface, tones.inverseSurface, WCAG_AA_NORMAL_TEXT, "$label inverseOnSurface/inverseSurface")
        }
    }

    @Test
    fun `acorn base color schemes satisfy WCAG AA neutral contrast`() {
        val schemes: List<Pair<String, ColorScheme>> = listOf(
            "Light" to acornLightColorScheme(),
            "Dark" to acornDarkColorScheme(),
            "Oled" to acornOledColorScheme(),
            "Private" to acornPrivateColorScheme(),
        )
        schemes.forEach { (name, scheme) ->
            assertContrastAtLeast(scheme.onBackground, scheme.background, WCAG_AA_NORMAL_TEXT, "$name onBackground/background")
            assertContrastAtLeast(scheme.onSurface, scheme.surface, WCAG_AA_NORMAL_TEXT, "$name onSurface/surface")
            assertContrastAtLeast(scheme.onSurfaceVariant, scheme.surface, WCAG_AA_NORMAL_TEXT, "$name onSurfaceVariant/surface")
            assertContrastAtLeast(scheme.inverseOnSurface, scheme.inverseSurface, WCAG_AA_NORMAL_TEXT, "$name inverseOnSurface/inverseSurface")
        }
    }

    @Test
    fun `canover PIN keypad palettes satisfy WCAG AA contrast for every base theme`() {
        FenixBaseTheme.entries.forEach { theme ->
            val colors = CanoverColors.forBaseTheme(theme)
            val label = "CanoverColors.${theme.name}"

            assertContrastAtLeast(Color(colors.keyText), Color(colors.keyTop), WCAG_AA_NORMAL_TEXT, "$label keyText/keyTop")
            assertContrastAtLeast(Color(colors.keyText), Color(colors.keyBottom), WCAG_AA_NORMAL_TEXT, "$label keyText/keyBottom")
            assertContrastAtLeast(Color(colors.keyText), Color(colors.keyTopPressed), WCAG_AA_NORMAL_TEXT, "$label keyText/keyTopPressed")
            assertContrastAtLeast(Color(colors.iconColor), Color(colors.displayFill), WCAG_AA_LARGE_OR_UI, "$label iconColor/displayFill")
            assertContrastAtLeast(Color(colors.dotFilled), Color(colors.displayFill), WCAG_AA_LARGE_OR_UI, "$label dotFilled/displayFill")
        }
    }

    private fun assertContrastAtLeast(
        foreground: Color,
        background: Color,
        minimumRatio: Double,
        description: String,
    ) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "Expected contrast >= $minimumRatio for $description, but was ${"%.2f".format(ratio)}",
            ratio >= minimumRatio,
        )
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val fgLum = foreground.luminance().toDouble()
        val bgLum = background.luminance().toDouble()
        val lighter = maxOf(fgLum, bgLum)
        val darker = minOf(fgLum, bgLum)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private companion object {
        const val WCAG_AA_NORMAL_TEXT = 4.5
        const val WCAG_AA_LARGE_OR_UI = 3.0
    }
}
