/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.compose.ui.graphics.toArgb
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.theme.FenixAccentColor

/**
 * Colors for the PIN entry and its in-window recovery flow.
 *
 * The active theme contributes only its light/dark mode and a small PIN-dot accent. Surface,
 * keypad, labels, and outlines stay neutral so custom theme hues cannot recolor the whole lock
 * screen. This palette is intentionally independent from the browser's theme surfaces.
 */
internal data class PinEntryPalette(
    val isDark: Boolean,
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
        fun forContext(context: Context): PinEntryPalette {
            val settings = runCatching { context.components.settings }.getOrNull()
            val configuredIsDark = settings?.let { runCatching { it.baseTheme.isDark }.getOrNull() }
            val isDark = configuredIsDark ?: run {
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
            val accent = settings?.accentColor?.let { color ->
                if (isDark) color.darkTones.primary.toArgb() else color.lightTones.primary.toArgb()
            }
                ?: defaultAccent(isDark)

            return if (isDark) dark(accent) else light(accent)
        }

        private fun light(@ColorInt accent: Int) = PinEntryPalette(
            isDark = false,
            background = 0xFFF4F5F7.toInt(),
            cardTop = Color.WHITE,
            cardBottom = 0xFFF8FAFC.toInt(),
            cardStroke = 0xFFD1D5DB.toInt(),
            cardHighlight = 0xCCFFFFFF.toInt(),
            displayFill = 0xFFF9FAFB.toInt(),
            displayStroke = 0xFFCBD5E1.toInt(),
            keyTop = Color.WHITE,
            keyBottom = 0xFFF3F4F6.toInt(),
            keyTopPressed = 0xFFE5E7EB.toInt(),
            keyBottomPressed = 0xFFD1D5DB.toInt(),
            keyStroke = 0xFF94A3B8.toInt(),
            keyText = 0xFF111827.toInt(),
            iconColor = 0xFF64748B.toInt(),
            dotFilled = opaque(accent),
            dotEmpty = 0xFF64748B.toInt(),
        )

        private fun dark(@ColorInt accent: Int) = PinEntryPalette(
            isDark = true,
            background = 0xFF101113.toInt(),
            cardTop = 0xFF22252B.toInt(),
            cardBottom = 0xFF17191D.toInt(),
            cardStroke = 0xFF353941.toInt(),
            cardHighlight = 0x14FFFFFF,
            displayFill = 0xFF17191D.toInt(),
            displayStroke = 0xFF353941.toInt(),
            keyTop = 0xFF2B2F36.toInt(),
            keyBottom = 0xFF22252B.toInt(),
            keyTopPressed = 0xFF3A3F47.toInt(),
            keyBottomPressed = 0xFF2D3239.toInt(),
            keyStroke = 0xFF5D646E.toInt(),
            keyText = 0xFFF3F4F6.toInt(),
            iconColor = 0xFFA7AFBA.toInt(),
            dotFilled = opaque(accent),
            dotEmpty = 0xFF7C8490.toInt(),
        )

        @ColorInt
        private fun defaultAccent(isDark: Boolean): Int = if (isDark) {
            FenixAccentColor.VIOLET.darkTones.primary.toArgb()
        } else {
            FenixAccentColor.VIOLET.lightTones.primary.toArgb()
        }

        @ColorInt
        private fun opaque(@ColorInt color: Int): Int = Color.rgb(
            Color.red(color),
            Color.green(color),
            Color.blue(color),
        )
    }
}
