/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.wallpapers.Wallpaper

class ExtensionsTest {
    private val classicCollection = getSeasonalCollection("classic-firefox")

    @Test
    fun `GIVEN default and remote wallpapers WHEN grouped by collection THEN only downloaded local default wallpapers remain`() {
        val seasonalCollection = getSeasonalCollection("finally fall")
        val classicFirefoxWallpapers = (0..2).map { generateClassicFirefoxWallpaper("firefox$it") }
        val seasonalWallpapers =
            (0..2).map { generateSeasonalWallpaper("${seasonalCollection.name}$it", seasonalCollection.name) }
        val allWallpapers = listOf(Wallpaper.Default) + classicFirefoxWallpapers + seasonalWallpapers

        val result = allWallpapers.groupByDisplayableCollection()

        assertEquals(1, result.size)
        assertEquals(listOf(Wallpaper.Default), result[Wallpaper.ClassicFirefoxCollection])
    }

    @Test
    fun `GIVEN no wallpapers but the default WHEN grouped by collection THEN the default will still be present`() {
        val result = listOf(Wallpaper.Default).groupByDisplayableCollection()

        assertEquals(1, result.size)
        assertEquals(listOf(Wallpaper.Default), result[Wallpaper.ClassicFirefoxCollection])
    }

    @Test
    fun `GIVEN local wallpapers whose thumbnails failed to download WHEN grouped by collection THEN only downloaded ones are included`() {
        val errorDefault = Wallpaper.EdgeToEdge.copy(thumbnailFileState = Wallpaper.ImageFileState.Error)
        val allWallpapers = listOf(Wallpaper.Default, errorDefault)

        val result = allWallpapers.groupByDisplayableCollection()

        assertEquals(1, result.size)
        assertEquals(listOf(Wallpaper.Default), result[Wallpaper.ClassicFirefoxCollection])
    }

    @Test
    fun `GIVEN only remote seasonal and classic firefox wallpapers WHEN grouped by collection THEN result is empty`() {
        val seasonalCollection = getSeasonalCollection("finally fall")
        val remoteWallpapers =
            (0..2).map { generateClassicFirefoxWallpaper("firefox$it") } +
                (0..2).map { generateSeasonalWallpaper("${seasonalCollection.name}$it", seasonalCollection.name) }

        val result = remoteWallpapers.groupByDisplayableCollection()

        assertTrue(result.isEmpty())
    }

    @Test
    fun `GIVEN default edge-to-edge and remote wallpapers WHEN fetched for onboarding THEN only local default collection items remain in order`() {
        val seasonalCollectionName = "finally fall"
        val seasonalWallpapers =
            (0..2).map { generateSeasonalWallpaper("${seasonalCollectionName}$it", seasonalCollectionName) }
        val classicFirefoxWallpapers = (0..2).map { generateClassicFirefoxWallpaper("firefox$it") }
        val allWallpapers =
            listOf(Wallpaper.EdgeToEdge, Wallpaper.Default) + classicFirefoxWallpapers + seasonalWallpapers

        val result = allWallpapers.getWallpapersForOnboarding()

        assertEquals(listOf(Wallpaper.EdgeToEdge, Wallpaper.Default), result)
    }

    @Test
    fun `GIVEN edge-to-edge is not in available wallpapers WHEN fetched for onboarding THEN edge-to-edge is not in result`() {
        val seasonalCollectionName = "finally fall"
        val seasonalWallpapers =
            (0..2).map { generateSeasonalWallpaper("${seasonalCollectionName}$it", seasonalCollectionName) }
        val classicFirefoxWallpapers = (0..2).map { generateClassicFirefoxWallpaper("firefox$it") }
        val allWallpapers = listOf(Wallpaper.Default) + classicFirefoxWallpapers + seasonalWallpapers

        val result = allWallpapers.getWallpapersForOnboarding()

        assertEquals(listOf(Wallpaper.Default), result)
    }

    private fun generateClassicFirefoxWallpaper(name: String) =
        Wallpaper(
            name = name,
            textColor = 0L,
            cardColorLight = 0L,
            cardColorDark = 0L,
            thumbnailFileState = Wallpaper.ImageFileState.Downloaded,
            assetsFileState = Wallpaper.ImageFileState.Downloaded,
            collection = classicCollection,
        )

    private fun getSeasonalCollection(name: String) =
        Wallpaper.Collection(
            name = name,
            heading = null,
            description = null,
            learnMoreUrl = null,
            availableLocales = null,
            startDate = null,
            endDate = null,
        )

    private fun generateSeasonalWallpaper(
        wallpaperName: String,
        collectionName: String,
        thumbnailState: Wallpaper.ImageFileState = Wallpaper.ImageFileState.Downloaded,
    ) =
        Wallpaper(
            name = wallpaperName,
            textColor = 0L,
            cardColorLight = 0L,
            cardColorDark = 0L,
            thumbnailFileState = thumbnailState,
            assetsFileState = Wallpaper.ImageFileState.Downloaded,
            collection = getSeasonalCollection(collectionName),
        )
}
