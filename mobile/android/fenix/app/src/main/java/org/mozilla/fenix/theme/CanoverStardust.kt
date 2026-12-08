/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Visual variant for Canover's Arc-Search-inspired stardust theme (`Light Stardust`). It scatters
 * scarce 1px vibrant gradient micro-dots across backgrounds and settings panels (and very lightly
 * on toolbars, never inside buttons).
 */
enum class StardustVariant(
    val isDark: Boolean,
    val densityMultiplier: Float,
    internal val minAlpha: Float,
    internal val maxAlpha: Float,
) {
    ASTRO(
        isDark = false,
        densityMultiplier = 1.0f,
        minAlpha = 1.0f,
        maxAlpha = 1.0f,
    ),
}

/** Provides the active [StardustVariant] across Compose UI chrome, or `null` for non-stardust themes. */
val LocalCanoverStardust = staticCompositionLocalOf<StardustVariant?> { null }

@Volatile
private var sessionStardustSeed: Int = Random.nextInt()

private val stardustEpochState = androidx.compose.runtime.mutableIntStateOf(0)

/** Randomises all procedural Stardust background, cluster, and corner micro-dot patterns. */
internal fun randomizeStardustPattern() {
    var nextSeed = Random.nextInt()
    if (nextSeed == sessionStardustSeed) {
        nextSeed = sessionStardustSeed xor 0x5A5A5A5A
    }
    sessionStardustSeed = nextSeed
    stardustEpochState.intValue += 1
}

private const val CLUSTER_CELL_SIZE_DP = 16f
private const val CANDIDATES_PER_CLUSTER_CELL = 12
private const val CORNER_CELL_SIZE_DP = 3.5f
private const val CANDIDATES_PER_CORNER_CELL = 12
private const val BACKGROUND_CELL_SIZE_DP = 16f
private const val CANDIDATES_PER_BACKGROUND_CELL = 1

// Discrete 100%-saturated pure blue, pure purple, and true-red stops (no cyan, no magenta/pink, no RGB mud).
private val ASTRO_VIBRANT_STOPS = intArrayOf(
    0xFF0048FF.toInt(), // Pure Cobalt Blue
    0xFF0022FF.toInt(), // Pure Royal Blue
    0xFF0000FF.toInt(), // Pure Primary Blue
    0xFF4400FF.toInt(), // Pure Electric Indigo
    0xFF6A00FF.toInt(), // Pure Deep Violet
    0xFF8800FF.toInt(), // Pure Purple
    0xFFFF0000.toInt(), // Pure Red
    0xFFFF0A00.toInt(), // Pure Scarlet Red
    0xFFFF0000.toInt(), // Pure Red
)

internal fun StardustVariant.gradientStops(): IntArray = ASTRO_VIBRANT_STOPS

/**
 * Selects a pure 100%-vibrant color directly from [StardustVariant.gradientStops] at [fraction]
 * without muddy RGB interpolation.
 */
internal fun sampleStardustGradientArgb(
    fraction: Float,
    variant: StardustVariant,
    alphaByte: Int = 255,
): Int {
    val stops = variant.gradientStops()
    val clamped = fraction.coerceIn(0f, 1f)
    val idx = (clamped * (stops.size - 1)).roundToInt().coerceIn(0, stops.size - 1)
    return ColorUtils.setAlphaComponent(stops[idx], alphaByte.coerceIn(0, 255))
}

/**
 * Emits deterministic 1px vibrant gradient micro-dots scattered around a component box
 * `[0..widthPx, 0..heightPx]` with elliptical rounded-corner SDF falloff over [marginPx] and
 * [verticalMarginPx].
 */
internal inline fun forEachClusteredButtonDot(
    widthPx: Float,
    heightPx: Float,
    marginPx: Float,
    density: Float,
    variant: StardustVariant,
    densityBoost: Float = 1f,
    seed: Int = 0,
    verticalMarginPx: Float = marginPx,
    onDot: (x: Float, y: Float, radiusPx: Float, argbColor: Int) -> Unit,
) {
    if (widthPx <= 0f || heightPx <= 0f || marginPx <= 0f || verticalMarginPx <= 0f || densityBoost <= 0f) {
        return
    }
    val cellPx = CLUSTER_CELL_SIZE_DP * density
    if (cellPx <= 0f) return

    val minX = -marginPx
    val minY = -verticalMarginPx
    val maxX = widthPx + marginPx
    val maxY = heightPx + verticalMarginPx
    val cols = ceil((maxX - minX) / cellPx).toInt().coerceAtLeast(1)
    val rows = ceil((maxY - minY) / cellPx).toInt().coerceAtLeast(1)
    val boost = densityBoost.coerceIn(0.2f, 2.0f)
    val avgMargin = (marginPx + verticalMarginPx) * 0.5f

    for (gy in 0 until rows) {
        val baseY = minY + gy * cellPx
        for (gx in 0 until cols) {
            val baseX = minX + gx * cellPx
            for (slot in 0 until CANDIDATES_PER_CLUSTER_CELL) {
                val h1 = hashCell(gx, gy, slot, seed)
                val fx = (((h1 ushr 8) and 0x3FF) / 1024f)
                val fy = (((h1 ushr 18) and 0x3FF) / 1024f)
                val px = baseX + fx * cellPx
                val py = baseY + fy * cellPx
                if (px < minX || px > maxX || py < minY || py > maxY) continue

                val cornerR = minOf(widthPx, heightPx) * 0.35f
                val innerHalfW = (widthPx * 0.5f - cornerR).coerceAtLeast(0f)
                val innerHalfH = (heightPx * 0.5f - cornerR).coerceAtLeast(0f)
                val qx = kotlin.math.abs(px - widthPx * 0.5f) - innerHalfW
                val qy = kotlin.math.abs(py - heightPx * 0.5f) - innerHalfH
                val rx = max(qx, 0f)
                val ry = max(qy, 0f)
                val rawDist = kotlin.math.hypot(rx.toDouble(), ry.toDouble()).toFloat()
                val outsidePx = (rawDist - cornerR).coerceAtLeast(0f)
                val normDist =
                    if (outsidePx <= 0f || rawDist <= 0f) {
                        0f
                    } else {
                        val ux = rx / rawDist
                        val uy = ry / rawDist
                        val ox = outsidePx * ux
                        val oy = outsidePx * uy
                        kotlin.math.hypot((ox / marginPx).toDouble(), (oy / verticalMarginPx).toDouble())
                            .toFloat()
                    }
                // No background dust inside the element box; emit only outside the button perimeter.
                if (normDist <= 0f || normDist > 1f) continue

                val coarseBurst =
                    0.60f + 0.80f * (((hashCell(gx shr 1, gy shr 1, 7, seed) ushr 4) and 0xFF) / 255f)
                val tEdge = 1f - normDist
                val probability = tEdge * 0.48f * coarseBurst * variant.densityMultiplier * boost

                val gate = (h1 and 0xFF) / 255f
                if (gate >= probability) continue

                val h2 = hashCell(gx xor 0x517CC1B7, gy xor 0x3C6EF372, slot, seed + 17)
                val dotArgb = computeStardustDotArgb(px, py, avgMargin * 5f, h2, variant)
                val radiusPx = 0.70f + ((h2 ushr 16) and 0x3) * 0.06f

                onDot(
                    px,
                    py,
                    radiusPx,
                    dotArgb,
                )
            }
        }
    }
}

/**
 * Emits plenty of deterministic 1px vibrant micro-dots tightly clumped at the top-right corner
 * `[widthPx - radiusXPx .. widthPx] x [0 .. radiusYPx]` inside a box `[0..widthPx, 0..heightPx]`.
 */
internal inline fun forEachTopRightCornerDot(
    widthPx: Float,
    heightPx: Float,
    radiusXPx: Float,
    radiusYPx: Float,
    density: Float,
    variant: StardustVariant,
    densityBoost: Float = 1.8f,
    seed: Int = 0,
    onDot: (x: Float, y: Float, radiusPx: Float, argbColor: Int) -> Unit,
) {
    if (widthPx <= 0f || heightPx <= 0f || radiusXPx <= 0f || radiusYPx <= 0f || densityBoost <= 0f) {
        return
    }
    val cellPx = CORNER_CELL_SIZE_DP * density
    if (cellPx <= 0f) return

    val legPx = minOf(radiusXPx, radiusYPx)
    val minX = (widthPx - legPx).coerceAtLeast(0f)
    val maxY = legPx.coerceAtMost(heightPx)
    val cols = ceil((widthPx - minX) / cellPx).toInt().coerceAtLeast(1)
    val rows = ceil(maxY / cellPx).toInt().coerceAtLeast(1)
    val boost = densityBoost.coerceIn(0.2f, 3.0f)
    val avgRadius = legPx

    for (gy in 0 until rows) {
        val baseY = gy * cellPx
        for (gx in 0 until cols) {
            val baseX = minX + gx * cellPx
            for (slot in 0 until CANDIDATES_PER_CORNER_CELL) {
                val h1 = hashCell(gx, gy, slot, seed)
                val fx = (((h1 ushr 8) and 0x3FF) / 1024f)
                val fy = (((h1 ushr 18) and 0x3FF) / 1024f)
                val px = baseX + fx * cellPx
                val py = baseY + fy * cellPx
                if (px < minX || px >= widthPx || py < 0f || py >= maxY) continue

                val dx = widthPx - px
                // Exact 45-degree right-isosceles triangle anchored at (widthPx, 0f).
                val triDist = ((dx + py) / legPx).coerceAtLeast(0f)
                if (triDist > 1f) continue

                val dotVariation = 0.84f + 0.32f * (((h1 ushr 24) and 0xF) / 15f)
                val tCorner = 1f - triDist
                val falloff = tCorner * tCorner * (0.35f + 0.65f * tCorner)
                val probability = (falloff * 1.25f * dotVariation * variant.densityMultiplier * boost).coerceIn(0f, 1f)

                val gate = (h1 and 0xFF) / 255f
                if (gate >= probability) continue

                val h2 = hashCell(gx xor 0x517CC1B7, gy xor 0x3C6EF372, slot, seed + 17)
                val dotArgb = computeStardustDotArgb(px, py, avgRadius * 3f, h2, variant)
                val radiusPx = 0.70f + ((h2 ushr 16) and 0x3) * 0.06f

                onDot(
                    px,
                    py,
                    radiusPx,
                    dotArgb,
                )
            }
        }
    }
}

private fun computeStardustDotArgb(
    px: Float,
    py: Float,
    scalePx: Float,
    h2: Int,
    variant: StardustVariant,
): Int {
    // Pick a pure-vibrancy stop and apply slight (28%) hue & lightness variation in HSV
    // so saturation stays 100% pure without RGB gradient muddiness.
    val stopFraction = (((h2 and 0xFFFF) / 65535f) + ((px - py) / max(scalePx, 1f))).let {
        var mod = it % 1f
        if (mod < 0f) mod += 1f
        mod
    }
    val baseArgb = sampleStardustGradientArgb(stopFraction, variant, 255)
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(baseArgb, hsv)
    val hueDelta = ((((h2 ushr 20) and 0xFF) / 255f) - 0.5f) * 8f
    hsv[0] =
        if (hsv[0] < 30f) {
            (hsv[0] + hueDelta).coerceIn(0f, 10f)
        } else {
            (hsv[0] + hueDelta).coerceIn(218f, 274f)
        }
    hsv[1] = 1.0f
    val lightnessFraction = ((h2 ushr 28) and 0xF) / 15f
    hsv[2] = 0.90f + 0.10f * lightnessFraction
    return AndroidColor.HSVToColor(255, hsv)
}

internal fun stardustDotSizePx(variant: StardustVariant): Float =
    // Use 1.25px integer-snapped dots so they stay crisp for Light Stardust.
    1.25f

private fun DrawScope.drawCrispStardustDot(
    x: Float,
    y: Float,
    argbColor: Int,
    variant: StardustVariant,
) {
    val dotSize = stardustDotSizePx(variant)
    val topLeft = Offset(x.roundToInt().toFloat(), y.roundToInt().toFloat())
    drawRect(
        color = Color(argbColor),
        topLeft = topLeft,
        size = Size(dotSize, dotSize),
    )
}

private fun hashCell(x: Int, y: Int, slot: Int, seed: Int): Int {
    var h = seed
    h = h xor (x * 0x27D4EB2D)
    h = (h shl 13) or (h ushr 19)
    h = h xor (y * 0x165667B1)
    h = h * -0x7a143595
    h = h xor (slot * 0x4CF5AD43)
    h = h xor (h ushr 16)
    h *= -0x7ab1c913
    return h xor (h ushr 15)
}

internal fun DrawScope.drawStardustButtonCluster(
    variant: StardustVariant,
    marginDp: Dp,
    densityBoost: Float = 1f,
    seed: Int = 0,
    verticalMarginDp: Dp = marginDp,
) {
    forEachClusteredButtonDot(
        widthPx = size.width,
        heightPx = size.height,
        marginPx = marginDp.toPx(),
        density = density,
        variant = variant,
        densityBoost = densityBoost,
        seed = seed,
        verticalMarginPx = verticalMarginDp.toPx(),
    ) { x, y, _, argbColor ->
        drawCrispStardustDot(x, y, argbColor, variant)
    }
}

internal fun DrawScope.drawStardustTopRightCorner(
    variant: StardustVariant,
    radiusXDp: Dp,
    radiusYDp: Dp,
    densityBoost: Float = 1.8f,
    seed: Int = 0,
) {
    forEachTopRightCornerDot(
        widthPx = size.width,
        heightPx = size.height,
        radiusXPx = radiusXDp.toPx(),
        radiusYPx = radiusYDp.toPx(),
        density = density,
        variant = variant,
        densityBoost = densityBoost,
        seed = seed,
    ) { x, y, _, argbColor ->
        drawCrispStardustDot(x, y, argbColor, variant)
    }
}

/**
 * Emits scarce, evenly scattered 1px vibrant micro-dots across `[0..widthPx, 0..heightPx]` for
 * stardust backgrounds, settings panels, and (at low [densityBoost]) toolbars.
 */
internal inline fun forEachScatteredBackgroundDot(
    widthPx: Float,
    heightPx: Float,
    density: Float,
    variant: StardustVariant,
    densityBoost: Float = 1f,
    seed: Int = 701,
    onDot: (x: Float, y: Float, radiusPx: Float, argbColor: Int) -> Unit,
) {
    if (widthPx <= 0f || heightPx <= 0f || density <= 0f || densityBoost <= 0f) {
        return
    }
    val cellPx = BACKGROUND_CELL_SIZE_DP * density
    if (cellPx <= 0f) return

    val cols = ceil(widthPx / cellPx).toInt().coerceAtLeast(1)
    val rows = ceil(heightPx / cellPx).toInt().coerceAtLeast(1)
    val boost = densityBoost.coerceIn(0.05f, 2.0f)
    val probability = (0.65f * variant.densityMultiplier * boost).coerceIn(0f, 1f)
    val colorScale = max(widthPx, heightPx).coerceAtLeast(1f) * 0.45f

    for (gy in 0 until rows) {
        val baseY = gy * cellPx
        for (gx in 0 until cols) {
            val baseX = gx * cellPx
            for (slot in 0 until CANDIDATES_PER_BACKGROUND_CELL) {
                val h1 = hashCell(gx, gy, slot, seed)
                val gate = (h1 and 0xFF) / 255f
                if (gate >= probability) continue

                val fx = (((h1 ushr 8) and 0x3FF) / 1024f)
                val fy = (((h1 ushr 18) and 0x3FF) / 1024f)
                val px = baseX + fx * cellPx
                val py = baseY + fy * cellPx
                if (px < 0f || px >= widthPx || py < 0f || py >= heightPx) continue

                val h2 = hashCell(gx xor 0x517CC1B7, gy xor 0x3C6EF372, slot, seed + 17)
                val dotArgb = computeStardustDotArgb(px, py, colorScale, h2, variant)
                val radiusPx = 0.70f + ((h2 ushr 16) and 0x3) * 0.06f

                onDot(px, py, radiusPx, dotArgb)
            }
        }
    }
}

/**
 * Draws scarce scattered 1px vibrant stardust micro-dots across this composable's background when
 * [LocalCanoverStardust] is active.
 */
@Composable
internal fun Modifier.canoverStardustBackground(
    densityBoost: Float = 1f,
    seed: Int = 701,
): Modifier {
    val variant = LocalCanoverStardust.current ?: return this
    val epoch = stardustEpochState.intValue
    val renderSeed = remember(seed, variant, epoch) { seed xor sessionStardustSeed }
    return drawBehind {
        forEachScatteredBackgroundDot(
            widthPx = size.width,
            heightPx = size.height,
            density = density,
            variant = variant,
            densityBoost = densityBoost,
            seed = renderSeed,
        ) { x, y, _, argbColor ->
            drawCrispStardustDot(x, y, argbColor, variant)
        }
    }
}

/**
 * View-system [Drawable] rendering scarce scattered stardust micro-dots behind XML screens such as
 * Settings panels.
 */
internal class CanoverStardustBackgroundDrawable(
    private val variant: StardustVariant,
    private val density: Float,
    private val densityBoost: Float = 1f,
    private val seed: Int = 701,
) : Drawable() {
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val renderSeed: Int = seed xor sessionStardustSeed

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val left = b.left.toFloat()
        val top = b.top.toFloat()
        forEachScatteredBackgroundDot(
            widthPx = w,
            heightPx = h,
            density = density,
            variant = variant,
            densityBoost = densityBoost,
            seed = renderSeed,
        ) { x, y, _, argbColor ->
            dotPaint.color = argbColor
            val dotSize = stardustDotSizePx(variant)
            val rx = left + x.roundToInt().toFloat()
            val ry = top + y.roundToInt().toFloat()
            canvas.drawRect(rx, ry, rx + dotSize, ry + dotSize, dotPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        dotPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        dotPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Draws scattered 1px vibrant gradient micro-dots around this button/pill's perimeter when
 * [LocalCanoverStardust] is active, leaving surrounding open backgrounds clean.
 */
@Composable
internal fun Modifier.canoverStardustCluster(
    padDp: Dp = 96.dp,
    densityBoost: Float = 1f,
    seed: Int = 0,
    verticalPadDp: Dp = padDp,
): Modifier {
    val variant = LocalCanoverStardust.current ?: return this
    val epoch = stardustEpochState.intValue
    val renderSeed = remember(seed, variant, epoch) { seed xor sessionStardustSeed }
    return drawBehind {
        drawStardustButtonCluster(
            variant = variant,
            marginDp = padDp,
            densityBoost = densityBoost,
            seed = renderSeed,
            verticalMarginDp = verticalPadDp,
        )
    }
}

/**
 * Draws plenty of 1px pure-vibrant stardust micro-dots tightly clumped in the top-right corner of
 * this container when [LocalCanoverStardust] is active.
 */
@Composable
internal fun Modifier.canoverStardustTopRightCorner(
    radiusXDp: Dp = 136.dp,
    radiusYDp: Dp = 136.dp,
    densityBoost: Float = 1.8f,
    seed: Int = 601,
): Modifier {
    val variant = LocalCanoverStardust.current ?: return this
    val epoch = stardustEpochState.intValue
    val renderSeed = remember(seed, variant, epoch) { seed xor sessionStardustSeed }
    return drawBehind {
        drawStardustTopRightCorner(
            variant = variant,
            radiusXDp = radiusXDp,
            radiusYDp = radiusYDp,
            densityBoost = densityBoost,
            seed = renderSeed,
        )
    }
}
