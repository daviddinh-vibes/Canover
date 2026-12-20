/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import androidx.compose.ui.graphics.Color
import mozilla.components.compose.base.theme.Theme
import org.mozilla.fenix.R

/** The neutral surface palette for a base theme. */
data class NeutralTones(
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val surfaceDim: Color,
    val surfaceBright: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val outline: Color,
    val outlineVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val surfaceDimVariant: Color,
    val sheetOutline: Color,
)

/** Base color themes available in the fork. */
enum class FenixBaseTheme(
    val key: String,
    @param:StringRes val labelRes: Int,
    @param:StyleRes val normalStyleRes: Int,
    val isDark: Boolean,
    val acornTheme: Theme,
) {
    LIGHT(
        key = "light",
        labelRes = R.string.preference_light_theme,
        normalStyleRes = R.style.NormalTheme,
        isDark = false,
        acornTheme = Theme.Light,
    ),
    DARK(
        key = "dark",
        labelRes = R.string.preference_dark_theme,
        normalStyleRes = R.style.NormalTheme_Dark,
        isDark = true,
        acornTheme = Theme.Dark,
    ),
    OLED(
        key = "oled",
        labelRes = R.string.preference_oled_theme,
        normalStyleRes = R.style.NormalTheme,
        isDark = true,
        acornTheme = Theme.Oled,
    ),
    SEPIA(
        key = "sepia",
        labelRes = R.string.preference_sepia_theme,
        normalStyleRes = R.style.NormalTheme_Sepia,
        isDark = false,
        acornTheme = Theme.Light,
    ),
    SEPIA_DARKER(
        key = "sepia-darker",
        labelRes = R.string.preference_sepia_darker_theme,
        normalStyleRes = R.style.NormalTheme_SepiaDarker,
        isDark = false,
        acornTheme = Theme.Light,
    ),
    AQUA(
        key = "aqua",
        labelRes = R.string.preference_aqua_theme,
        normalStyleRes = R.style.NormalTheme_Aqua,
        isDark = false,
        acornTheme = Theme.Light,
    ),
    AQUA_DARK(
        key = "aqua-dark",
        labelRes = R.string.preference_aqua_dark_theme,
        normalStyleRes = R.style.NormalTheme_AquaDark,
        isDark = true,
        acornTheme = Theme.Dark,
    ),
    MIDNIGHT(
        key = "midnight",
        labelRes = R.string.preference_midnight_theme,
        normalStyleRes = R.style.NormalTheme_Midnight,
        isDark = true,
        acornTheme = Theme.Dark,
    ),
    VELVET(
        key = "velvet",
        labelRes = R.string.preference_velvet_theme,
        normalStyleRes = R.style.NormalTheme_Velvet,
        isDark = true,
        acornTheme = Theme.Dark,
    ),
    ASTRO_STARDUST(
        key = "astro-stardust",
        labelRes = R.string.preference_astro_stardust_theme,
        normalStyleRes = R.style.NormalTheme_AstroStardust,
        isDark = false,
        acornTheme = Theme.Light,
    ),
    MOSS(
        key = "moss",
        labelRes = R.string.preference_moss_theme,
        normalStyleRes = R.style.NormalTheme_Moss,
        isDark = true,
        acornTheme = Theme.Dark,
    ),
    SILVER_PURPLE(
        key = "silver-purple",
        labelRes = R.string.preference_silver_purple_theme,
        normalStyleRes = R.style.NormalTheme_SilverPurple,
        isDark = false,
        acornTheme = Theme.Light,
    ),
    ;

    val neutralTones: NeutralTones?
        get() =
            when (this) {
                DARK -> DARK_TONES
                SEPIA -> SEPIA_TONES
                SEPIA_DARKER -> SEPIA_DARKER_TONES
                AQUA -> AQUA_TONES
                AQUA_DARK -> AQUA_DARK_TONES
                MIDNIGHT -> MIDNIGHT_TONES
                VELVET -> VELVET_TONES
                ASTRO_STARDUST -> ASTRO_STARDUST_TONES
                MOSS -> MOSS_TONES
                SILVER_PURPLE -> SILVER_PURPLE_TONES
                else -> null
            }

    val stardustVariant: StardustVariant?
        get() =
            when (this) {
                ASTRO_STARDUST -> StardustVariant.ASTRO
                else -> null
            }

    val hasVelvetTexture: Boolean
        get() = this == VELVET

    val hasFuzzyTexture: Boolean
        get() = this == MOSS

    val hasShinyTexture: Boolean
        get() = this == SILVER_PURPLE

    val hasMatteTexture: Boolean
        get() = false

    companion object {
        fun fromKey(key: String): FenixBaseTheme = entries.firstOrNull { it.key == key } ?: LIGHT

        /**
         * Resolve the persisted theme selection flags, falling back to the device theme if none are selected.
         * The order preserves Settings' behavior if corrupted preferences leave multiple flags enabled.
         */
        @Suppress("LongParameterList")
        fun fromPreferences(
            shouldUseSepiaDarkerTheme: Boolean,
            shouldUseSepiaTheme: Boolean,
            shouldUseAquaTheme: Boolean,
            shouldUseAquaDarkTheme: Boolean,
            shouldUseMidnightTheme: Boolean,
            shouldUseAstroStardustTheme: Boolean = false,
            shouldUseOledTheme: Boolean,
            shouldUseLightTheme: Boolean,
            shouldUseDarkTheme: Boolean,
            isDeviceThemeDark: Boolean,
            shouldUseVelvetTheme: Boolean = false,
            shouldUseMossTheme: Boolean = false,
            shouldUseSilverPurpleTheme: Boolean = false,
        ): FenixBaseTheme =
            when {
                shouldUseSepiaDarkerTheme -> SEPIA_DARKER
                shouldUseSepiaTheme -> SEPIA
                shouldUseAquaTheme -> AQUA
                shouldUseAquaDarkTheme -> AQUA_DARK
                shouldUseMidnightTheme -> MIDNIGHT
                shouldUseVelvetTheme -> VELVET
                shouldUseAstroStardustTheme -> ASTRO_STARDUST
                shouldUseMossTheme -> MOSS
                shouldUseSilverPurpleTheme -> SILVER_PURPLE
                shouldUseOledTheme -> OLED
                shouldUseLightTheme -> LIGHT
                shouldUseDarkTheme -> DARK
                isDeviceThemeDark -> DARK
                else -> LIGHT
            }
    }
}

private val DARK_TONES =
    NeutralTones(
        background = Color(0xFF33352F),
        onBackground = Color(0xFFF2F5F2),
        surface = Color(0xFF2C3732),
        onSurface = Color(0xFFF2F5F2),
        surfaceVariant = Color(0xFF3A4843),
        onSurfaceVariant = Color(0xFFB7C3BC),
        surfaceDim = Color(0xFF232B27),
        surfaceBright = Color(0xFF46564F),
        surfaceContainerLowest = Color(0xFF232B27),
        surfaceContainerLow = Color(0xFF2F3A35),
        surfaceContainer = Color(0xFF2C3732),
        surfaceContainerHigh = Color(0xFF3A4843),
        surfaceContainerHighest = Color(0xFF42524B),
        outline = Color(0xFFA9B7AF),
        outlineVariant = Color(0xFF4A5A52),
        inverseSurface = Color(0xFFEEF3F0),
        inverseOnSurface = Color(0xFF2C3732),
        surfaceDimVariant = Color(0xFF3A4843),
        sheetOutline = Color(0xFF4A5A52),
    )

private val SEPIA_TONES =
    NeutralTones(
        background = Color(0xFFF3E9D8),
        onBackground = Color(0xFF2A2118),
        surface = Color(0xFFFBF4E8),
        onSurface = Color(0xFF2A2118),
        surfaceVariant = Color(0xFFE6D5BE),
        onSurfaceVariant = Color(0xFF5C4A38),
        surfaceDim = Color(0xFFE6D5BE),
        surfaceBright = Color(0xFFFFFBF4),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF8EFE2),
        surfaceContainer = Color(0xFFF3E9D8),
        surfaceContainerHigh = Color(0xFFEDE0CC),
        surfaceContainerHighest = Color(0xFFE6D5BE),
        outline = Color(0xFF8A735A),
        outlineVariant = Color(0xFFD2BE9F),
        inverseSurface = Color(0xFF4A3A2A),
        inverseOnSurface = Color(0xFFFBF4E8),
        surfaceDimVariant = Color(0xFFE6D5BE),
        sheetOutline = Color(0xFFD2BE9F),
    )

private val SEPIA_DARKER_TONES =
    NeutralTones(
        background = Color(0xFF8F887E),
        onBackground = Color(0xFF17120D),
        surface = Color(0xFFA9A298),
        onSurface = Color(0xFF17120D),
        surfaceVariant = Color(0xFFB9AA96),
        onSurfaceVariant = Color(0xFF3A2F23),
        surfaceDim = Color(0xFF7C756B),
        surfaceBright = Color(0xFFD8D0C5),
        surfaceContainerLowest = Color(0xFFE8E1D7),
        surfaceContainerLow = Color(0xFFDAD3C8),
        surfaceContainer = Color(0xFFC9C2B7),
        surfaceContainerHigh = Color(0xFFB8B1A6),
        surfaceContainerHighest = Color(0xFFA9A298),
        outline = Color(0xFF6B5A48),
        outlineVariant = Color(0xFF8F806D),
        inverseSurface = Color(0xFF2F241A),
        inverseOnSurface = Color(0xFFE8E1D7),
        surfaceDimVariant = Color(0xFFB8B1A6),
        sheetOutline = Color(0xFF8F806D),
    )

private val AQUA_TONES =
    NeutralTones(
        background = Color(0xFFC8E1F2),
        onBackground = Color(0xFF0C2432),
        surface = Color(0xFFD9EDF8),
        onSurface = Color(0xFF0C2432),
        surfaceVariant = Color(0xFFADD1E6),
        onSurfaceVariant = Color(0xFF27495A),
        surfaceDim = Color(0xFFB5D4E7),
        surfaceBright = Color(0xFFE4F3FF),
        surfaceContainerLowest = Color(0xFFF6F6F6),
        surfaceContainerLow = Color(0xFFD1E9F8),
        surfaceContainer = Color(0xFFC4E0F2),
        surfaceContainerHigh = Color(0xFFB7D7EB),
        surfaceContainerHighest = Color(0xFFA9CEE5),
        outline = Color(0xFF476E80),
        outlineVariant = Color(0xFF85B5CC),
        inverseSurface = Color(0xFF15313F),
        inverseOnSurface = Color(0xFFD9EDF8),
        surfaceDimVariant = Color(0xFFB7D7EB),
        sheetOutline = Color(0xFF85B5CC),
    )

private val AQUA_DARK_TONES =
    NeutralTones(
        background = Color(0xFF2E4668),
        onBackground = Color(0xFFF4F8FF),
        surface = Color(0xFF38537C),
        onSurface = Color(0xFFF4F8FF),
        surfaceVariant = Color(0xFF476692),
        onSurfaceVariant = Color(0xFFDBE7F5),
        surfaceDim = Color(0xFF243B5C),
        surfaceBright = Color(0xFF42608C),
        surfaceContainerLowest = Color(0xFF243B5C),
        surfaceContainerLow = Color(0xFF314B70),
        surfaceContainer = Color(0xFF38537C),
        surfaceContainerHigh = Color(0xFF405D88),
        surfaceContainerHighest = Color(0xFF476692),
        outline = Color(0xFF9AB3D0),
        outlineVariant = Color(0xFF5A79A3),
        inverseSurface = Color(0xFFF4F8FF),
        inverseOnSurface = Color(0xFF38537C),
        surfaceDimVariant = Color(0xFF405D88),
        sheetOutline = Color(0xFF5A79A3),
    )

private val MIDNIGHT_TONES =
    NeutralTones(
        background = Color(0xFF151318),
        onBackground = Color(0xFFEAE6EF),
        surface = Color(0xFF1C1922),
        onSurface = Color(0xFFEAE6EF),
        surfaceVariant = Color(0xFF2A2533),
        onSurfaceVariant = Color(0xFFC9C2D4),
        surfaceDim = Color(0xFF0F0D12),
        surfaceBright = Color(0xFF26212E),
        surfaceContainerLowest = Color(0xFF0F0D12),
        surfaceContainerLow = Color(0xFF18151D),
        surfaceContainer = Color(0xFF1C1922),
        surfaceContainerHigh = Color(0xFF221E29),
        surfaceContainerHighest = Color(0xFF2A2533),
        outline = Color(0xFF726A80),
        outlineVariant = Color(0xFF3A3444),
        inverseSurface = Color(0xFFEAE6EF),
        inverseOnSurface = Color(0xFF1C1922),
        surfaceDimVariant = Color(0xFF26212E),
        sheetOutline = Color(0xFF3A3444),
    )

private val VELVET_TONES =
    NeutralTones(
        background = Color(0xFF330911),
        onBackground = Color(0xFFFFECEF),
        surface = Color(0xFF450E18),
        onSurface = Color(0xFFFFECEF),
        surfaceVariant = Color(0xFF5E1524),
        onSurfaceVariant = Color(0xFFF3CDD4),
        surfaceDim = Color(0xFF29070D),
        surfaceBright = Color(0xFF751C2F),
        surfaceContainerLowest = Color(0xFF29070D),
        surfaceContainerLow = Color(0xFF3B0B14),
        surfaceContainer = Color(0xFF450E18),
        surfaceContainerHigh = Color(0xFF52111E),
        surfaceContainerHighest = Color(0xFF5E1524),
        outline = Color(0xFFDA93A1),
        outlineVariant = Color(0xFF85273B),
        inverseSurface = Color(0xFFFFECEF),
        inverseOnSurface = Color(0xFF450E18),
        surfaceDimVariant = Color(0xFF52111E),
        sheetOutline = Color(0xFF942D43),
    )

private val ASTRO_STARDUST_TONES =
    NeutralTones(
        background = Color(0xFFF7F8FC),
        onBackground = Color(0xFF14161F),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF14161F),
        surfaceVariant = Color(0xFFE9ECF5),
        onSurfaceVariant = Color(0xFF4A4F63),
        surfaceDim = Color(0xFFE6E9F2),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1F3FA),
        surfaceContainer = Color(0xFFEBEFF7),
        surfaceContainerHigh = Color(0xFFE1E5F2),
        surfaceContainerHighest = Color(0xFFD8DDEE),
        outline = Color(0xFF70768E),
        outlineVariant = Color(0xFFC6CCE0),
        inverseSurface = Color(0xFF1A1D29),
        inverseOnSurface = Color(0xFFF7F8FC),
        surfaceDimVariant = Color(0xFFE1E5F2),
        sheetOutline = Color(0xFFC6CCE0),
    )

private val MOSS_TONES =
    NeutralTones(
        background = Color(0xFF0E3314),
        onBackground = Color(0xFFEFFCEB),
        surface = Color(0xFF0A2910),
        onSurface = Color(0xFFEFFCEB),
        surfaceVariant = Color(0xFF123C18),
        onSurfaceVariant = Color(0xFFB6EBB0),
        surfaceDim = Color(0xFF071F0B),
        surfaceBright = Color(0xFF16461D),
        surfaceContainerLowest = Color(0xFF061A09),
        surfaceContainerLow = Color(0xFF0A260E),
        surfaceContainer = Color(0xFF0C2B11),
        surfaceContainerHigh = Color(0xFF0E3013),
        surfaceContainerHighest = Color(0xFF123818),
        outline = Color(0xFF52B848),
        outlineVariant = Color(0xFF2A6E31),
        inverseSurface = Color(0xFFE2F7DC),
        inverseOnSurface = Color(0xFF0B2910),
        surfaceDimVariant = Color(0xFF123C18),
        sheetOutline = Color(0xFF2A6E31),
    )

private val SILVER_PURPLE_TONES =
    NeutralTones(
        background = Color(0xFF9FA7B6),
        onBackground = Color(0xFF12111D),
        surface = Color(0xFF959DAD),
        onSurface = Color(0xFF12111D),
        surfaceVariant = Color(0xFF8790A2),
        onSurfaceVariant = Color(0xFF1A172D),
        surfaceDim = Color(0xFF818A9C),
        surfaceBright = Color(0xFFB3BAC8),
        surfaceContainerLowest = Color(0xFFAEB6C5),
        surfaceContainerLow = Color(0xFF9FA7B6),
        surfaceContainer = Color(0xFF929AA9),
        surfaceContainerHigh = Color(0xFF868F9F),
        surfaceContainerHighest = Color(0xFF7A8394),
        outline = Color(0xFF5D5778),
        outlineVariant = Color(0xFF746F90),
        inverseSurface = Color(0xFF242333),
        inverseOnSurface = Color(0xFFF0EFF7),
        surfaceDimVariant = Color(0xFF8790A2),
        sheetOutline = Color(0xFF746F90),
    )
