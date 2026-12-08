/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeBackgroundLayerTest {

    @Test
    fun `private mode allows custom neutral themes and custom wallpapers to override private background`() {
        assertEquals(
            HomeBackgroundLayer.PRIVATE,
            resolveHomeBackgroundLayer(
                isPrivateMode = true,
                hasCustomNeutralPalette = false,
                hasCustomWallpaper = false,
            ),
        )
        assertEquals(
            HomeBackgroundLayer.CUSTOM_NEUTRAL_ONLY,
            resolveHomeBackgroundLayer(
                isPrivateMode = true,
                hasCustomNeutralPalette = true,
                hasCustomWallpaper = false,
            ),
        )
        assertEquals(
            HomeBackgroundLayer.CUSTOM_IMAGE_ONLY,
            resolveHomeBackgroundLayer(
                isPrivateMode = true,
                hasCustomNeutralPalette = false,
                hasCustomWallpaper = true,
            ),
        )
        assertEquals(
            HomeBackgroundLayer.CUSTOM_NEUTRAL_WITH_IMAGE,
            resolveHomeBackgroundLayer(
                isPrivateMode = true,
                hasCustomNeutralPalette = true,
                hasCustomWallpaper = true,
            ),
        )
    }

    @Test
    fun `custom neutral theme suppresses mozilla wallpaper unless custom image is explicitly selected`() {
        assertEquals(
            HomeBackgroundLayer.CUSTOM_NEUTRAL_ONLY,
            resolveHomeBackgroundLayer(
                isPrivateMode = false,
                hasCustomNeutralPalette = true,
                hasCustomWallpaper = false,
            ),
        )
        assertEquals(
            HomeBackgroundLayer.CUSTOM_NEUTRAL_WITH_IMAGE,
            resolveHomeBackgroundLayer(
                isPrivateMode = false,
                hasCustomNeutralPalette = true,
                hasCustomWallpaper = true,
            ),
        )
    }

    @Test
    fun `stock theme renders custom image when set or falls back to mozilla wallpaper`() {
        assertEquals(
            HomeBackgroundLayer.CUSTOM_IMAGE_ONLY,
            resolveHomeBackgroundLayer(
                isPrivateMode = false,
                hasCustomNeutralPalette = false,
                hasCustomWallpaper = true,
            ),
        )
        assertEquals(
            HomeBackgroundLayer.MOZILLA_WALLPAPER,
            resolveHomeBackgroundLayer(
                isPrivateMode = false,
                hasCustomNeutralPalette = false,
                hasCustomWallpaper = false,
            ),
        )
    }
}
