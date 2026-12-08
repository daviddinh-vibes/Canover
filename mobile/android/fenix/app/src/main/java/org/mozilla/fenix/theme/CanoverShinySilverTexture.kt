/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

private const val WHITE_DUST_TILE_PX = 128
private const val WHITE_DUST_TILE_DP = 68f

/**
 * Shared seamless dense white metallic-flake dust tile for Space Purple buttons.
 * Masked to sparkle right inside and very close to the diagonal shine band.
 */
private val sharedWhiteDustBitmap: Bitmap by lazy {
    val bmp = Bitmap.createBitmap(WHITE_DUST_TILE_PX, WHITE_DUST_TILE_PX, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(WHITE_DUST_TILE_PX * WHITE_DUST_TILE_PX)
    var state = 0x4C91E73B
    fun nextRand(): Int {
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        return state and 0x7FFFFFFF
    }

    // Very dense fine white metallic-flake dust (~1,600 motes across 128x128 tile)
    for (i in 0 until 1600) {
        val x = nextRand() % WHITE_DUST_TILE_PX
        val y = nextRand() % WHITE_DUST_TILE_PX
        val bright = nextRand() % 100
        val alpha = when {
            bright < 22 -> 215 + (nextRand() % 40) // crisp glittering pinpoint
            bright < 56 -> 135 + (nextRand() % 75) // medium flake
            else -> 65 + (nextRand() % 70) // fine micro-dust
        }
        pixels[y * WHITE_DUST_TILE_PX + x] = Color.argb(alpha, 255, 255, 255)
        if (bright < 12) {
            val halo = Color.argb((alpha * 0.40f).roundToInt(), 248, 246, 255)
            val nx = (x + 1) % WHITE_DUST_TILE_PX
            val ny = (y + 1) % WHITE_DUST_TILE_PX
            if (pixels[y * WHITE_DUST_TILE_PX + nx] == 0) pixels[y * WHITE_DUST_TILE_PX + nx] = halo
            if (pixels[ny * WHITE_DUST_TILE_PX + x] == 0) pixels[ny * WHITE_DUST_TILE_PX + x] = halo
        }
    }
    bmp.setPixels(pixels, 0, WHITE_DUST_TILE_PX, 0, 0, WHITE_DUST_TILE_PX, WHITE_DUST_TILE_PX)
    bmp
}

/** Luminous white-lavender icon/text color for Space Purple glossy buttons. */
val SpacePurpleButtonContentColor = androidx.compose.ui.graphics.Color(0xFFF7F4FF)

/** High-contrast luminous coral tint for warning/insecure icons on Space Purple buttons. */
val SpacePurpleButtonErrorColor = androidx.compose.ui.graphics.Color(0xFFFF9FB0)

/**
 * Computes a luminous metallic color from [accentArgb] matching [targetLuminance] (WCAG relative
 * luminance in `0.0..1.0`) via binary search on HSL lightness. This ensures high-luminance hues
 * like Green, Cyan, and Yellow achieve the exact same deep, rich cosmic-metallic depth as Violet
 * instead of washing out into neon mint or bright yellow.
 */
@ColorInt
private fun deriveMetallicStop(
    @ColorInt accentArgb: Int,
    targetLuminance: Double,
    satBoost: Float = 1f,
): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accentArgb, hsl)
    val baseSat = hsl[1]
    hsl[1] = if (baseSat < 0.08f) {
        baseSat
    } else {
        (baseSat * satBoost).coerceIn(0.42f, 0.78f)
    }
    var low = 0.04f
    var high = 0.88f
    var bestColor = accentArgb
    repeat(10) {
        val mid = (low + high) * 0.5f
        hsl[2] = mid
        val candidate = ColorUtils.HSLToColor(hsl)
        bestColor = candidate
        if (ColorUtils.calculateLuminance(candidate) < targetLuminance) {
            low = mid
        } else {
            high = mid
        }
    }
    return bestColor
}

/**
 * Draws a luminous **Silvera** cosmic-metallic button background tinted by the active
 * [MaterialTheme.colorScheme.primary] accent color (+15% contrast, no dark corner) with
 * refined diagonal luster and dense white metallic-flake dust concentrated inside and
 * very close to the shine band.
 */
@Composable
fun Modifier.canoverSpacePurpleButtonBackground(cornerRadius: Dp = 14.dp): Modifier {
    val accentArgb = MaterialTheme.colorScheme.primary.toArgb()
    val basePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val sheenPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val dustPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val borderPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
    }
    val cachedDim = remember { floatArrayOf(-1f, -1f) }
    val cachedAccent = remember { intArrayOf(0) }
    val rect = remember { RectF() }
    val borderRect = remember { RectF() }

    return drawBehind {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawBehind

        val strokePx = (0.9f * density).coerceAtLeast(1f)
        val rPx = cornerRadius.toPx().coerceAtMost(minOf(w, h) * 0.5f)

        if (cachedDim[0] != w || cachedDim[1] != h || cachedAccent[0] != accentArgb) {
            cachedDim[0] = w
            cachedDim[1] = h
            cachedAccent[0] = accentArgb

            val topLeftColor = deriveMetallicStop(accentArgb, targetLuminance = 0.068, satBoost = 0.92f)
            val shineHighlightColor = deriveMetallicStop(accentArgb, targetLuminance = 0.145, satBoost = 1.05f)
            val troughColor = deriveMetallicStop(accentArgb, targetLuminance = 0.032, satBoost = 0.96f)
            val bounceColor = deriveMetallicStop(accentArgb, targetLuminance = 0.098, satBoost = 0.96f)
            val rimLightColor = ColorUtils.setAlphaComponent(deriveMetallicStop(accentArgb, targetLuminance = 0.62, satBoost = 0.55f), 96)
            val rimMidColor = ColorUtils.setAlphaComponent(deriveMetallicStop(accentArgb, targetLuminance = 0.34, satBoost = 0.45f), 40)
            val rimDarkColor = ColorUtils.setAlphaComponent(deriveMetallicStop(accentArgb, targetLuminance = 0.020, satBoost = 0.65f), 58)

            // 1. Luminous accent-driven cosmic metallic base (+15% contrast, no dark corner)
            basePaint.shader = LinearGradient(
                0f,
                0f,
                w,
                h,
                intArrayOf(
                    topLeftColor,
                    shineHighlightColor,
                    troughColor,
                    bounceColor,
                ),
                floatArrayOf(0f, 0.34f, 0.74f, 1f),
                Shader.TileMode.CLAMP,
            )

            // 2. High-contrast diagonal metallic luster (+15%)
            sheenPaint.shader = LinearGradient(
                0f,
                0f,
                w,
                h,
                intArrayOf(
                    Color.argb(48, 248, 248, 255),
                    Color.argb(94, 255, 255, 255),
                    Color.argb(16, 232, 232, 248),
                    Color.TRANSPARENT,
                    Color.argb(32, 238, 238, 252),
                ),
                floatArrayOf(0f, 0.24f, 0.46f, 0.70f, 1f),
                Shader.TileMode.CLAMP,
            )

            // 3. Dense white cosmic dust masked tightly to the diagonal shine band (metallic flake sparkle)
            val dustTileShader = BitmapShader(
                sharedWhiteDustBitmap,
                Shader.TileMode.REPEAT,
                Shader.TileMode.REPEAT,
            ).apply {
                val tilePx = WHITE_DUST_TILE_DP * density
                if (tilePx > 0f) {
                    val scale = tilePx / sharedWhiteDustBitmap.width.toFloat()
                    setLocalMatrix(Matrix().apply { setScale(scale, scale) })
                }
            }
            val shineBandMask = LinearGradient(
                0f,
                0f,
                w,
                h,
                intArrayOf(
                    Color.argb(45, 255, 255, 255),
                    Color.argb(215, 255, 255, 255),
                    Color.argb(255, 255, 255, 255),
                    Color.argb(185, 255, 255, 255),
                    Color.argb(24, 255, 255, 255),
                    Color.TRANSPARENT,
                    Color.argb(85, 255, 255, 255),
                ),
                floatArrayOf(0f, 0.16f, 0.25f, 0.36f, 0.50f, 0.74f, 1f),
                Shader.TileMode.CLAMP,
            )
            dustPaint.shader = ComposeShader(dustTileShader, shineBandMask, PorterDuff.Mode.DST_IN)

            // 4. Subtle accent-tinted specular hairline rim
            borderPaint.strokeWidth = strokePx
            borderPaint.shader = LinearGradient(
                0f,
                0f,
                w,
                h,
                intArrayOf(
                    rimLightColor,
                    rimMidColor,
                    rimDarkColor,
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP,
            )
        }

        val native = drawContext.canvas.nativeCanvas
        rect.set(0f, 0f, w, h)
        native.drawRoundRect(rect, rPx, rPx, basePaint)
        native.drawRoundRect(rect, rPx, rPx, sheenPaint)
        native.drawRoundRect(rect, rPx, rPx, dustPaint)

        val halfStroke = strokePx * 0.5f
        borderRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
        native.drawRoundRect(
            borderRect,
            (rPx - halfStroke).coerceAtLeast(0f),
            (rPx - halfStroke).coerceAtLeast(0f),
            borderPaint,
        )
    }
}

private fun scaleAlpha(alpha: Int, intensity: Float): Int =
    (alpha * intensity.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)

/**
 * Classic metallic chrome-silver reflection curve: rich cool silver body with a focused
 * bright specular gleam that drops briskly into a cool steel reflection horizon and rises
 * into a soft secondary bounce sheen — unmistakable shiny metal without washing out to white.
 */
private fun buildPolishedSilverSheen(width: Float, height: Float, intensity: Float): LinearGradient {
    val colors = intArrayOf(
        Color.argb(scaleAlpha(76, intensity), 56, 64, 82),
        Color.argb(scaleAlpha(110, intensity), 220, 228, 242),
        Color.argb(scaleAlpha(188, intensity), 255, 255, 255),
        Color.argb(scaleAlpha(108, intensity), 44, 52, 68),
        Color.argb(scaleAlpha(64, intensity), 64, 73, 92),
        Color.argb(scaleAlpha(118, intensity), 232, 239, 252),
        Color.argb(scaleAlpha(84, intensity), 50, 58, 76),
    )
    val positions = floatArrayOf(0f, 0.14f, 0.22f, 0.36f, 0.58f, 0.80f, 1f)
    return LinearGradient(
        0f,
        0f,
        width,
        height,
        colors,
        positions,
        Shader.TileMode.CLAMP,
    )
}

/**
 * Razor-crisp 3dp specular top-edge bevel highlight (like light catching a polished metal edge).
 */
private fun buildTopEdgeBevel(height: Float, density: Float, intensity: Float): LinearGradient {
    val bevelHeight = (3f * density).coerceIn(1f, height.coerceAtLeast(1f))
    return LinearGradient(
        0f,
        0f,
        0f,
        bevelHeight,
        intArrayOf(
            Color.argb(scaleAlpha(195, intensity), 255, 255, 255),
            Color.TRANSPARENT,
        ),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
}

/**
 * Draws a shiny polished metallic silver finish (high-contrast chrome-silver reflection curve +
 * crisp specular top-edge bevel) behind a composable.
 */
@Composable
internal fun Modifier.canoverShinySilverBackground(intensity: Float = 0.90f): Modifier {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0f) return this
    val sheenPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bevelPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val cachedDim = remember { floatArrayOf(-1f, -1f) }

    return drawBehind {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawBehind

        if (cachedDim[0] != w || cachedDim[1] != h) {
            cachedDim[0] = w
            cachedDim[1] = h
            sheenPaint.shader = buildPolishedSilverSheen(w, h, clamped)
            bevelPaint.shader = buildTopEdgeBevel(h, density, clamped)
        }

        val native = drawContext.canvas.nativeCanvas
        native.drawRect(0f, 0f, w, h, sheenPaint)
        native.drawRect(0f, 0f, w, (3f * density).coerceAtMost(h), bevelPaint)
    }
}

/**
 * View-system [Drawable] rendering a shiny polished metallic silver surface.
 */
internal class CanoverShinySilverBackgroundDrawable(
    @param:ColorInt private val baseColor: Int,
    private val density: Float,
    private val intensity: Float = 0.90f,
) : Drawable() {
    private val basePaint = Paint().apply { color = baseColor }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastW = -1
    private var lastH = -1

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return

        if (w != lastW || h != lastH) {
            lastW = w
            lastH = h
            sheenPaint.shader = buildPolishedSilverSheen(w.toFloat(), h.toFloat(), intensity)
            bevelPaint.shader = buildTopEdgeBevel(h.toFloat(), density, intensity)
        }

        canvas.drawRect(b, basePaint)
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), sheenPaint)
        canvas.drawRect(0f, 0f, w.toFloat(), (3f * density).coerceAtMost(h.toFloat()), bevelPaint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        sheenPaint.alpha = alpha
        bevelPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        sheenPaint.colorFilter = colorFilter
        bevelPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
