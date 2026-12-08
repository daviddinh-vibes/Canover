/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.theme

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

private const val GRAIN_TILE_PX = 96
private const val GRAIN_TILE_DP = 72f

private val sharedFilmGrainBitmap: Bitmap by lazy {
    val bmp = Bitmap.createBitmap(GRAIN_TILE_PX, GRAIN_TILE_PX, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(GRAIN_TILE_PX * GRAIN_TILE_PX)
    var state = 0x5EED1234
    for (i in pixels.indices) {
        // Simple xorshift32 for crisp, uniform fine monochrome film grain (no blotches or velvet patches)
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        val v = state and 0xFF
        pixels[i] = when {
            v < 42 -> Color.argb(38, 0, 0, 0)
            v > 213 -> Color.argb(34, 255, 255, 255)
            else -> Color.TRANSPARENT
        }
    }
    bmp.setPixels(pixels, 0, GRAIN_TILE_PX, 0, 0, GRAIN_TILE_PX, GRAIN_TILE_PX)
    bmp
}

private fun createFilmGrainPaint(intensity: Float): Paint {
    val alpha = (intensity.coerceIn(0f, 1f) * 255f).roundToInt()
    return Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(sharedFilmGrainBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        this.alpha = alpha
    }
}

/**
 * Draws a fine monochrome film-grain texture over this composable's background (independent of Velvet).
 */
@Composable
internal fun Modifier.flexGrainBackground(intensity: Float = 0.55f): Modifier {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0f) return this
    val paint = remember(clamped) { createFilmGrainPaint(clamped) }
    val matrix = remember { Matrix() }
    return drawBehind {
        val tilePx = GRAIN_TILE_DP * density
        if (tilePx > 0f) {
            val scale = tilePx / sharedFilmGrainBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            paint.shader?.setLocalMatrix(matrix)
        }
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
    }
}

/**
 * View-system [Drawable] rendering a base color plus fine monochrome film grain (no Velvet patches).
 */
internal class FlexGrainBackgroundDrawable(
    @param:ColorInt private val baseColor: Int,
    private val density: Float,
    private val intensity: Float = 0.55f,
) : Drawable() {
    private val basePaint = Paint().apply { color = baseColor }
    private val grainPaint = createFilmGrainPaint(intensity)
    private val matrix = Matrix()

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawRect(b, basePaint)
        val tilePx = GRAIN_TILE_DP * density
        if (tilePx > 0f) {
            val scale = tilePx / sharedFilmGrainBitmap.width.toFloat()
            matrix.setScale(scale, scale)
            grainPaint.shader?.setLocalMatrix(matrix)
        }
        canvas.drawRect(b, grainPaint)
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        grainPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
