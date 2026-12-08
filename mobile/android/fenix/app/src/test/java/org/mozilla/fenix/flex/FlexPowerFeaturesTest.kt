/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex

import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.flex.data.FlexNewTabStore
import org.mozilla.fenix.flex.data.FlexWallpaperType
import org.mozilla.fenix.flex.theme.FlexKustomTheme
import org.mozilla.fenix.flex.theme.FlexKustomThemeStore
import org.mozilla.fenix.flex.userscripts.FlexUserscript
import org.mozilla.fenix.flex.userscripts.FlexUserscriptStore

@RunWith(AndroidJUnit4::class)
class FlexPowerFeaturesTest {

    @Before
    fun setUp() {
        testContext.getSharedPreferences(FlexKustomThemeStore.PREFS_NAME, 0).edit().clear().commit()
        testContext.getSharedPreferences(FlexUserscriptStore.PREFS_NAME, 0).edit().clear().commit()
        testContext.getSharedPreferences(FlexNewTabStore.PREFS_NAME, 0).edit().clear().commit()
    }

    @Test
    fun `kustom themes parse CSS declarations and persist cleanly`() {
        val store = FlexKustomThemeStore(testContext)
        val theme = FlexKustomTheme(
            id = "kt-1",
            name = "Midnight Grain",
            primaryHex = "#FF5500",
            surfaceHex = "#181820",
            backgroundHex = "#101014",
            codeAttributes = """
                /* Canover Flex CSS theme */
                :root {
                    texture: grain;
                    intensity: 35%;
                    border-radius: 24px;
                    accent-color: #00E5FF;
                }
            """.trimIndent(),
        )
        val revBefore = FlexKustomThemeStore.themeRevision.intValue
        store.save(theme)
        store.activeThemeId = theme.id
        assertTrue(FlexKustomThemeStore.themeRevision.intValue >= revBefore + 2)

        val resolvedArgb = FlexKustomThemeStore.resolveArgbColors(theme)
        assertEquals(0xFF00E5FF.toInt(), resolvedArgb.primaryArgb)
        assertEquals(0xFF181820.toInt(), resolvedArgb.surfaceArgb)
        assertEquals(0xFF101014.toInt(), resolvedArgb.backgroundArgb)
        assertEquals("grain", resolvedArgb.texture)

        // Verify XML Settings widgets (buttons, radios, checkboxes, titles, summaries) receive Kustom colors
        val container = android.widget.LinearLayout(testContext)
        val btn = android.widget.Button(testContext)
        val radio = android.widget.RadioButton(testContext)
        val check = android.widget.CheckBox(testContext)
        val summary = android.widget.TextView(testContext).apply { id = android.R.id.summary }
        container.addView(btn)
        container.addView(radio)
        container.addView(check)
        container.addView(summary)
        org.mozilla.fenix.flex.theme.FlexKustomXmlApplier.applyToViewTree(container, resolvedArgb)
        assertEquals(resolvedArgb.primaryArgb, btn.backgroundTintList?.defaultColor)
        assertEquals(resolvedArgb.onPrimaryArgb, btn.currentTextColor)
        assertEquals(resolvedArgb.onSurfaceArgb, radio.currentTextColor)
        assertEquals(resolvedArgb.onSurfaceArgb, check.currentTextColor)
        assertEquals(resolvedArgb.onSurfaceVariantArgb, summary.currentTextColor)

        val attrs = theme.parsedAttributes()
        assertEquals("grain", theme.cssTexture())
        assertEquals(0.35f, theme.cssTextureIntensity(), 0.001f)
        assertEquals(24f, theme.cssBorderRadiusDp()!!, 0.001f)
        assertEquals("#00E5FF", attrs["accent-color"])

        val reloaded = FlexKustomThemeStore(testContext)
        assertEquals("Midnight Grain", reloaded.getActiveTheme()?.name)

        val scheme = FlexKustomThemeStore.applyToColorScheme(
            androidx.compose.material3.darkColorScheme(),
            reloaded.getActiveTheme(),
        )
        assertEquals(androidx.compose.ui.graphics.Color(0xFF00E5FF), scheme.primary)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF00E5FF), scheme.surfaceTint)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF181820), scheme.surface)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF101014), scheme.background)

        reloaded.delete(theme.id)
        assertNull(reloaded.getActiveTheme())
    }

    @Test
    fun `userscripts match wildcard URLs and respect enabled state`() {
        val store = FlexUserscriptStore(testContext)
        store.save(
            FlexUserscript(
                id = "us-1",
                name = "Global Dark",
                matchPattern = "*://*/*",
                code = "document.body.style.opacity='0.99';",
                enabled = true,
            ),
        )
        store.save(
            FlexUserscript(
                id = "us-2",
                name = "Wiki Only",
                matchPattern = "https://*.wikipedia.org/*",
                code = "console.log('wiki');",
                enabled = true,
            ),
        )

        val wikiScripts = store.scriptsForUrl("https://en.wikipedia.org/wiki/Firefox")
        assertEquals(2, wikiScripts.size)

        val otherScripts = store.scriptsForUrl("https://news.ycombinator.com/")
        assertEquals(1, otherScripts.size)
        assertEquals("us-1", otherScripts.first().id)

        // Blank pages never run userscripts
        assertTrue(store.scriptsForUrl("about:blank").isEmpty())

        store.setEnabled("us-1", false)
        assertFalse(store.scriptsForUrl("https://news.ycombinator.com/").any { it.id == "us-1" })
    }

    @Test
    fun `new tab shortcuts support local addresses and wallpaper persists web and local sources`() {
        assertTrue(FlexNewTabStore.isDirectAddress("localhost:3000"))
        assertTrue(FlexNewTabStore.isDirectAddress("192.168.1.50:8855"))
        assertTrue(FlexNewTabStore.isDirectAddress("[::1]:8080"))
        assertTrue(FlexNewTabStore.isDirectAddress("nas.local:8080"))
        assertFalse(FlexNewTabStore.isDirectAddress("canover flex browser"))

        assertEquals("http://localhost:3000", FlexNewTabStore.normalizeAddress("localhost:3000"))
        assertEquals("http://192.168.1.50:8855", FlexNewTabStore.normalizeAddress("192.168.1.50:8855"))
        assertEquals("http://[::1]:8080", FlexNewTabStore.normalizeAddress("[::1]:8080"))
        assertEquals("https://example.com", FlexNewTabStore.normalizeAddress("example.com"))
        assertEquals("http://192.168.1.50:8855/favicon.ico", FlexNewTabStore.faviconUrlFor("192.168.1.50:8855/app"))
        assertEquals("https://example.com/favicon.ico", FlexNewTabStore.faviconUrlFor("example.com/docs"))

        val store = FlexNewTabStore(testContext)
        val localShortcut = store.addShortcut("Home Lab", "192.168.1.50:8855", "🏠")
        assertEquals("http://192.168.1.50:8855", localShortcut.url)
        assertEquals("🏠", localShortcut.icon)

        val reloaded = FlexNewTabStore(testContext)
        assertEquals(1, reloaded.getShortcuts().size)
        assertEquals("Home Lab", reloaded.getShortcuts().first().name)

        reloaded.deleteShortcut(localShortcut.id)
        assertTrue(reloaded.getShortcuts().isEmpty())

        val webWp = reloaded.setWebWallpaper(
            rawUrl = "images.example.com/wall.jpg",
            zoom = 2.25f,
            offsetX = 0.35f,
            offsetY = -0.2f,
            fitMode = org.mozilla.fenix.flex.data.FlexWallpaperFitMode.FIT,
        )
        assertEquals(FlexWallpaperType.WEB_URL, webWp.type)
        assertEquals("https://images.example.com/wall.jpg", webWp.value)
        assertEquals(2.25f, webWp.zoom)
        assertEquals(0.35f, webWp.offsetX)
        assertEquals(-0.2f, webWp.offsetY)
        assertEquals(org.mozilla.fenix.flex.data.FlexWallpaperFitMode.FIT, webWp.fitMode)
        assertEquals(webWp, FlexNewTabStore(testContext).getWallpaper())

        // Verify framing clamps out-of-range and NaN values safely
        val clamped = reloaded.updateWallpaperFraming(
            zoom = Float.NaN,
            offsetX = 5.0f,
            offsetY = -9.0f,
            fitMode = org.mozilla.fenix.flex.data.FlexWallpaperFitMode.CROP,
        )
        assertEquals(1f, clamped.zoom)
        assertEquals(1f, clamped.offsetX)
        assertEquals(-1f, clamped.offsetY)
        assertEquals(org.mozilla.fenix.flex.data.FlexWallpaperFitMode.CROP, clamped.fitMode)

        val cleared = reloaded.clearWallpaper()
        assertEquals(FlexWallpaperType.NONE, cleared.type)
        assertFalse(cleared.isSet)
    }
}
