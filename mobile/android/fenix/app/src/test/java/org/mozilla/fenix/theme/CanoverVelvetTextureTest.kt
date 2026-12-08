/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CanoverVelvetTextureTest {

    @Test
    fun `only VELVET base theme enables velvet texture`() {
        assertTrue(FenixBaseTheme.VELVET.hasVelvetTexture)
        FenixBaseTheme.entries
            .filter { it != FenixBaseTheme.VELVET }
            .forEach { theme ->
                assertFalse("Expected ${theme.name} not to enable velvet texture", theme.hasVelvetTexture)
            }
    }

    @Test
    fun `velvet pattern is bounded, deterministic, and seamless across tile edges`() {
        val a = sampleVelvetPattern(u = 0.25f, v = 0.75f, pixelX = 64, pixelY = 192)
        val b = sampleVelvetPattern(u = 0.25f, v = 0.75f, pixelX = 64, pixelY = 192)
        assertEquals(a, b, 0f)
        assertTrue(a in -1f..1f)

        val edgeLeft = sampleVelvetPattern(u = 0f, v = 0.4f, pixelX = 0, pixelY = 100)
        val edgeRightWrap = sampleVelvetPattern(u = 1f, v = 0.4f, pixelX = 0, pixelY = 100)
        assertTrue(abs(edgeLeft - edgeRightWrap) < 1e-5f)
    }

    @Test
    fun `velvet overlay bitmap is subtle and non-uniform`() {
        val bitmap = createVelvetOverlayBitmap(sizePx = 64)
        assertEquals(64, bitmap.width)
        assertEquals(64, bitmap.height)

        var maxAlpha = 0
        val distinctPixels = HashSet<Int>()
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val argb = bitmap.getPixel(x, y)
                distinctPixels.add(argb)
                val alpha = Color.alpha(argb)
                if (alpha > maxAlpha) maxAlpha = alpha
            }
        }

        assertTrue("Expected subtle non-zero texture variation", distinctPixels.size > 8)
        assertTrue("Expected subtle alpha (< 25% opaque) but got $maxAlpha", maxAlpha in 1..64)
    }

    @Test
    fun `random velvet patches are spread across bounds and vary with seed`() {
        val patchesA = generateRandomVelvetPatches(
            widthPx = 1200f,
            heightPx = 1920f,
            density = 2f,
            intensity = 1f,
            seed = 1001,
        )
        val patchesB = generateRandomVelvetPatches(
            widthPx = 1200f,
            heightPx = 1920f,
            density = 2f,
            intensity = 1f,
            seed = 2002,
        )

        assertTrue(patchesA.size in 16..34)
        assertTrue(patchesA != patchesB)
        assertTrue(patchesA.all { it.centerX in 0f..1200f && it.centerY in 0f..1920f && it.radius > 0f })
    }

    @Test
    fun `velvet background drawable handles empty and non-empty bounds`() {
        val drawable = CanoverVelvetBackgroundDrawable(baseColor = 0xFF28070D.toInt(), density = 2f)
        val canvas = Canvas()
        drawable.bounds = Rect(0, 0, 0, 0)
        drawable.draw(canvas)

        drawable.bounds = Rect(0, 0, 120, 80)
        drawable.draw(canvas)
    }
}
