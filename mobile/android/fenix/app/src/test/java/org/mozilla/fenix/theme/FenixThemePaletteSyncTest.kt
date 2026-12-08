/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.content.res.Resources
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.R as MaterialR
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Guards against drift (`T-02`) between Compose [FenixBaseTheme.neutralTones] tokens in Kotlin
 * and XML `<style name="NormalTheme.*">` / `colors.xml` theme attributes used by Android Views.
 */
@RunWith(AndroidJUnit4::class)
class FenixThemePaletteSyncTest {

    @Test
    fun `xml NormalTheme attributes match Compose neutralTones for every themed base theme`() {
        val themedBaseThemes = FenixBaseTheme.entries.filter { it.neutralTones != null }
        assertEquals(
            setOf(
                FenixBaseTheme.DARK,
                FenixBaseTheme.SEPIA,
                FenixBaseTheme.SEPIA_DARKER,
                FenixBaseTheme.AQUA,
                FenixBaseTheme.AQUA_DARK,
                FenixBaseTheme.MIDNIGHT,
                FenixBaseTheme.VELVET,
                FenixBaseTheme.ASTRO_STARDUST,
                FenixBaseTheme.MOSS,
                FenixBaseTheme.SILVER_PURPLE,
            ),
            themedBaseThemes.toSet(),
        )

        themedBaseThemes.forEach { baseTheme ->
            val tones = requireNotNull(baseTheme.neutralTones)
            val themedContext = ContextThemeWrapper(testContext, baseTheme.normalStyleRes)
            val theme = themedContext.theme
            val label = "FenixBaseTheme.${baseTheme.name}"

            val expectedWindowBackground =
                if (baseTheme == FenixBaseTheme.DARK || baseTheme == FenixBaseTheme.VELVET) {
                    tones.background
                } else {
                    tones.surface
                }
            assertThemeColor("$label android:windowBackground", theme, android.R.attr.windowBackground, expectedWindowBackground)

            assertThemeColor("$label android:colorBackground", theme, android.R.attr.colorBackground, tones.background)
            assertThemeColor("$label colorOnBackground", theme, MaterialR.attr.colorOnBackground, tones.onBackground)
            assertThemeColor("$label colorSurface", theme, MaterialR.attr.colorSurface, tones.surface)
            assertThemeColor("$label colorOnSurface", theme, MaterialR.attr.colorOnSurface, tones.onSurface)
            assertThemeColor("$label colorSurfaceVariant", theme, MaterialR.attr.colorSurfaceVariant, tones.surfaceVariant)
            assertThemeColor("$label colorOnSurfaceVariant", theme, MaterialR.attr.colorOnSurfaceVariant, tones.onSurfaceVariant)
            assertThemeColor("$label colorSurfaceDim", theme, MaterialR.attr.colorSurfaceDim, tones.surfaceDim)
            assertThemeColor("$label colorSurfaceBright", theme, MaterialR.attr.colorSurfaceBright, tones.surfaceBright)
            assertThemeColor("$label colorSurfaceContainerLowest", theme, MaterialR.attr.colorSurfaceContainerLowest, tones.surfaceContainerLowest)
            assertThemeColor("$label colorSurfaceContainerLow", theme, MaterialR.attr.colorSurfaceContainerLow, tones.surfaceContainerLow)
            assertThemeColor("$label colorSurfaceContainer", theme, MaterialR.attr.colorSurfaceContainer, tones.surfaceContainer)
            assertThemeColor("$label colorSurfaceContainerHigh", theme, MaterialR.attr.colorSurfaceContainerHigh, tones.surfaceContainerHigh)
            assertThemeColor("$label colorSurfaceContainerHighest", theme, MaterialR.attr.colorSurfaceContainerHighest, tones.surfaceContainerHighest)
            assertThemeColor("$label colorOutline", theme, MaterialR.attr.colorOutline, tones.outline)
            assertThemeColor("$label colorOutlineVariant", theme, MaterialR.attr.colorOutlineVariant, tones.outlineVariant)
            assertThemeColor("$label colorSurfaceInverse", theme, MaterialR.attr.colorSurfaceInverse, tones.inverseSurface)
            assertThemeColor("$label colorOnSurfaceInverse", theme, MaterialR.attr.colorOnSurfaceInverse, tones.inverseOnSurface)
        }
    }

    private fun assertThemeColor(
        label: String,
        theme: Resources.Theme,
        attrRes: Int,
        expectedColor: Color,
    ) {
        val typedValue = TypedValue()
        val resolved = theme.resolveAttribute(attrRes, typedValue, true)
        assertTrue("Expected attribute $label to resolve in theme", resolved)
        val actualArgb =
            if (typedValue.resourceId != 0) {
                testContext.getColor(typedValue.resourceId)
            } else {
                typedValue.data
            }
        assertEquals(
            "XML/Compose drift for $label (expected #${Integer.toHexString(expectedColor.toArgb())}, got #${Integer.toHexString(actualArgb)})",
            expectedColor.toArgb(),
            actualArgb,
        )
    }
}
