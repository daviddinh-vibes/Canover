/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CanoverStardustTest {

    @Test
    fun `forEachClusteredButtonDot emits 1px vibrant gradient dots compacted around button`() {
        val width = 200f
        val height = 80f
        val margin = 36f
        val astroColors = mutableListOf<Int>()
        val astroRadii = mutableListOf<Float>()
        val astroEdgeCounts = intArrayOf(0, 0) // [nearEdge, outerHalf]

        forEachClusteredButtonDot(
            widthPx = width,
            heightPx = height,
            marginPx = margin,
            density = 2f,
            variant = StardustVariant.ASTRO,
            densityBoost = 1.2f,
            seed = 312,
        ) { x, y, radiusPx, argb ->
            astroColors += argb
            astroRadii += radiusPx
            val dx = maxOf(0f, -x, x - width)
            val dy = maxOf(0f, -y, y - height)
            val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
            assertTrue("Expected dot inside cluster margin ($margin), got $dist", dist <= margin)
            if (dist <= margin * 0.5f) {
                astroEdgeCounts[0]++
            } else {
                astroEdgeCounts[1]++
            }
        }

        assertTrue("Expected Light Stardust cluster to emit dots", astroColors.isNotEmpty())
        assertTrue(
            "Expected compacted clustering closer to button edge (${astroEdgeCounts[0]} near vs ${astroEdgeCounts[1]} outer)",
            astroEdgeCounts[0] > astroEdgeCounts[1],
        )
        assertTrue(
            "Expected only ~1px dots (radius <= 0.9f px), got max=${astroRadii.maxOrNull()}",
            astroRadii.all { it in 0.5f..0.9f },
        )

        // Verify vibrant high-chroma blue -> violet/purple -> red gradient variance across the cluster.
        val hsv = FloatArray(3)
        val distinctHueBuckets = mutableSetOf<Int>()
        astroColors.forEach { argb ->
            Color.colorToHSV(argb, hsv)
            assertTrue("Expected vibrant high-saturation dot, got sat=${hsv[1]}", hsv[1] >= 0.7f)
            distinctHueBuckets += (hsv[0] / 25f).toInt()
        }
        assertTrue("Expected wide vibrant gradient variance (>= 4 hue buckets), got $distinctHueBuckets", distinctHueBuckets.size >= 4)
    }

    @Test
    fun `sampleStardustGradientArgb spans blue purple and red continuously with full saturation`() {
        val blue = sampleStardustGradientArgb(0.0f, StardustVariant.ASTRO)
        val purple = sampleStardustGradientArgb(0.62f, StardustVariant.ASTRO)
        val red = sampleStardustGradientArgb(1.0f, StardustVariant.ASTRO)

        assertTrue(Color.blue(blue) > Color.red(blue))
        assertTrue(Color.red(purple) > 120 && Color.blue(purple) > 200)
        assertTrue(Color.red(red) > Color.blue(red))
    }

    @Test
    fun `forEachClusteredButtonDot respects elliptical horizontal and vertical scatter bounds`() {
        val width = 200f
        val height = 80f
        val marginX = 68f
        val marginY = 14f
        var maxAboveBelow = 0f
        var maxLeftRight = 0f
        var count = 0

        forEachClusteredButtonDot(
            widthPx = width,
            heightPx = height,
            marginPx = marginX,
            density = 2f,
            variant = StardustVariant.ASTRO,
            densityBoost = 1.45f,
            seed = 311,
            verticalMarginPx = marginY,
        ) { x, y, _, _ ->
            count++
            maxLeftRight = maxOf(maxLeftRight, -x, x - width)
            maxAboveBelow = maxOf(maxAboveBelow, -y, y - height)
            assertTrue("Expected x within horizontal margin ($marginX)", x in -marginX..(width + marginX))
            assertTrue("Expected y within vertical margin ($marginY)", y in -marginY..(height + marginY))
        }

        assertTrue("Expected elliptical scatter to emit dots", count > 0)
        assertTrue("Expected horizontal scatter ($maxLeftRight) wider than vertical limit ($marginY)", maxLeftRight > marginY)
        assertTrue("Expected vertical scatter bounded to $marginY, got $maxAboveBelow", maxAboveBelow <= marginY)
    }

    @Test
    fun `forEachClusteredButtonDot emits nothing for empty bounds or zero margin`() {
        var count = 0
        forEachClusteredButtonDot(0f, 80f, 32f, 2f, StardustVariant.ASTRO, 1f, 0) { _, _, _, _ -> count++ }
        forEachClusteredButtonDot(200f, 0f, 32f, 2f, StardustVariant.ASTRO, 1f, 0) { _, _, _, _ -> count++ }
        forEachClusteredButtonDot(200f, 80f, 0f, 2f, StardustVariant.ASTRO, 1f, 0) { _, _, _, _ -> count++ }
        assertEquals(0, count)
    }

    @Test
    fun `forEachTopRightCornerDot clamps tightly to top right corner with full saturation`() {
        val width = 800f
        val height = 600f
        val rx = 180f
        val ry = 160f
        var tightCount = 0
        var outerCount = 0
        val hsv = FloatArray(3)
        val distinctHueBuckets = mutableSetOf<Int>()

        forEachTopRightCornerDot(
            widthPx = width,
            heightPx = height,
            radiusXPx = rx,
            radiusYPx = ry,
            density = 2f,
            variant = StardustVariant.ASTRO,
            densityBoost = 1.8f,
            seed = 601,
        ) { x, y, _, argb ->
            val dx = width - x
            val l1Dist = (dx / rx) + (y / ry)
            assertTrue("Expected dot inside [width - rx, width), got x=$x", x in (width - rx)..width)
            assertTrue("Expected dot inside [0, ry), got y=$y", y in 0f..ry)
            assertTrue("Expected mostly-triangular distance <= 1.07f, got $l1Dist", l1Dist <= 1.07f)
            if (l1Dist <= 0.5f) tightCount++ else outerCount++
            Color.colorToHSV(argb, hsv)
            assertTrue("Expected pure 100%-saturated dot, got sat=${hsv[1]}", hsv[1] >= 0.99f)
            distinctHueBuckets += (hsv[0] / 25f).toInt()
        }

        assertTrue("Expected tight corner dots > 0", tightCount > 0)
        assertTrue("Expected tight corner clump ($tightCount) denser than outer skirt ($outerCount)", tightCount > outerCount)
        assertTrue("Expected pure red/blue/purple hue spread, got $distinctHueBuckets", distinctHueBuckets.size >= 4)
    }

    @Test
    fun `forEachScatteredBackgroundDot is scarce on Light Stardust and very slight on toolbars`() {
        val width = 1200f
        val height = 1920f
        val astroDots = mutableListOf<Int>()
        forEachScatteredBackgroundDot(
            widthPx = width,
            heightPx = height,
            density = 1.75f,
            variant = StardustVariant.ASTRO,
            densityBoost = 1.0f,
            seed = 701,
        ) { _, _, _, argb ->
            astroDots += argb
        }

        val toolbarDots = mutableListOf<Int>()
        forEachScatteredBackgroundDot(
            widthPx = width,
            heightPx = 98f,
            density = 1.75f,
            variant = StardustVariant.ASTRO,
            densityBoost = 0.22f,
            seed = 702,
        ) { _, _, _, argb ->
            toolbarDots += argb
        }

        assertTrue("Expected scattered Light Stardust background dots, got ${astroDots.size}", astroDots.size in 1200..2800)
        assertTrue("Expected toolbar dust to be very slight (<= 40 dots), got ${toolbarDots.size}", toolbarDots.size <= 40)
    }

    @Test
    fun `stardustDotSizePx uses at least 1px dots for Light Stardust`() {
        assertEquals(1.25f, stardustDotSizePx(StardustVariant.ASTRO))
    }
}
