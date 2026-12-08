/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Canover Flex desktop tab shape: a smooth **semisquircle** (top half of a superellipse with
 * G2-continuous cubic Bézier squircle shoulders and a clean flat bottom edge).
 */
class FlexCurvedTabShape(
    private val cornerRadius: Dp = 14.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { cornerRadius.toPx() }
        // Superellipse (squircle) shoulder span and G2-smooth cubic Bézier handle inset
        val s = (r * 1.42f).coerceIn(0f, minOf(w * 0.44f, h * 0.84f))
        val k = s * 0.22f

        val path = Path().apply {
            moveTo(0f, h)
            lineTo(0f, s)
            cubicTo(0f, k, k, 0f, s, 0f)
            lineTo(w - s, 0f)
            cubicTo(w - k, 0f, w, k, w, s)
            lineTo(w, h)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Crisp circular reload arrow (clean 270° arc + filled triangular arrowhead). */
@Composable
internal fun FlexReloadIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.11f
        val pad = size.minDimension * 0.17f
        drawArc(
            color = tint,
            startAngle = 35f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
        // Filled arrowhead pointing clockwise at upper-right
        val tipX = w * 0.86f
        val tipY = h * 0.38f
        val arrow = Path().apply {
            moveTo(tipX, tipY)
            lineTo(tipX - w * 0.24f, tipY - h * 0.05f)
            lineTo(tipX - w * 0.06f, tipY - h * 0.24f)
            close()
        }
        drawPath(arrow, tint, style = Fill)
    }
}

@Composable
internal fun FlexChevronIcon(
    tint: Color,
    direction: ChevronDirection,
    modifier: Modifier = Modifier.size(16.dp),
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val path = Path().apply {
            when (direction) {
                ChevronDirection.LEFT -> {
                    moveTo(w * 0.65f, h * 0.2f)
                    lineTo(w * 0.3f, h * 0.5f)
                    lineTo(w * 0.65f, h * 0.8f)
                }
                ChevronDirection.RIGHT -> {
                    moveTo(w * 0.35f, h * 0.2f)
                    lineTo(w * 0.7f, h * 0.5f)
                    lineTo(w * 0.35f, h * 0.8f)
                }
                ChevronDirection.DOWN -> {
                    moveTo(w * 0.2f, h * 0.35f)
                    lineTo(w * 0.5f, h * 0.7f)
                    lineTo(w * 0.8f, h * 0.35f)
                }
                ChevronDirection.UP -> {
                    moveTo(w * 0.2f, h * 0.65f)
                    lineTo(w * 0.5f, h * 0.3f)
                    lineTo(w * 0.8f, h * 0.65f)
                }
            }
        }
        drawPath(path, tint, style = stroke)
    }
}

internal enum class ChevronDirection { LEFT, RIGHT, DOWN, UP }

/** Authentic open-end mechanic's wrench icon for Website DevTools. */
@Composable
internal fun FlexWrenchIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Single solid Material-style wrench silhouette (open jaw top-right, rounded handle bottom-left)
        val path = Path().apply {
            moveTo(w * 0.86f, h * 0.30f)
            cubicTo(w * 0.90f, h * 0.42f, w * 0.85f, h * 0.55f, w * 0.73f, h * 0.59f)
            cubicTo(w * 0.66f, h * 0.61f, w * 0.59f, h * 0.60f, w * 0.54f, h * 0.57f)
            lineTo(w * 0.25f, h * 0.86f)
            cubicTo(w * 0.21f, h * 0.90f, w * 0.14f, h * 0.90f, w * 0.11f, h * 0.86f)
            cubicTo(w * 0.08f, h * 0.82f, w * 0.08f, h * 0.76f, w * 0.12f, h * 0.72f)
            lineTo(w * 0.41f, h * 0.43f)
            cubicTo(w * 0.38f, h * 0.37f, w * 0.38f, h * 0.29f, w * 0.41f, h * 0.22f)
            cubicTo(w * 0.46f, h * 0.12f, w * 0.59f, h * 0.08f, w * 0.70f, h * 0.13f)
            lineTo(w * 0.58f, h * 0.25f)
            lineTo(w * 0.63f, h * 0.36f)
            lineTo(w * 0.74f, h * 0.41f)
            lineTo(w * 0.86f, h * 0.30f)
            close()
        }
        drawPath(path, tint, style = Fill)
    }
}

@Composable
internal fun FlexHistoryIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.10f
        val pad = size.minDimension * 0.14f
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.5f - pad,
            style = Stroke(width = sw),
        )
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        drawLine(tint, Offset(cx, cy), Offset(cx, cy - size.minDimension * 0.22f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(cx, cy), Offset(cx + size.minDimension * 0.18f, cy + size.minDimension * 0.08f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FlexWorkspacesGridIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.095f
        val pad = size.minDimension * 0.14f
        val gap = size.minDimension * 0.10f
        val cell = (size.minDimension - pad * 2 - gap) / 2f
        val radius = CornerRadius(cell * 0.22f, cell * 0.22f)
        for (row in 0..1) {
            for (col in 0..1) {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(pad + col * (cell + gap), pad + row * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = radius,
                    style = Stroke(width = sw),
                )
            }
        }
    }
}

@Composable
internal fun FlexBookmarksIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.10f
        val path = Path().apply {
            moveTo(size.width * 0.26f, size.height * 0.16f)
            lineTo(size.width * 0.74f, size.height * 0.16f)
            lineTo(size.width * 0.74f, size.height * 0.84f)
            lineTo(size.width * 0.50f, size.height * 0.66f)
            lineTo(size.width * 0.26f, size.height * 0.84f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = sw, join = StrokeJoin.Round))
    }
}

/** Precision 6-tooth mechanical cog/gear icon (solid silhouette with flat-tipped teeth, not a sun). */
@Composable
internal fun FlexSettingsGearIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rInner = size.minDimension * 0.15f
        val rRoot = size.minDimension * 0.30f
        val rTip = size.minDimension * 0.44f
        val teeth = 6
        val step = (2.0 * PI) / teeth

        val gearPath = Path()
        for (i in 0 until teeth) {
            val base = i * step
            val a1 = base - step * 0.24
            val a2 = base - step * 0.14
            val a3 = base + step * 0.14
            val a4 = base + step * 0.24
            val p1 = Offset(cx + (rRoot * cos(a1)).toFloat(), cy + (rRoot * sin(a1)).toFloat())
            val p2 = Offset(cx + (rTip * cos(a2)).toFloat(), cy + (rTip * sin(a2)).toFloat())
            val p3 = Offset(cx + (rTip * cos(a3)).toFloat(), cy + (rTip * sin(a3)).toFloat())
            val p4 = Offset(cx + (rRoot * cos(a4)).toFloat(), cy + (rRoot * sin(a4)).toFloat())
            if (i == 0) gearPath.moveTo(p1.x, p1.y) else gearPath.lineTo(p1.x, p1.y)
            gearPath.lineTo(p2.x, p2.y)
            gearPath.lineTo(p3.x, p3.y)
            gearPath.lineTo(p4.x, p4.y)
        }
        gearPath.close()

        // Subtract center axle hole using EvenOdd fill
        val holePath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = cx - rInner,
                    top = cy - rInner,
                    right = cx + rInner,
                    bottom = cy + rInner,
                ),
            )
        }
        val combined = Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, gearPath, holePath)
        drawPath(combined, tint, style = Fill)
    }
}

/** Proper interlocking jigsaw puzzle piece icon for Extensions (classic silhouette). */
@Composable
internal fun FlexExtensionsPuzzleIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            // Top-left corner of piece body
            moveTo(w * 0.20f, h * 0.30f)
            // Top edge to top-center knob
            lineTo(w * 0.38f, h * 0.30f)
            cubicTo(w * 0.36f, h * 0.16f, w * 0.42f, h * 0.10f, w * 0.48f, h * 0.10f)
            cubicTo(w * 0.54f, h * 0.10f, w * 0.60f, h * 0.16f, w * 0.58f, h * 0.30f)
            // Top-right corner
            lineTo(w * 0.72f, h * 0.30f)
            // Right edge to right-center knob
            lineTo(w * 0.72f, h * 0.46f)
            cubicTo(w * 0.86f, h * 0.44f, w * 0.92f, h * 0.50f, w * 0.92f, h * 0.56f)
            cubicTo(w * 0.92f, h * 0.62f, w * 0.86f, h * 0.68f, w * 0.72f, h * 0.66f)
            // Bottom-right corner
            lineTo(w * 0.72f, h * 0.84f)
            // Bottom edge with concave cutout
            lineTo(w * 0.56f, h * 0.84f)
            cubicTo(w * 0.58f, h * 0.74f, w * 0.53f, h * 0.70f, w * 0.47f, h * 0.70f)
            cubicTo(w * 0.41f, h * 0.70f, w * 0.36f, h * 0.74f, w * 0.38f, h * 0.84f)
            // Bottom-left corner
            lineTo(w * 0.20f, h * 0.84f)
            // Left edge with concave cutout
            lineTo(w * 0.20f, h * 0.65f)
            cubicTo(w * 0.30f, h * 0.67f, w * 0.34f, h * 0.62f, w * 0.34f, h * 0.56f)
            cubicTo(w * 0.34f, h * 0.50f, w * 0.30f, h * 0.45f, w * 0.20f, h * 0.47f)
            close()
        }
        drawPath(path, tint, style = Fill)
    }
}

/** Classic Canover Ctrl (mouse/cursor + desktop controls) icon for the sidebar. */
@Composable
internal fun FlexCtrlControlsIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.095f
        // Desktop mouse silhouette
        val left = w * 0.24f
        val top = h * 0.12f
        val mw = w * 0.52f
        val mh = h * 0.76f
        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(mw, mh),
            cornerRadius = CornerRadius(mw * 0.5f, mw * 0.5f),
            style = Stroke(width = sw),
        )
        // Scroll wheel line
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.26f),
            end = Offset(w * 0.5f, h * 0.42f),
            strokeWidth = sw * 1.2f,
            cap = StrokeCap.Round,
        )
    }
}

/** Customise sidebar icon (vertical sidebar bar with 3 dots, matching Page 2 sketch). */
@Composable
internal fun FlexCustomizeSidebarIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.095f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.30f, h * 0.12f),
            size = Size(w * 0.40f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.10f),
            style = Stroke(width = sw),
        )
        val r = size.minDimension * 0.065f
        drawCircle(tint, radius = r, center = Offset(w * 0.5f, h * 0.30f))
        drawCircle(tint, radius = r, center = Offset(w * 0.5f, h * 0.50f))
        drawCircle(tint, radius = r, center = Offset(w * 0.5f, h * 0.70f))
    }
}

/** Trash icon for the main menu top row (matching Page 2 sketch). */
@Composable
internal fun FlexTrashIcon(tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * 0.095f
        // Lid
        drawLine(tint, Offset(w * 0.18f, h * 0.26f), Offset(w * 0.82f, h * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), strokeWidth = sw, cap = StrokeCap.Round)
        // Can body
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.28f)
            lineTo(w * 0.32f, h * 0.84f)
            lineTo(w * 0.68f, h * 0.84f)
            lineTo(w * 0.74f, h * 0.28f)
        }
        drawPath(body, tint, style = Stroke(width = sw, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.43f, h * 0.40f), Offset(w * 0.44f, h * 0.72f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.57f, h * 0.40f), Offset(w * 0.56f, h * 0.72f), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FlexSecurityLockIcon(
    tint: Color,
    isSecureHttps: Boolean,
    modifier: Modifier = Modifier.size(20.dp),
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.10f
        val bodyTop = size.height * 0.44f
        val bodyWidth = size.width * 0.58f
        val bodyHeight = size.height * 0.40f
        val bodyLeft = (size.width - bodyWidth) / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(size.minDimension * 0.08f),
            style = Stroke(width = sw),
        )
        val shackleWidth = bodyWidth * 0.62f
        val shackleLeft = (size.width - shackleWidth) / 2f
        if (isSecureHttps) {
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(shackleLeft, size.height * 0.16f),
                size = Size(shackleWidth, size.height * 0.54f),
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        } else {
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(shackleLeft, size.height * 0.12f),
                size = Size(shackleWidth, size.height * 0.54f),
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
internal fun FlexHamburgerMenuIcon(tint: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.11f
        val left = size.width * 0.16f
        val right = size.width * 0.84f
        drawLine(tint, Offset(left, size.height * 0.26f), Offset(right, size.height * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(left, size.height * 0.50f), Offset(right, size.height * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(left, size.height * 0.74f), Offset(right, size.height * 0.74f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun FlexCloseIcon(tint: Color, modifier: Modifier = Modifier.size(14.dp)) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.14f
        val p = size.minDimension * 0.22f
        drawLine(tint, Offset(p, p), Offset(size.width - p, size.height - p), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(size.width - p, p), Offset(p, size.height - p), strokeWidth = sw, cap = StrokeCap.Round)
    }
}
