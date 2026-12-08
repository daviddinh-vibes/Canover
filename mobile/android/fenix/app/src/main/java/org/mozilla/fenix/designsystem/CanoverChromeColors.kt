/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * Floating capsule visual tokens derived from the active [ColorScheme] for release Canover chrome.
 *
 * @property containerColor Translucent container background behind the floating toolbar capsule.
 * @property borderColor Luminous accent-tinted outline for the idle floating capsule.
 * @property focusedBorderColor Higher-emphasis accent border shown while editing/searching.
 * @property atmosphericGlowColor Soft header wash color for the Canover dashboard backdrop.
 */
internal data class CanoverChromeCapsuleStyle(
    val containerColor: Color,
    val borderColor: Color,
    val focusedBorderColor: Color,
    val atmosphericGlowColor: Color,
)

/**
 * Docked bottom chrome tokens derived from [ColorScheme] for release Canover toolbars.
 *
 * @property containerColor Subtle accent-tinted background for the docked toolbar bar.
 * @property dividerColor Crisp top hairline border separating content from the docked toolbar.
 */
internal data class CanoverDockedToolbarStyle(
    val containerColor: Color,
    val dividerColor: Color,
)

/**
 * Surface and border tokens derived from [ColorScheme] for the compact Canover menu sheet.
 *
 * @property sheetContainerColor Tinted sheet surface behind menu cards and quick docks.
 * @property groupContainerColor Slightly elevated card fill inside menu groups.
 * @property quickTileContainerColor Tonal squircle fill for quick-search, library, and nav tiles.
 * @property borderColor Crisp subtle accent outline shared by Canover sheet and button tiles.
 * @property handleColor Accent-tinted sheet drag handle color.
 */
internal data class CanoverMenuChromeStyle(
    val sheetContainerColor: Color,
    val groupContainerColor: Color,
    val quickTileContainerColor: Color,
    val borderColor: Color,
    val handleColor: Color,
)

/** Applies the selected Canover accent as a quiet tint on browser chrome surfaces. */
internal fun ColorScheme.withCanoverChromeTint(): ColorScheme =
    copy(surfaceContainerHighest = lerp(surfaceContainerHighest, primary, CHROME_ACCENT_TINT))

/**
 * Applies the stronger release-UI Canover accent tint on the address pill and capsule chrome
 * while preserving readable foreground text roles.
 */
internal fun ColorScheme.withCanoverReleaseChromeTint(): ColorScheme =
    copy(surfaceContainerHighest = lerp(surfaceContainerHighest, primary, RELEASE_CHROME_ACCENT_TINT))

/** Derives floating capsule colors from this [ColorScheme] without changing text roles. */
internal fun ColorScheme.canoverChromeCapsuleStyle(): CanoverChromeCapsuleStyle {
    val isDark = surface.luminance() < DARK_SURFACE_LUMINANCE_THRESHOLD
    val tintedSurface = lerp(surfaceContainerHigh, primary, CAPSULE_CONTAINER_ACCENT_TINT)
    return CanoverChromeCapsuleStyle(
        containerColor = tintedSurface.copy(alpha = CAPSULE_CONTAINER_ALPHA),
        borderColor = primary.copy(alpha = if (isDark) CAPSULE_BORDER_ALPHA_DARK else CAPSULE_BORDER_ALPHA_LIGHT),
        focusedBorderColor = primary.copy(alpha = CAPSULE_FOCUSED_BORDER_ALPHA),
        atmosphericGlowColor = primary.copy(alpha = if (isDark) GLOW_ALPHA_DARK else GLOW_ALPHA_LIGHT),
    )
}

/** Derives docked full-width toolbar background and top hairline colors from this [ColorScheme]. */
internal fun ColorScheme.canoverDockedToolbarStyle(): CanoverDockedToolbarStyle {
    val isDark = surface.luminance() < DARK_SURFACE_LUMINANCE_THRESHOLD
    return CanoverDockedToolbarStyle(
        containerColor = lerp(surface, primary, DOCKED_BAR_ACCENT_TINT),
        dividerColor = primary.copy(alpha = if (isDark) DOCKED_DIVIDER_ALPHA_DARK else DOCKED_DIVIDER_ALPHA_LIGHT),
    )
}

/** Derives compact Opera-GX / Arc-inspired menu sheet surface and tile tokens from this [ColorScheme]. */
internal fun ColorScheme.canoverMenuChromeStyle(): CanoverMenuChromeStyle {
    val isDark = surface.luminance() < DARK_SURFACE_LUMINANCE_THRESHOLD
    return CanoverMenuChromeStyle(
        sheetContainerColor = lerp(surfaceContainerLow, primary, MENU_SHEET_ACCENT_TINT),
        groupContainerColor = lerp(surfaceContainer, primary, MENU_GROUP_ACCENT_TINT),
        quickTileContainerColor = lerp(surfaceContainerHigh, primary, MENU_TILE_ACCENT_TINT),
        borderColor = primary.copy(alpha = if (isDark) MENU_BORDER_ALPHA_DARK else MENU_BORDER_ALPHA_LIGHT),
        handleColor = primary.copy(alpha = MENU_HANDLE_ALPHA),
    )
}

private const val CHROME_ACCENT_TINT = 0.06f
private const val RELEASE_CHROME_ACCENT_TINT = 0.14f
private const val CAPSULE_CONTAINER_ACCENT_TINT = 0.08f
private const val CAPSULE_CONTAINER_ALPHA = 0.94f
private const val CAPSULE_BORDER_ALPHA_LIGHT = 0.36f
private const val CAPSULE_BORDER_ALPHA_DARK = 0.52f
private const val CAPSULE_FOCUSED_BORDER_ALPHA = 0.88f
private const val DOCKED_BAR_ACCENT_TINT = 0.045f
private const val DOCKED_DIVIDER_ALPHA_LIGHT = 0.22f
private const val DOCKED_DIVIDER_ALPHA_DARK = 0.34f
private const val MENU_SHEET_ACCENT_TINT = 0.055f
private const val MENU_GROUP_ACCENT_TINT = 0.04f
private const val MENU_TILE_ACCENT_TINT = 0.095f
private const val MENU_BORDER_ALPHA_LIGHT = 0.22f
private const val MENU_BORDER_ALPHA_DARK = 0.34f
private const val MENU_HANDLE_ALPHA = 0.44f
private const val GLOW_ALPHA_LIGHT = 0.16f
private const val GLOW_ALPHA_DARK = 0.22f
private const val DARK_SURFACE_LUMINANCE_THRESHOLD = 0.5f
