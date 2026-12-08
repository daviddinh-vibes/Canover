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
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/** Provides whether Canover's Velvet fabric texture is active across Compose UI chrome. */
val LocalCanoverVelvet = staticCompositionLocalOf { false }

private const val VELVET_GRAIN_BITMAP_SIZE_PX = 256
private const val VELVET_GRAIN_TILE_SIZE_DP = 160f
private const val VELVET_PATCH_BITMAP_SIZE_PX = 512
private const val VELVET_PATCH_TILE_SIZE_DP = 440f
private const val VELVET_HIGHLIGHT_RGB = 0xD4264A
private const val VELVET_SHADOW_RGB = 0x160206
private const val VELVET_GRAIN_HIGHLIGHT_ALPHA = 0.12f
private const val VELVET_GRAIN_SHADOW_ALPHA = 0.15f
private const val VELVET_PATCH_HIGHLIGHT_MAX_ALPHA = 0.16f
private const val VELVET_PATCH_SHADOW_MAX_ALPHA = 0.21f
private const val VELVET_PATCH_MIN_COUNT = 16
private const val VELVET_PATCH_MAX_COUNT = 34

@Volatile
private var sessionVelvetSeed: Int = Random.nextInt()

private val velvetEpochState = androidx.compose.runtime.mutableIntStateOf(0)

private val velvetBitmapLock = Any()

@Volatile
private var cachedVelvetGrainBitmap: Bitmap? = null

@Volatile
private var cachedVelvetPatchBitmap: Bitmap? = null

@Volatile
private var cachedNeutralVelvetGrainBitmap: Bitmap? = null

@Volatile
private var cachedNeutralVelvetPatchBitmap: Bitmap? = null

internal val sharedVelvetGrainBitmap: Bitmap
    get() = cachedVelvetGrainBitmap ?: synchronized(velvetBitmapLock) {
        cachedVelvetGrainBitmap ?: createVelvetOverlayBitmap(seed = sessionVelvetSeed).also {
            cachedVelvetGrainBitmap = it
        }
    }

internal val sharedVelvetPatchBitmap: Bitmap
    get() = cachedVelvetPatchBitmap ?: synchronized(velvetBitmapLock) {
        cachedVelvetPatchBitmap ?: createVelvetPatchTileBitmap(seed = sessionVelvetSeed).also {
            cachedVelvetPatchBitmap = it
        }
    }

internal val sharedNeutralVelvetGrainBitmap: Bitmap
    get() = cachedNeutralVelvetGrainBitmap ?: synchronized(velvetBitmapLock) {
        cachedNeutralVelvetGrainBitmap ?: createVelvetOverlayBitmap(
            seed = sessionVelvetSeed,
            highlightRgb = 0xFFFFFF,
            shadowRgb = 0x000000,
        ).also {
            cachedNeutralVelvetGrainBitmap = it
        }
    }

internal val sharedNeutralVelvetPatchBitmap: Bitmap
    get() = cachedNeutralVelvetPatchBitmap ?: synchronized(velvetBitmapLock) {
        cachedNeutralVelvetPatchBitmap ?: createVelvetPatchTileBitmap(
            seed = sessionVelvetSeed,
            highlightRgb = 0xFFFFFF,
            shadowRgb = 0x000000,
        ).also {
            cachedNeutralVelvetPatchBitmap = it
        }
    }

/** Randomises the procedural Velvet fabric grain and crushed-velvet patch textures. */
internal fun randomizeVelvetTexture() {
    synchronized(velvetBitmapLock) {
        var nextSeed = Random.nextInt()
        if (nextSeed == sessionVelvetSeed) {
            nextSeed = sessionVelvetSeed xor 0x5A5A5A5A
        }
        sessionVelvetSeed = nextSeed
        cachedVelvetGrainBitmap = null
        cachedVelvetPatchBitmap = null
        cachedNeutralVelvetGrainBitmap = null
        cachedNeutralVelvetPatchBitmap = null
    }
    velvetEpochState.intValue += 1
}

internal data class VelvetPatch(
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val isHighlight: Boolean,
    val alpha: Float,
)

/**
 * Generates randomly distributed, spread-out soft crushed-velvet sheen and shadow patches across
 * `[0..widthPx, 0..heightPx]`.
 */
internal fun generateRandomVelvetPatches(
    widthPx: Float,
    heightPx: Float,
    density: Float,
    intensity: Float,
    seed: Int,
): List<VelvetPatch> {
    if (widthPx <= 0f || heightPx <= 0f || intensity <= 0f) return emptyList()

    val rng = Random(seed)
    val areaDp = (widthPx / max(density, 1f)) * (heightPx / max(density, 1f))
    val count = ((areaDp / 22_000f).roundToInt())
        .coerceIn(VELVET_PATCH_MIN_COUNT, VELVET_PATCH_MAX_COUNT)
    val minDim = minOf(widthPx, heightPx)
    val maxDim = maxOf(widthPx, heightPx)
    val minRadius = max(48f * density, minDim * 0.22f)
    val maxRadius = max(minRadius + 24f * density, maxDim * 0.42f)

    return List(count) {
        val isHighlight = rng.nextFloat() < 0.48f
        val maxAlpha = if (isHighlight) VELVET_PATCH_HIGHLIGHT_MAX_ALPHA else VELVET_PATCH_SHADOW_MAX_ALPHA
        VelvetPatch(
            centerX = rng.nextFloat() * widthPx,
            centerY = rng.nextFloat() * heightPx,
            radius = minRadius + rng.nextFloat() * (maxRadius - minRadius),
            isHighlight = isHighlight,
            alpha = (0.45f + rng.nextFloat() * 0.55f) * maxAlpha * intensity.coerceIn(0f, 1f),
        )
    }
}

/**
 * Samples a seamless, periodic fine velvet pile value in `[-1f, 1f]` at normalized tile
 * coordinates `(u, v)` in `[0f, 1f)`.
 */
internal fun sampleVelvetPattern(
    u: Float,
    v: Float,
    pixelX: Int = 0,
    pixelY: Int = 0,
    seed: Int = 0,
): Float {
    val wrappedU = ((u % 1f) + 1f) % 1f
    val wrappedV = ((v % 1f) + 1f) % 1f

    val broad = periodicValueNoise(wrappedU, wrappedV, period = 6, seed = seed xor 101) * 0.36f
    val medium = periodicValueNoise(wrappedU, wrappedV, period = 14, seed = seed xor 211) * 0.32f
    val detail = periodicValueNoise(wrappedU, wrappedV, period = 32, seed = seed xor 307) * 0.20f
    val pile = periodicValueNoise(wrappedU, wrappedV, period = 64, seed = seed xor 389) * 0.06f

    val grainHash = hash2d(pixelX and 0xFF, pixelY and 0xFF, seed = seed xor 409)
    val grain = (((grainHash and 0xFF) / 255f) * 2f - 1f) * 0.06f

    return (broad + medium + detail + pile + grain).coerceIn(-1f, 1f)
}

internal fun createVelvetOverlayBitmap(
    sizePx: Int = VELVET_GRAIN_BITMAP_SIZE_PX,
    seed: Int = sessionVelvetSeed,
    highlightRgb: Int = VELVET_HIGHLIGHT_RGB,
    shadowRgb: Int = VELVET_SHADOW_RGB,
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

    // Periodic 3x3 Gaussian-weighted pass softens micro-grain into a fuzzy velvet pile.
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
                val alpha = (sample * VELVET_GRAIN_HIGHLIGHT_ALPHA * 255f).roundToInt().coerceIn(0, 255)
                (alpha shl 24) or highlightRgb
            } else {
                val alpha = ((-sample) * VELVET_GRAIN_SHADOW_ALPHA * 255f).roundToInt().coerceIn(0, 255)
                (alpha shl 24) or shadowRgb
            }
    }

    bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    return bitmap
}

internal fun createVelvetPatchTileBitmap(
    sizePx: Int = VELVET_PATCH_BITMAP_SIZE_PX,
    seed: Int = sessionVelvetSeed,
    highlightRgb: Int = 0xCC2446,
    shadowRgb: Int = VELVET_SHADOW_RGB,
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
        val rgb = if (patch.isHighlight) highlightRgb else shadowRgb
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

/**
 * Draws a randomly distributed, spread-out crushed-velvet fabric texture over this composable's
 * background when [LocalCanoverVelvet] is active. Set [neutralTint] = `true` for Kustom themes
 * so the velvet sheen/shadow adopts the Kustom theme's own colors without leaking crimson red.
 */
@Composable
internal fun Modifier.canoverVelvetBackground(
    intensity: Float = 1f,
    neutralTint: Boolean = false,
): Modifier {
    if (!LocalCanoverVelvet.current || intensity <= 0f) return this
    val clampedIntensity = intensity.coerceIn(0f, 1f)
    val epoch = velvetEpochState.intValue
    val renderSeed = remember(epoch) { sessionVelvetSeed }
    val grainOffsetX = remember(renderSeed) { (renderSeed and 0xFF).toFloat() }
    val grainOffsetY = remember(renderSeed) { ((renderSeed ushr 8) and 0xFF).toFloat() }
    val patchOffsetX = remember(renderSeed) { ((renderSeed ushr 16) and 0xFF).toFloat() }
    val patchOffsetY = remember(renderSeed) { ((renderSeed ushr 24) and 0xFF).toFloat() }
    val grainBmp = if (neutralTint) sharedNeutralVelvetGrainBitmap else sharedVelvetGrainBitmap
    val patchBmp = if (neutralTint) sharedNeutralVelvetPatchBitmap else sharedVelvetPatchBitmap
    val grainPaint = remember(clampedIntensity, epoch, neutralTint) {
        createVelvetTilePaint(grainBmp, alphaMultiplier = clampedIntensity)
    }
    val patchPaint = remember(clampedIntensity, epoch, neutralTint) {
        createVelvetTilePaint(patchBmp, alphaMultiplier = clampedIntensity)
    }
    val grainMatrix = remember { Matrix() }
    val patchMatrix = remember { Matrix() }

    return drawBehind {
        val tilePx = VELVET_GRAIN_TILE_SIZE_DP * density
        if (tilePx > 0f) {
            val scale = tilePx / grainBmp.width.toFloat()
            grainMatrix.setScale(scale, scale)
            grainMatrix.postTranslate(grainOffsetX, grainOffsetY)
            grainPaint.shader?.setLocalMatrix(grainMatrix)
        }
        val patchTilePx = VELVET_PATCH_TILE_SIZE_DP * density
        if (patchTilePx > 0f) {
            val scale = patchTilePx / patchBmp.width.toFloat()
            patchMatrix.setScale(scale, scale)
            patchMatrix.postTranslate(patchOffsetX, patchOffsetY)
            patchPaint.shader?.setLocalMatrix(patchMatrix)
        }
        val canvas = drawContext.canvas.nativeCanvas
        canvas.drawRect(0f, 0f, size.width, size.height, grainPaint)
        canvas.drawRect(0f, 0f, size.width, size.height, patchPaint)
    }
}

/**
 * View-system [Drawable] rendering the base Velvet background color plus randomly distributed,
 * spread-out crushed-velvet texture behind XML screens such as Settings panels.
 */
internal class CanoverVelvetBackgroundDrawable(
    @param:ColorInt private val baseColor: Int,
    private val density: Float,
    private val intensity: Float = 1f,
    neutralTint: Boolean = false,
) : Drawable() {
    private val renderSeed: Int = sessionVelvetSeed
    private val grainBmp: Bitmap = if (neutralTint) sharedNeutralVelvetGrainBitmap else sharedVelvetGrainBitmap
    private val patchBmp: Bitmap = if (neutralTint) sharedNeutralVelvetPatchBitmap else sharedVelvetPatchBitmap
    private val basePaint = Paint().apply {
        style = Paint.Style.FILL
        color = baseColor
    }
    private val grainPaint = createVelvetTilePaint(
        grainBmp,
        alphaMultiplier = intensity.coerceIn(0f, 1f),
    )
    private val patchPaint = createVelvetTilePaint(
        patchBmp,
        alphaMultiplier = intensity.coerceIn(0f, 1f),
    )
    private val shaderMatrix = Matrix()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return

        canvas.drawRect(b, basePaint)

        val tilePx = VELVET_GRAIN_TILE_SIZE_DP * density
        if (tilePx > 0f) {
            val scale = tilePx / grainBmp.width.toFloat()
            shaderMatrix.setScale(scale, scale)
            grainPaint.shader?.setLocalMatrix(shaderMatrix)
        }
        canvas.drawRect(b, grainPaint)

        val patchTilePx = VELVET_PATCH_TILE_SIZE_DP * density
        if (patchTilePx > 0f) {
            val scale = patchTilePx / patchBmp.width.toFloat()
            shaderMatrix.setScale(scale, scale)
            shaderMatrix.postTranslate(
                ((renderSeed ushr 16) and 0xFF).toFloat(),
                ((renderSeed ushr 24) and 0xFF).toFloat(),
            )
            patchPaint.shader?.setLocalMatrix(shaderMatrix)
        }
        canvas.drawRect(b, patchPaint)
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        val scaledAlpha = (alpha * intensity.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        grainPaint.alpha = scaledAlpha
        patchPaint.alpha = scaledAlpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        grainPaint.colorFilter = colorFilter
        patchPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

private fun createVelvetTilePaint(
    bitmap: Bitmap = sharedVelvetGrainBitmap,
    alphaMultiplier: Float,
): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        style = Paint.Style.FILL
        alpha = (alphaMultiplier.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        shader = BitmapShader(
            bitmap,
            Shader.TileMode.REPEAT,
            Shader.TileMode.REPEAT,
        )
    }

private fun periodicValueNoise(
    u: Float,
    v: Float,
    period: Int,
    seed: Int,
): Float {
    val gx = u * period
    val gy = v * period
    val x0 = floor(gx).toInt()
    val y0 = floor(gy).toInt()
    val fx = gx - x0
    val fy = gy - y0

    val ix0 = ((x0 % period) + period) % period
    val iy0 = ((y0 % period) + period) % period
    val ix1 = (ix0 + 1) % period
    val iy1 = (iy0 + 1) % period

    val sx = smoothstep(fx)
    val sy = smoothstep(fy)

    val n00 = latticeSigned(ix0, iy0, seed)
    val n10 = latticeSigned(ix1, iy0, seed)
    val n01 = latticeSigned(ix0, iy1, seed)
    val n11 = latticeSigned(ix1, iy1, seed)

    val nx0 = n00 + (n10 - n00) * sx
    val nx1 = n01 + (n11 - n01) * sx
    return nx0 + (nx1 - nx0) * sy
}

private fun smoothstep(t: Float): Float = t * t * (3f - 2f * t)

private fun latticeSigned(x: Int, y: Int, seed: Int): Float {
    val h = hash2d(x, y, seed)
    return ((h and 0xFFFF) / 65535f) * 2f - 1f
}

private fun hash2d(x: Int, y: Int, seed: Int): Int {
    var h = seed xor (x * 0x27D4EB2D) xor (y * 0x165667B1)
    h = (h xor (h ushr 15)) * 0x85EBCA6B.toInt()
    h = (h xor (h ushr 13)) * 0xC2B2AE35.toInt()
    return h xor (h ushr 16)
}
