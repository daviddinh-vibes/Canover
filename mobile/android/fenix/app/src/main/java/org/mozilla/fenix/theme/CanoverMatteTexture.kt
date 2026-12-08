/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.roundToInt

private const val MATTE_TILE_PX = 128
private const val MATTE_TILE_DP = 88f

/**
 * Shared seamless bead-blasted matte silver grain tile (fine isotropic micro-speckle +
 * subtle frosted anodized sheen) dedicated to the Silver Purple theme.
 */
private val sharedMatteSilverBitmap: Bitmap by lazy {
    val bmp = Bitmap.createBitmap(MATTE_TILE_PX, MATTE_TILE_PX, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(MATTE_TILE_PX * MATTE_TILE_PX)
    var state = 0x511AE893
    fun nextRand(): Int {
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        return state and 0x7FFFFFFF
    }

    // Fine bead-blasted frosted matte grain (crisp cool highlights + soft slate micro-pits)
    for (y in 0 until MATTE_TILE_PX) {
        val rowSheen = if ((y and 3) == 0) 6 else 0
        for (x in 0 until MATTE_TILE_PX) {
            val r = nextRand() % 100
            val pixel = when {
                r < 28 -> {
                    val alpha = 18 + (nextRand() % 24) + rowSheen
                    Color.argb(alpha.coerceAtMost(58), 246, 248, 255)
                }
                r < 54 -> {
                    val alpha = 16 + (nextRand() % 22)
                    Color.argb(alpha, 44, 48, 66)
                }
                else -> Color.TRANSPARENT
            }
            pixels[y * MATTE_TILE_PX + x] = pixel
        }
    }
    bmp.setPixels(pixels, 0, MATTE_TILE_PX, 0, 0, MATTE_TILE_PX, MATTE_TILE_PX)
    bmp
}

private fun createMatteSilverPaint(intensity: Float): Paint {
    val alpha = (intensity.coerceIn(0f, 1f) * 255f).roundToInt()
    return Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(sharedMatteSilverBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        this.alpha = alpha
    }
}

/**
 * Draws the dedicated bead-blasted matte silver texture behind a composable.
 */
@Composable
internal fun Modifier.canoverMatteSilverBackground(intensity: Float = 0.85f): Modifier {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0f) return this
    val paint = remember(clamped) { createMatteSilverPaint(clamped) }
    val matrix = remember { Matrix() }
    return drawBehind {
        val tilePx = MATTE_TILE_DP * density
        if (tilePx > 0f) {
            val scale = tilePx / sharedMatteSilverBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            paint.shader?.setLocalMatrix(matrix)
        }
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
    }
}

/**
 * View-system [Drawable] rendering the Silver Purple base color with bead-blasted matte texture.
 */
internal class CanoverMatteSilverBackgroundDrawable(
    @param:ColorInt private val baseColor: Int,
    private val density: Float,
    private val intensity: Float = 0.85f,
) : Drawable() {
    private val basePaint = Paint().apply { color = baseColor }
    private val mattePaint = createMatteSilverPaint(intensity)
    private val matrix = Matrix()

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawRect(b, basePaint)
        val tilePx = MATTE_TILE_DP * density
        if (tilePx > 0f) {
            val scale = tilePx / sharedMatteSilverBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            mattePaint.shader?.setLocalMatrix(matrix)
        }
        canvas.drawRect(b, mattePaint)
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        mattePaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        mattePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
