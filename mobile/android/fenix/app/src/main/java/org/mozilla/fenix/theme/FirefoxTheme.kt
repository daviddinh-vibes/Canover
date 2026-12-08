/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.theme.AcornColors
import mozilla.components.compose.base.theme.AcornGradient
import mozilla.components.compose.base.theme.AcornGradientScheme
import mozilla.components.compose.base.theme.AcornGradientType
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.base.theme.AcornTypography
import mozilla.components.compose.base.theme.Theme
import mozilla.components.compose.base.utils.ColorStop
import mozilla.components.compose.base.theme.acornDarkColorScheme
import mozilla.components.compose.base.theme.acornLightColorScheme
import mozilla.components.compose.base.theme.acornOledColorScheme
import mozilla.components.compose.base.theme.acornPrivateColorScheme
import mozilla.components.compose.base.theme.darkAcornGradientScheme
import mozilla.components.compose.base.theme.darkColorPalette
import mozilla.components.compose.base.theme.layout.AcornLayout
import mozilla.components.compose.base.theme.layout.AcornWindowSize
import mozilla.components.compose.base.theme.lightAcornGradientScheme
import mozilla.components.compose.base.theme.lightColorPalette
import mozilla.components.compose.base.theme.oledAcornGradientScheme
import mozilla.components.compose.base.theme.oledColorPalette
import mozilla.components.compose.base.theme.privateAcornGradientScheme
import mozilla.components.compose.base.theme.privateColorPalette
import org.mozilla.fenix.FenixApplication
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.theme.FlexKustomThemeStore
import org.mozilla.fenix.flex.theme.LocalFlexKustomCornerRadius
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier
import org.mozilla.fenix.flex.theme.flexGrainBackground

/**
 * The theme for Mozilla Firefox for Android (Fenix).
 *
 * @param theme The current [Theme] that is displayed.
 * @param content The children composables to be laid out.
 */
@Composable
fun FirefoxTheme(
    theme: Theme = getThemeProvider().provideTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val settings =
        (context.applicationContext as? FenixApplication)
            ?.takeIf { it.useRuntimeThemeSettings }
            ?.components
            ?.settings

    val isPrivate = theme == Theme.Private
    val configuredBaseTheme = settings?.baseTheme
    val hasBaseThemeOverride =
        settings != null &&
            (
                configuredBaseTheme?.neutralTones != null ||
                    settings.shouldUseOledTheme
                )
    val baseTheme =
        when {
            theme == Theme.Oled -> FenixBaseTheme.OLED
            isPrivate && !hasBaseThemeOverride -> null
            else -> configuredBaseTheme ?: theme.toFenixBaseTheme()
        }
    val isDarkTheme = baseTheme?.isDark ?: true
    val accentColor = settings?.accentColor ?: FenixAccentColor.VIOLET
    val accentTones = accentColor.toneFor(isDarkTheme)
    val neutralTones = baseTheme?.neutralTones

    val baseColors = baseTheme.acornColors()
    val colors =
        if (neutralTones == null) {
            baseColors
        } else {
            baseColors.withNeutralTones(neutralTones)
        }.let { palette ->
            if (accentColor == FenixAccentColor.VIOLET) {
                palette
            } else {
                palette.copy(
                    selectedText = accentTones.primary.copy(alpha = 0.3f),
                )
            }
        }

    val kustomRevision = if (FlexEdition.isFlexEdition) {
        FlexKustomThemeStore.themeRevision.intValue
    } else {
        0
    }
    val activeKustomTheme = if (FlexEdition.isFlexEdition) {
        remember(context, kustomRevision) {
            runCatching { FlexKustomThemeStore(context).getActiveTheme() }.getOrNull()
        }
    } else {
        null
    }

    val baseColorScheme =
        baseTheme.acornColorScheme()
            .withAccent(accentTones, accentColor == FenixAccentColor.VIOLET)
            .let { scheme ->
                if (neutralTones == null) scheme else scheme.withNeutralTones(neutralTones)
            }
    val colorScheme = FlexKustomThemeStore.applyToColorScheme(baseColorScheme, activeKustomTheme)

    val effectiveColors = if (activeKustomTheme != null) {
        colors.copy(
            selectedText = colorScheme.primary.copy(alpha = 0.3f),
            surfaceDimVariant = colorScheme.surfaceContainerLow,
            sheetOutline = colorScheme.outlineVariant,
        )
    } else {
        colors
    }

    val gradients = baseTheme.acornGradients()
        .withAccentGradients(
            tones = accentTones,
            isDefault = accentColor == FenixAccentColor.VIOLET,
        )
    val tabGroupColors = baseTheme.tabGroupColors()

    val kustomTex = activeKustomTheme?.cssTexture() ?: "none"
    val kustomIntensity = activeKustomTheme?.cssTextureIntensity() ?: 0.25f
    val resolvedVelvet = if (activeKustomTheme != null) {
        kustomTex == "velvet"
    } else {
        baseTheme?.hasVelvetTexture == true
    }
    val resolvedStardust = if (activeKustomTheme != null) {
        if (kustomTex == "stardust") StardustVariant.ASTRO else null
    } else {
        baseTheme?.stardustVariant
    }

    ProvideFirefoxTokens(
        tabGroupColors = tabGroupColors,
        stardustVariant = resolvedStardust,
        hasVelvetTexture = resolvedVelvet,
        baseTheme = baseTheme,
    ) {
        val kustomTextureModifier = when {
            activeKustomTheme != null && kustomTex == "velvet" ->
                Modifier.canoverVelvetBackground(
                    intensity = if (kustomIntensity <= 0f) 0f else (kustomIntensity * 3.2f).coerceIn(0.45f, 1f),
                    neutralTint = true,
                )
            activeKustomTheme != null && kustomTex == "grain" ->
                Modifier.flexGrainBackground(intensity = kustomIntensity)
            activeKustomTheme != null && (kustomTex == "shiny" || kustomTex == "metallic") ->
                Modifier.canoverShinySilverBackground(
                    intensity = if (kustomIntensity <= 0f) 0f else (kustomIntensity * 2.5f).coerceIn(0.45f, 1f),
                )
            activeKustomTheme != null && kustomTex == "matte" ->
                Modifier.canoverMatteSilverBackground(
                    intensity = if (kustomIntensity <= 0f) 0f else (kustomIntensity * 2.5f).coerceIn(0.45f, 1f),
                )
            activeKustomTheme != null && kustomTex == "fuzzy" ->
                Modifier.canoverMossFuzzyBackground(
                    intensity = if (kustomIntensity <= 0f) 0f else (kustomIntensity * 3.0f).coerceIn(0.45f, 1f),
                )
            activeKustomTheme != null && kustomTex == "stardust" ->
                Modifier.canoverStardustBackground(
                    densityBoost = (kustomIntensity * 2f).coerceIn(0.4f, 2f),
                )
            activeKustomTheme == null && baseTheme?.hasVelvetTexture == true ->
                Modifier.canoverVelvetBackground()
            activeKustomTheme == null && baseTheme?.hasFuzzyTexture == true ->
                Modifier.canoverMossFuzzyBackground()
            activeKustomTheme == null && baseTheme?.hasShinyTexture == true ->
                Modifier.canoverShinySilverBackground()
            activeKustomTheme == null && baseTheme?.hasMatteTexture == true ->
                Modifier.canoverMatteSilverBackground()
            else -> Modifier
        }
        CompositionLocalProvider(
            LocalFlexKustomCornerRadius provides activeKustomTheme?.cssBorderRadiusDp()?.dp,
            LocalFlexKustomTextureModifier provides kustomTextureModifier,
            LocalIsShinySilverPurple provides (activeKustomTheme == null && baseTheme?.hasShinyTexture == true),
        ) {
            AcornTheme(
                colors = effectiveColors,
                colorScheme = colorScheme,
                gradients = gradients,
                content = content,
            )
        }
    }
}

private fun Theme.toFenixBaseTheme(): FenixBaseTheme =
    when (this) {
        Theme.Light -> FenixBaseTheme.LIGHT
        Theme.Dark -> FenixBaseTheme.DARK
        Theme.Oled -> FenixBaseTheme.OLED
        Theme.Private -> FenixBaseTheme.LIGHT
    }

private fun FenixBaseTheme?.acornColors(): AcornColors =
    when (this?.acornTheme) {
        null -> privateColorPalette
        Theme.Light -> lightColorPalette
        Theme.Dark -> darkColorPalette
        Theme.Oled -> oledColorPalette
        Theme.Private -> privateColorPalette
    }

private fun FenixBaseTheme?.acornColorScheme(): ColorScheme =
    when (this?.acornTheme) {
        null -> acornPrivateColorScheme()
        Theme.Light -> acornLightColorScheme()
        Theme.Dark -> acornDarkColorScheme()
        Theme.Oled -> acornOledColorScheme()
        Theme.Private -> acornPrivateColorScheme()
    }

private fun FenixBaseTheme?.acornGradients(): AcornGradientScheme =
    when (this?.acornTheme) {
        null -> privateAcornGradientScheme
        Theme.Light -> lightAcornGradientScheme
        Theme.Dark -> darkAcornGradientScheme
        Theme.Oled -> oledAcornGradientScheme
        Theme.Private -> privateAcornGradientScheme
    }

private fun FenixBaseTheme?.tabGroupColors(): TabGroupColorPalette =
    when (this?.acornTheme) {
        null -> TabGroupColorPalette.privatePalette
        Theme.Light -> TabGroupColorPalette.lightPalette
        Theme.Dark -> TabGroupColorPalette.darkPalette
        Theme.Oled -> TabGroupColorPalette.oledPalette
        Theme.Private -> TabGroupColorPalette.privatePalette
    }

private fun FenixAccentColor.toneFor(isDark: Boolean): AccentTones =
    if (isDark) darkTones else lightTones

private fun AcornGradientScheme.withAccentGradients(
    tones: AccentTones,
    isDefault: Boolean,
): AcornGradientScheme {
    if (isDefault) return this
    val accentGradient =
        AcornGradient(
            type = AcornGradientType.Linear(angleInDegrees = 96f),
            colorStops =
                listOf(
                    ColorStop(0f, tones.primary),
                    ColorStop(0.71f, tones.primary),
                ),
        )
    val subtleGradient =
        AcornGradient(
            type = AcornGradientType.Linear(angleInDegrees = 96f),
            colorStops =
                listOf(
                    ColorStop(0.4f, tones.primary.copy(alpha = 0.5f)),
                    ColorStop(1f, tones.primary.copy(alpha = 0.5f)),
                ),
        )
    return copy(
        accent = accentGradient,
        accentSubtle = subtleGradient,
        tabOutline = accentGradient,
    )
}

private fun ColorScheme.withAccent(tones: AccentTones, isDefault: Boolean): ColorScheme {
    if (isDefault) return this
    return copy(
        primary = tones.primary,
        onPrimary = tones.onPrimary,
        primaryContainer = tones.primaryContainer,
        onPrimaryContainer = tones.onPrimaryContainer,
        inversePrimary = tones.primary,
        secondaryContainer = tones.secondaryContainer,
        onSecondaryContainer = tones.onSecondaryContainer,
        tertiary = tones.tertiary,
        onTertiary = tones.onTertiary,
        tertiaryContainer = tones.tertiaryContainer,
        onTertiaryContainer = tones.onTertiaryContainer,
        surfaceTint = tones.surfaceTint,
    )
}

private fun ColorScheme.withNeutralTones(tones: NeutralTones): ColorScheme =
    copy(
        background = tones.background,
        onBackground = tones.onBackground,
        surface = tones.surface,
        onSurface = tones.onSurface,
        surfaceVariant = tones.surfaceVariant,
        onSurfaceVariant = tones.onSurfaceVariant,
        surfaceDim = tones.surfaceDim,
        surfaceBright = tones.surfaceBright,
        surfaceContainerLowest = tones.surfaceContainerLowest,
        surfaceContainerLow = tones.surfaceContainerLow,
        surfaceContainer = tones.surfaceContainer,
        surfaceContainerHigh = tones.surfaceContainerHigh,
        surfaceContainerHighest = tones.surfaceContainerHighest,
        outline = tones.outline,
        outlineVariant = tones.outlineVariant,
        inverseSurface = tones.inverseSurface,
        inverseOnSurface = tones.inverseOnSurface,
    )

private fun AcornColors.withNeutralTones(tones: NeutralTones): AcornColors =
    copy(
        surfaceDimVariant = tones.surfaceDimVariant,
        sheetOutline = tones.sheetOutline,
    )

/** Provides the active [FenixBaseTheme] across Compose UI chrome. */
val LocalCanoverBaseTheme = staticCompositionLocalOf<FenixBaseTheme?> { null }

/** True when the preset shiny Silver Purple theme is active (no Kustom theme overriding it). */
val LocalIsShinySilverPurple = staticCompositionLocalOf { false }

@Composable
private fun ProvideFirefoxTokens(
    tabGroupColors: TabGroupColorPalette,
    stardustVariant: StardustVariant?,
    hasVelvetTexture: Boolean,
    baseTheme: FenixBaseTheme?,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        localTabGroupColors provides tabGroupColors,
        LocalCanoverStardust provides stardustVariant,
        LocalCanoverVelvet provides hasVelvetTexture,
        LocalCanoverBaseTheme provides baseTheme,
        content = content,
    )
}

/** Provides access to the Firefox design system tokens. */
object FirefoxTheme {
    val colors: AcornColors
        @Composable @ReadOnlyComposable get() = AcornTheme.colors

    val typography: AcornTypography
        get() = AcornTheme.typography

    val layout: AcornLayout
        @Composable @ReadOnlyComposable get() = AcornTheme.layout

    val windowSize: AcornWindowSize
        @Composable @ReadOnlyComposable get() = AcornTheme.windowSize

    val gradients: AcornGradientScheme
        @Composable @ReadOnlyComposable get() = AcornTheme.gradients

    val tabGroupColors: TabGroupColorPalette
        @Composable @ReadOnlyComposable get() = localTabGroupColors.current
}
