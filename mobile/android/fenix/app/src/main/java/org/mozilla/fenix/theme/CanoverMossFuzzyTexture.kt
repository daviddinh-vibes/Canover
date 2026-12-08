/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.roundToInt
import kotlin.random.Random

private const val MOSS_GRAIN_BITMAP_SIZE_PX = 256
private const val MOSS_GRAIN_TILE_SIZE_DP = 150f
private const val MOSS_PATCH_BITMAP_SIZE_PX = 512
private const val MOSS_PATCH_TILE_SIZE_DP = 440f

// Deep lush rainforest-moss highlight & deepest damp shadow (keeps menus and chrome rich dark)
private const val MOSS_HIGHLIGHT_RGB = 0x2D7A2A
private const val MOSS_SHADOW_RGB = 0x031104
private const val MOSS_GRAIN_HIGHLIGHT_ALPHA = 0.16f
private const val MOSS_GRAIN_SHADOW_ALPHA = 0.25f

@Volatile
private var sessionMossSeed: Int = Random.nextInt()

private val mossBitmapLock = Any()

@Volatile
private var cachedMossGrainBitmap: Bitmap? = null

@Volatile
private var cachedMossPatchBitmap: Bitmap? = null

private val sharedMossGrainBitmap: Bitmap
    get() = cachedMossGrainBitmap ?: synchronized(mossBitmapLock) {
        cachedMossGrainBitmap ?: createMossFuzzyOverlayBitmap(seed = sessionMossSeed).also {
            cachedMossGrainBitmap = it
        }
    }

private val sharedMossPatchBitmap: Bitmap
    get() = cachedMossPatchBitmap ?: synchronized(mossBitmapLock) {
        cachedMossPatchBitmap ?: createMossPatchTileBitmap(seed = sessionMossSeed).also {
            cachedMossPatchBitmap = it
        }
    }

/**
 * Generates a seamless, randomized fuzzy moss pile overlay using the same multi-octave periodic
 * value noise + 3x3 Gaussian-smoothed pile system as [createVelvetOverlayBitmap], tinted purely
 * in organic mossy greens.
 */
private fun createMossFuzzyOverlayBitmap(
    sizePx: Int = MOSS_GRAIN_BITMAP_SIZE_PX,
    seed: Int = sessionMossSeed,
): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val rawSamples = FloatArray(sizePx * sizePx)
    val smoothedSamples = FloatArray(sizePx * sizePx)
    val pixels = IntArray(sizePx * sizePx)
    val invSize = 1f / sizePx.toFloat()

    for (y in 0 until sizePx) {
        val v = y * invSize
        val rowOffset = y * sizePx
        for (x in 0 until sizePx) {
            val u = x * invSize
            rawSamples[rowOffset + x] = sampleVelvetPattern(u, v, x, y, seed)
        }
    }

    // Periodic 3x3 Gaussian-weighted pass softens micro-grain into a plush fuzzy moss pile.
    for (y in 0 until sizePx) {
        val ym1 = (y - 1 + sizePx) % sizePx
        val yp1 = (y + 1) % sizePx
        for (x in 0 until sizePx) {
            val xm1 = (x - 1 + sizePx) % sizePx
            val xp1 = (x + 1) % sizePx
            val sum =
                rawSamples[ym1 * sizePx + xm1] * 1f +
                    rawSamples[ym1 * sizePx + x] * 2f +
                    rawSamples[ym1 * sizePx + xp1] * 1f +
                    rawSamples[y * sizePx + xm1] * 2f +
                    rawSamples[y * sizePx + x] * 4f +
                    rawSamples[y * sizePx + xp1] * 2f +
                    rawSamples[yp1 * sizePx + xm1] * 1f +
                    rawSamples[yp1 * sizePx + x] * 2f +
                    rawSamples[yp1 * sizePx + xp1] * 1f
            smoothedSamples[y * sizePx + x] = (sum / 16f).coerceIn(-1f, 1f)
        }
    }

    for (i in pixels.indices) {
        val sample = smoothedSamples[i]
        pixels[i] =
            if (sample >= 0f) {
                val alpha = (sample * MOSS_GRAIN_HIGHLIGHT_ALPHA * 255f).roundToInt().coerceIn(0, 255)
                (alpha shl 24) or MOSS_HIGHLIGHT_RGB
            } else {
                val alpha = ((-sample) * MOSS_GRAIN_SHADOW_ALPHA * 255f).roundToInt().coerceIn(0, 255)
                (alpha shl 24) or MOSS_SHADOW_RGB
            }
    }

    bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    return bitmap
}

/**
 * Generates randomly distributed, soft sunlit-moss & deep-moss radial patches using the same
 * procedural patch system as [createVelvetPatchTileBitmap].
 */
private fun createMossPatchTileBitmap(
    sizePx: Int = MOSS_PATCH_BITMAP_SIZE_PX,
    seed: Int = sessionMossSeed,
): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val sizeF = sizePx.toFloat()
    val patches = generateRandomVelvetPatches(
        widthPx = sizeF,
        heightPx = sizeF,
        density = 1f,
        intensity = 1f,
        seed = seed,
    )
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val offsets = floatArrayOf(-sizeF, 0f, sizeF)
    for (patch in patches) {
        val rgb = if (patch.isHighlight) MOSS_HIGHLIGHT_RGB else MOSS_SHADOW_RGB
        val centerColor = ((patch.alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or rgb
        for (dx in offsets) {
            for (dy in offsets) {
                val cx = patch.centerX + dx
                val cy = patch.centerY + dy
                if (cx + patch.radius < 0f || cx - patch.radius > sizeF ||
                    cy + patch.radius < 0f || cy - patch.radius > sizeF
                ) {
                    continue
                }
                paint.shader = RadialGradient(
                    cx,
                    cy,
                    patch.radius,
                    centerColor,
                    rgb,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(cx, cy, patch.radius, paint)
            }
        }
    }
    return bitmap
}

private fun createMossPaint(bitmap: Bitmap, intensity: Float): Paint {
    val alpha = (intensity.coerceIn(0f, 1f) * 255f).roundToInt()
    return Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        this.alpha = alpha
    }
}

/**
 * Draws the randomized organic Moss fuzzy texture behind a composable using Velvet's noise &
 * soft-patch architecture tinted purely in mossy greens.
 */
@Composable
internal fun Modifier.canoverMossFuzzyBackground(intensity: Float = 0.85f): Modifier {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0f) return this
    val patchPaint = remember(clamped) { createMossPaint(sharedMossPatchBitmap, clamped) }
    val grainPaint = remember(clamped) { createMossPaint(sharedMossGrainBitmap, clamped) }
    val matrix = remember { Matrix() }
    return drawBehind {
        val patchTilePx = MOSS_PATCH_TILE_SIZE_DP * density
        if (patchTilePx > 0f) {
            val scale = patchTilePx / sharedMossPatchBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            patchPaint.shader?.setLocalMatrix(matrix)
        }
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, patchPaint)

        val grainTilePx = MOSS_GRAIN_TILE_SIZE_DP * density
        if (grainTilePx > 0f) {
            val scale = grainTilePx / sharedMossGrainBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            grainPaint.shader?.setLocalMatrix(matrix)
        }
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, grainPaint)
    }
}

/**
 * View-system [Drawable] rendering the Moss base color with the randomized organic fuzzy moss
 * patches + Gaussian-smoothed pile grain.
 */
internal class CanoverMossFuzzyBackgroundDrawable(
    @param:ColorInt private val baseColor: Int,
    private val density: Float,
    private val intensity: Float = 0.85f,
) : Drawable() {
    private val basePaint = Paint().apply { color = baseColor }
    private val patchPaint = createMossPaint(sharedMossPatchBitmap, intensity)
    private val grainPaint = createMossPaint(sharedMossGrainBitmap, intensity)
    private val matrix = Matrix()

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawRect(b, basePaint)

        val patchTilePx = MOSS_PATCH_TILE_SIZE_DP * density
        if (patchTilePx > 0f) {
            val scale = patchTilePx / sharedMossPatchBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            patchPaint.shader?.setLocalMatrix(matrix)
        }
        canvas.drawRect(b, patchPaint)

        val grainTilePx = MOSS_GRAIN_TILE_SIZE_DP * density
        if (grainTilePx > 0f) {
            val scale = grainTilePx / sharedMossGrainBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            grainPaint.shader?.setLocalMatrix(matrix)
        }
        canvas.drawRect(b, grainPaint)
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        patchPaint.alpha = alpha
        grainPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        patchPaint.colorFilter = colorFilter
        grainPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
