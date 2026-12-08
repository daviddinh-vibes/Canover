/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.designsystem

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.ColorInt
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.theme.FenixBaseTheme

/**
 * Palette used by Canover-owned settings and security forms outside the PIN entry overlay.
 *
 * Light and OLED keep the slate/zinc `pindark.svg` / `pinlight.svg` palettes, while Sepia, Aqua,
 * Dark, and Midnight derive matching surfaces and text from their [FenixBaseTheme.neutralTones].
 */
data class CanoverColors(
    @param:ColorInt val background: Int,
    @param:ColorInt val cardTop: Int,
    @param:ColorInt val cardBottom: Int,
    @param:ColorInt val cardStroke: Int,
    @param:ColorInt val cardHighlight: Int,
    @param:ColorInt val displayFill: Int,
    @param:ColorInt val displayStroke: Int,
    @param:ColorInt val keyTop: Int,
    @param:ColorInt val keyBottom: Int,
    @param:ColorInt val keyTopPressed: Int,
    @param:ColorInt val keyBottomPressed: Int,
    @param:ColorInt val keyStroke: Int,
    @param:ColorInt val keyText: Int,
    @param:ColorInt val iconColor: Int,
    @param:ColorInt val dotFilled: Int,
    @param:ColorInt val dotEmpty: Int,
) {
    companion object {
        val light = CanoverColors(
            background = 0xFFF1F5F9.toInt(),
            cardTop = 0xFFFFFFFF.toInt(),
            cardBottom = 0xFFF8FAFC.toInt(),
            cardStroke = 0xFFE2E8F0.toInt(),
            cardHighlight = 0xE6FFFFFF.toInt(),
            displayFill = 0xFFF8FAFC.toInt(),
            displayStroke = 0xFFCBD5E1.toInt(),
            keyTop = 0xFFFFFFFF.toInt(),
            keyBottom = 0xFFF1F5F9.toInt(),
            keyTopPressed = 0xFFF1F5F9.toInt(),
            keyBottomPressed = 0xFFE2E8F0.toInt(),
            keyStroke = 0xFF64748B.toInt(),
            keyText = 0xFF0F172A.toInt(),
            iconColor = 0xFF64748B.toInt(),
            dotFilled = 0xFF0F172A.toInt(),
            dotEmpty = 0xFF64748B.toInt(),
        )

        val dark = CanoverColors(
            background = 0xFF09090B.toInt(),
            cardTop = 0xFF18181B.toInt(),
            cardBottom = 0xFF09090B.toInt(),
            cardStroke = 0xFF27272A.toInt(),
            cardHighlight = 0x14FFFFFF,
            displayFill = 0xFF09090B.toInt(),
            displayStroke = 0xFF27272A.toInt(),
            keyTop = 0xFF27272A.toInt(),
            keyBottom = 0xFF18181B.toInt(),
            keyTopPressed = 0xFF3F3F46.toInt(),
            keyBottomPressed = 0xFF27272A.toInt(),
            keyStroke = 0xFFA1A1AA.toInt(),
            keyText = 0xFFF4F4F5.toInt(),
            iconColor = 0xFFA1A1AA.toInt(),
            dotFilled = 0xFFF4F4F5.toInt(),
            dotEmpty = 0xFF71717A.toInt(),
        )

        fun forNightMode(isNightMode: Boolean): CanoverColors = if (isNightMode) dark else light

        /**
         * Returns the Canover PIN/recovery palette matched to [baseTheme].
         * [FenixBaseTheme.LIGHT] and [FenixBaseTheme.OLED] use the canonical [light] and [dark]
         * palettes; themes with [FenixBaseTheme.neutralTones] derive their surfaces directly from
         * those tokens so Sepia, Aqua, Dark, and Midnight match the active browser chrome.
         */
        fun forBaseTheme(baseTheme: FenixBaseTheme): CanoverColors {
            val tones = baseTheme.neutralTones ?: return forNightMode(baseTheme.isDark)
            val cardHighlight = ColorUtils.setAlphaComponent(
                tones.surfaceContainerLowest.toArgb(),
                if (baseTheme.isDark) 0x1F else 0xCC,
            )
            return CanoverColors(
                background = tones.background.toArgb(),
                cardTop = tones.surfaceBright.toArgb(),
                cardBottom = tones.surfaceContainerLow.toArgb(),
                cardStroke = tones.outlineVariant.toArgb(),
                cardHighlight = cardHighlight,
                displayFill = tones.surface.toArgb(),
                displayStroke = tones.outlineVariant.toArgb(),
                keyTop = tones.surfaceContainerHighest.toArgb(),
                keyBottom = tones.surfaceContainer.toArgb(),
                keyTopPressed = tones.surfaceVariant.toArgb(),
                keyBottomPressed = tones.surfaceDim.toArgb(),
                keyStroke = tones.outline.toArgb(),
                keyText = tones.onSurface.toArgb(),
                iconColor = tones.onSurfaceVariant.toArgb(),
                dotFilled = tones.onBackground.toArgb(),
                dotEmpty = tones.outline.toArgb(),
            )
        }

        fun forContext(context: Context): CanoverColors {
            val configuredTheme = runCatching { context.components.settings.baseTheme }.getOrNull()
            if (configuredTheme != null) {
                return forBaseTheme(configuredTheme)
            }
            val nightMode =
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES

            return forNightMode(nightMode)
        }
    }
}
