/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.BuildConfig
import org.mozilla.fenix.e2e.CANOVER_TABLET_CONTENT_MAX_WIDTH_DP

internal val CANOVER_DASHBOARD_MAX_WIDTH = CANOVER_TABLET_CONTENT_MAX_WIDTH_DP.dp

/** Visual layer selection for the non-scroll Home surface background. */
internal enum class HomeBackgroundLayer {
    PRIVATE,
    CUSTOM_NEUTRAL_ONLY,
    CUSTOM_NEUTRAL_WITH_IMAGE,
    CUSTOM_IMAGE_ONLY,
    MOZILLA_WALLPAPER,
}

/**
 * Resolves the Home background layer precedence (`T-03`):
 * - Custom Canover neutral themes own the base fill; an explicit custom-theme image layers on top,
 *   while Mozilla wallpapers are suppressed (including in private mode).
 * - Stock themes render an explicit custom image if set, falling back to the private background in
 *   private mode or the selected Mozilla wallpaper in normal mode.
 */
internal fun resolveHomeBackgroundLayer(
    isPrivateMode: Boolean,
    hasCustomNeutralPalette: Boolean,
    hasCustomWallpaper: Boolean,
): HomeBackgroundLayer =
    when {
        hasCustomNeutralPalette && hasCustomWallpaper ->
            HomeBackgroundLayer.CUSTOM_NEUTRAL_WITH_IMAGE
        hasCustomNeutralPalette -> HomeBackgroundLayer.CUSTOM_NEUTRAL_ONLY
        hasCustomWallpaper -> HomeBackgroundLayer.CUSTOM_IMAGE_ONLY
        isPrivateMode -> HomeBackgroundLayer.PRIVATE
        else -> HomeBackgroundLayer.MOZILLA_WALLPAPER
    }

/** Constrains dashboard columns to a centered tablet width in release builds. */
internal fun Modifier.canoverDashboardMaxWidth(): Modifier =
    if (BuildConfig.CANOVER_FINAL_UI) {
        widthIn(max = CANOVER_DASHBOARD_MAX_WIDTH)
    } else {
        this
    }
