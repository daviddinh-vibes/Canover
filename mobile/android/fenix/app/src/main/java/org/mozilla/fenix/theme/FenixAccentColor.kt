/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import androidx.compose.ui.graphics.Color
import mozilla.components.ui.colors.NovaColors
import org.mozilla.fenix.R

/** The accent color tones used by Compose. */
data class AccentTones(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val surfaceTint: Color,
)

/** Predefined accent colors selectable from Settings. */
enum class FenixAccentColor(
    val key: String,
    @param:StringRes val labelRes: Int,
    @param:StyleRes val styleRes: Int,
) {
    ORANGE("orange", R.string.accent_color_orange, R.style.AccentTheme_Orange),
    VIOLET("violet", R.string.accent_color_violet, R.style.AccentTheme_Violet),
    BLUE("blue", R.string.accent_color_blue, R.style.AccentTheme_Blue),
    GREEN("green", R.string.accent_color_green, R.style.AccentTheme_Green),
    CYAN("cyan", R.string.accent_color_cyan, R.style.AccentTheme_Cyan),
    PINK("pink", R.string.accent_color_pink, R.style.AccentTheme_Pink),
    RED("red", R.string.accent_color_red, R.style.AccentTheme_Red),
    VELVET("velvet", R.string.accent_color_velvet, R.style.AccentTheme_Velvet),
    YELLOW("yellow", R.string.accent_color_yellow, R.style.AccentTheme_Yellow),
    ;

    val lightTones: AccentTones
        get() =
            when (this) {
                ORANGE ->
                    lightTones(
                        primary = NovaColors.Orange70,
                        primaryContainer = NovaColors.Orange20,
                        onPrimaryContainer = NovaColors.Orange90,
                        secondaryContainer = NovaColors.Orange10,
                        tertiary = NovaColors.Orange50,
                        tertiaryContainer = NovaColors.Orange0,
                        surfaceTint = NovaColors.Orange30,
                    )
                VIOLET ->
                    lightTones(
                        primary = NovaColors.Violet70,
                        primaryContainer = NovaColors.Violet20,
                        onPrimaryContainer = NovaColors.VioletDesaturated90,
                        secondaryContainer = NovaColors.VioletDesaturated10,
                        tertiary = NovaColors.Violet50,
                        tertiaryContainer = NovaColors.Violet0,
                        surfaceTint = NovaColors.Gray30,
                    )
                BLUE ->
                    lightTones(
                        primary = NovaColors.Blue70,
                        primaryContainer = NovaColors.Blue20,
                        onPrimaryContainer = NovaColors.Blue90,
                        secondaryContainer = NovaColors.Blue10,
                        tertiary = NovaColors.Blue50,
                        tertiaryContainer = NovaColors.Blue0,
                        surfaceTint = NovaColors.Blue30,
                    )
                GREEN ->
                    lightTones(
                        primary = NovaColors.Green70,
                        primaryContainer = NovaColors.Green20,
                        onPrimaryContainer = NovaColors.Green90,
                        secondaryContainer = NovaColors.Green10,
                        tertiary = NovaColors.Green60,
                        tertiaryContainer = NovaColors.Green0,
                        surfaceTint = NovaColors.Green30,
                    )
                CYAN ->
                    lightTones(
                        primary = NovaColors.Cyan70,
                        primaryContainer = NovaColors.Cyan20,
                        onPrimaryContainer = NovaColors.Cyan90,
                        secondaryContainer = NovaColors.Cyan10,
                        tertiary = NovaColors.Cyan50,
                        tertiaryContainer = NovaColors.Cyan0,
                        surfaceTint = NovaColors.Cyan30,
                    )
                PINK ->
                    lightTones(
                        primary = NovaColors.Pink70,
                        primaryContainer = NovaColors.Pink20,
                        onPrimaryContainer = NovaColors.Pink90,
                        secondaryContainer = NovaColors.Pink10,
                        tertiary = NovaColors.Pink50,
                        tertiaryContainer = NovaColors.Pink0,
                        surfaceTint = NovaColors.Pink30,
                    )
                RED ->
                    lightTones(
                        primary = NovaColors.Red70,
                        primaryContainer = NovaColors.Red20,
                        onPrimaryContainer = NovaColors.Red90,
                        secondaryContainer = NovaColors.Red10,
                        tertiary = NovaColors.Red50,
                        tertiaryContainer = NovaColors.Red0,
                        surfaceTint = NovaColors.Red30,
                    )
                VELVET ->
                    lightTones(
                        primary = Color(0xFF930F2D),
                        primaryContainer = Color(0xFFFFD8DF),
                        onPrimaryContainer = Color(0xFF4A0717),
                        secondaryContainer = Color(0xFFFFE7EC),
                        tertiary = Color(0xFFB02243),
                        tertiaryContainer = Color(0xFFFFEBF0),
                        surfaceTint = Color(0xFF930F2D),
                    )
                YELLOW ->
                    lightTones(
                        primary = NovaColors.Yellow70,
                        primaryContainer = NovaColors.Yellow20,
                        onPrimaryContainer = NovaColors.Yellow90,
                        secondaryContainer = NovaColors.Yellow10,
                        tertiary = NovaColors.Yellow50,
                        tertiaryContainer = NovaColors.Yellow0,
                        surfaceTint = NovaColors.Yellow30,
                    )
            }

    val darkTones: AccentTones
        get() =
            when (this) {
                ORANGE ->
                    darkTones(
                        primary = NovaColors.Orange20,
                        primaryContainer = NovaColors.Orange60,
                        onPrimaryContainer = NovaColors.Orange0,
                        secondaryContainer = NovaColors.Orange70,
                        tertiary = NovaColors.Orange30,
                        tertiaryContainer = NovaColors.Orange90,
                        surfaceTint = NovaColors.Orange50,
                    )
                VIOLET ->
                    darkTones(
                        primary = NovaColors.Violet20,
                        primaryContainer = NovaColors.Violet60,
                        onPrimaryContainer = NovaColors.VioletDesaturated0,
                        secondaryContainer = NovaColors.VioletDesaturated70,
                        tertiary = NovaColors.Violet30,
                        tertiaryContainer = NovaColors.VioletDesaturated90,
                        surfaceTint = NovaColors.Gray50,
                    )
                BLUE ->
                    darkTones(
                        primary = NovaColors.Blue20,
                        primaryContainer = NovaColors.Blue60,
                        onPrimaryContainer = NovaColors.Blue0,
                        secondaryContainer = NovaColors.Blue70,
                        tertiary = NovaColors.Blue30,
                        tertiaryContainer = NovaColors.Blue90,
                        surfaceTint = NovaColors.Blue50,
                    )
                GREEN ->
                    darkTones(
                        primary = NovaColors.Green20,
                        primaryContainer = NovaColors.Green60,
                        onPrimaryContainer = NovaColors.Green0,
                        secondaryContainer = NovaColors.Green70,
                        tertiary = NovaColors.Green30,
                        tertiaryContainer = NovaColors.Green90,
                        surfaceTint = NovaColors.Green50,
                    )
                CYAN ->
                    darkTones(
                        primary = NovaColors.Cyan20,
                        primaryContainer = NovaColors.Cyan60,
                        onPrimaryContainer = NovaColors.Cyan0,
                        secondaryContainer = NovaColors.Cyan70,
                        tertiary = NovaColors.Cyan30,
                        tertiaryContainer = NovaColors.Cyan90,
                        surfaceTint = NovaColors.Cyan50,
                    )
                PINK ->
                    darkTones(
                        primary = NovaColors.Pink20,
                        primaryContainer = NovaColors.Pink60,
                        onPrimaryContainer = NovaColors.Pink0,
                        secondaryContainer = NovaColors.Pink70,
                        tertiary = NovaColors.Pink30,
                        tertiaryContainer = NovaColors.Pink90,
                        surfaceTint = NovaColors.Pink50,
                    )
                RED ->
                    darkTones(
                        primary = NovaColors.Red20,
                        primaryContainer = NovaColors.Red60,
                        onPrimaryContainer = NovaColors.Red0,
                        secondaryContainer = NovaColors.Red70,
                        tertiary = NovaColors.Red30,
                        tertiaryContainer = NovaColors.Red90,
                        surfaceTint = NovaColors.Red50,
                    )
                VELVET ->
                    darkTones(
                        primary = Color(0xFFFFB2C1),
                        primaryContainer = Color(0xFFB51D3D),
                        onPrimaryContainer = Color(0xFFFFF5F7),
                        secondaryContainer = Color(0xFF7D1B30),
                        tertiary = Color(0xFFFF9FB2),
                        tertiaryContainer = Color(0xFF621324),
                        surfaceTint = Color(0xFFE04868),
                    )
                YELLOW ->
                    darkTones(
                        primary = NovaColors.Yellow20,
                        primaryContainer = NovaColors.Yellow60,
                        onPrimaryContainer = NovaColors.Yellow0,
                        secondaryContainer = NovaColors.Yellow70,
                        tertiary = NovaColors.Yellow30,
                        tertiaryContainer = NovaColors.Yellow90,
                        surfaceTint = NovaColors.Yellow50,
                    )
            }

    companion object {
        fun fromKey(key: String): FenixAccentColor = entries.firstOrNull { it.key == key } ?: VIOLET
    }
}

private fun lightTones(
    primary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondaryContainer: Color,
    tertiary: Color,
    tertiaryContainer: Color,
    surfaceTint: Color,
) = AccentTones(
    primary = primary,
    onPrimary = NovaColors.White,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onPrimaryContainer,
    tertiary = tertiary,
    onTertiary = NovaColors.White,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onPrimaryContainer,
    surfaceTint = surfaceTint,
)

private fun darkTones(
    primary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondaryContainer: Color,
    tertiary: Color,
    tertiaryContainer: Color,
    surfaceTint: Color,
) = AccentTones(
    primary = primary,
    onPrimary = NovaColors.Gray80,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onPrimaryContainer,
    tertiary = tertiary,
    onTertiary = NovaColors.Gray80,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onPrimaryContainer,
    surfaceTint = surfaceTint,
)
