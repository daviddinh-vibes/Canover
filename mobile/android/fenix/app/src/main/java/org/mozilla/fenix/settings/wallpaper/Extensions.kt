/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.wallpaper

import org.mozilla.fenix.wallpapers.Wallpaper

/**
 * Groups the local Canover wallpapers for display.
 *
 * Remote Mozilla/Firefox wallpaper collections are intentionally excluded from this fork: they
 * contain Mozilla-branded artwork, and Mozilla's trademark guidelines do not permit using the
 * Firefox marks in a modified product's visuals.
 */
fun List<Wallpaper>.groupByDisplayableCollection(): Map<Wallpaper.Collection, List<Wallpaper>> =
    filter { it.collection == Wallpaper.DefaultCollection }
        .groupBy { Wallpaper.ClassicFirefoxCollection }
        .map { (collection, wallpapers) ->
            collection to wallpapers.filter { it.thumbnailFileState == Wallpaper.ImageFileState.Downloaded }
        }
        .toMap()

/** Returns only the local Canover wallpapers for onboarding; remote Firefox artwork is excluded. */
fun List<Wallpaper>.getWallpapersForOnboarding(): List<Wallpaper> =
    filter { it.collection == Wallpaper.DefaultCollection }
