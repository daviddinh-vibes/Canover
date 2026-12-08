/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.browser.desktopmode

import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableSharedFlow
import org.mozilla.fenix.theme.FenixBaseTheme
import org.mozilla.fenix.theme.LocalCanoverBaseTheme
import org.mozilla.fenix.theme.sharedVelvetGrainBitmap

internal object CanoverDesktopControlsBus {
    val toggleEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var nextId = 0L
    var activeOverlayId: Long = 0L
        private set

    fun registerOverlay(): Long {
        nextId += 1L
        activeOverlayId = nextId
        return nextId
    }

    fun activateOverlay(id: Long) {
        if (id > 0L) {
            activeOverlayId = id
        }
    }

    fun requestToggle() {
        toggleEvents.tryEmit(Unit)
    }
}

internal data class DesktopCursorColors(
    val fill: Color,
    val stroke: Color,
    val shadow: Color,
)

/**
 * Resolves the desktop pointer colors for [baseTheme].
 * Theme-specific variants (Velvet, Aqua, Aqua Dark) change the inside fill only while keeping
 * crisp pointer outlines matching `cursorlight.svg` / `cursordark.svg`.
 */
internal fun resolveDesktopCursorColors(baseTheme: FenixBaseTheme?): DesktopCursorColors =
    when (baseTheme) {
        FenixBaseTheme.VELVET ->
            DesktopCursorColors(
                fill = Color(0xFF450E18),
                stroke = Color(0xFFFFECEF),
                shadow = Color(0x59000000),
            )
        FenixBaseTheme.AQUA ->
            DesktopCursorColors(
                fill = Color(0xFF0284C7),
                stroke = Color(0xFFFFFFFF),
                shadow = Color(0x400F172A),
            )
        FenixBaseTheme.AQUA_DARK ->
            DesktopCursorColors(
                fill = Color(0xFF38BDF8),
                stroke = Color(0xFF0F172A),
                shadow = Color(0x59000000),
            )
        FenixBaseTheme.DARK,
        FenixBaseTheme.OLED,
        FenixBaseTheme.MIDNIGHT, ->
            DesktopCursorColors(
                fill = Color(0xFFFFFFFF),
                stroke = Color(0xFF0F172A),
                shadow = Color(0x59000000),
            )
        else ->
            DesktopCursorColors(
                fill = Color(0xFF1E293B),
                stroke = Color(0xFFFFFFFF),
                shadow = Color(0x380F172A),
            )
    }

/**
 * Full-viewport overlay shown in Force Desktop when the user toggles the "Ctrl" mouse button:
 * renders the virtual pointer cursor and the bottom desktop keyboard + right-side virtual trackpad.
 */
@Composable
internal fun CanoverDesktopControlsOverlay(
    bottomToolbarPaddingPx: Int,
    onCursorTap: (x: Float, y: Float, isRightClick: Boolean) -> Unit,
    onCursorTouchDown: (x: Float, y: Float) -> Unit = { _, _ -> },
    onCursorTouchMove: (x: Float, y: Float) -> Unit = { _, _ -> },
    onCursorTouchUp: (x: Float, y: Float) -> Unit = { _, _ -> },
    onCursorScroll: (x: Float, y: Float, deltaX: Float, deltaY: Float) -> Unit,
    onDispatchKey: (keyCode: Int, metaState: Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var dockSize by remember { mutableStateOf(IntSize.Zero) }
    var cursorX by remember { mutableFloatStateOf(400f) }
    var cursorY by remember { mutableFloatStateOf(360f) }
    var dockOffsetX by remember { mutableFloatStateOf(0f) }
    var dockOffsetY by remember { mutableFloatStateOf(0f) }
    var showTrackpad by remember { mutableStateOf(true) }
    var initialized by remember { mutableStateOf(false) }

    val baseTheme = LocalCanoverBaseTheme.current
    val cursorColors = remember(baseTheme) { resolveDesktopCursorColors(baseTheme) }

    fun clampDockOffset(dx: Float, dy: Float) {
        val maxX = ((containerSize.width - dockSize.width) * 0.5f).coerceAtLeast(0f)
        val minY = -(containerSize.height - dockSize.height - 24f).coerceAtLeast(0f)
        dockOffsetX = (dockOffsetX + dx).coerceIn(-maxX, maxX)
        dockOffsetY = (dockOffsetY + dy).coerceIn(minY, 0f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                containerSize = size
                if (!initialized && size.width > 0 && size.height > 0) {
                    cursorX = size.width * 0.45f
                    cursorY = size.height * 0.35f
                    initialized = true
                }
                clampDockOffset(0f, 0f)
            },
    ) {
        // Bottom desktop control dock positioned directly above the docked bottom toolbar (repositionable).
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(dockOffsetX.roundToInt(), dockOffsetY.roundToInt()) }
                .onSizeChanged {
                    dockSize = it
                    clampDockOffset(0f, 0f)
                }
                .fillMaxWidth()
                .padding(bottom = (bottomToolbarPaddingPx / androidx.compose.ui.platform.LocalDensity.current.density).dp)
                .padding(horizontal = 8.dp),
        ) {
            val hasEnoughSpaceForKeyboard = maxWidth >= 560.dp
            var showKeyboardOnCompact by remember { mutableStateOf(false) }
            val showKeyboard = !showTrackpad || hasEnoughSpaceForKeyboard || showKeyboardOnCompact

            val panelShape = RoundedCornerShape(18.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(panelShape)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                        }
                    },
                shape = panelShape,
                color = CtrlCaseColor,
                border = BorderStroke(1.dp, Color(0xFF334155)),
                shadowElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Draggable header bar for repositioning controls and toggling Keyboard / Trackpad.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(containerSize, dockSize) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    clampDockOffset(dragAmount.x, dragAmount.y)
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "⋮⋮ Move controls",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!hasEnoughSpaceForKeyboard && showTrackpad) {
                                Surface(
                                    onClick = { showKeyboardOnCompact = !showKeyboardOnCompact },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (showKeyboardOnCompact) {
                                        Color(0xFF2563EB)
                                    } else {
                                        Color(0xFF0F172A)
                                    },
                                ) {
                                    Text(
                                        text = "Keys",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF8FAFC),
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    showTrackpad = !showTrackpad
                                    if (!showTrackpad) {
                                        showKeyboardOnCompact = true
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (showTrackpad) {
                                    Color(0xFF2563EB)
                                } else {
                                    Color(0xFF0F172A)
                                },
                            ) {
                                Text(
                                    text = if (showTrackpad) "Hide pad" else "Trackpad",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFF8FAFC),
                                )
                            }
                            Surface(
                                onClick = onClose,
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF0F172A),
                            ) {
                                Text(
                                    text = "✕",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (showKeyboard) 236.dp else 188.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (showKeyboard) {
                            DesktopKeyboardPanel(
                                onDispatchKey = onDispatchKey,
                                onRepositionDrag = { dx, dy -> clampDockOffset(dx, dy) },
                                modifier = Modifier
                                    .weight(if (showTrackpad) 0.65f else 1f)
                                    .fillMaxHeight(),
                            )
                        }

                        if (showTrackpad) {
                            VirtualTrackpadPanel(
                                onMove = { dx, dy ->
                                    if (containerSize.width <= 0 || containerSize.height <= 0) return@VirtualTrackpadPanel
                                    val maxX = (containerSize.width.toFloat() - 8f).coerceAtLeast(0f)
                                    val maxY = (containerSize.height.toFloat() - 8f).coerceAtLeast(0f)
                                    cursorX = (cursorX + dx * 1.45f).coerceIn(0f, maxX)
                                    cursorY = (cursorY + dy * 1.45f).coerceIn(0f, maxY)
                                },
                                onTap = { isRightClick ->
                                    onCursorTap(cursorX, cursorY, isRightClick)
                                },
                                onHoldStart = {
                                    onCursorTouchDown(cursorX, cursorY)
                                },
                                onHoldMove = { dx, dy ->
                                    if (containerSize.width <= 0 || containerSize.height <= 0) return@VirtualTrackpadPanel
                                    val maxX = (containerSize.width.toFloat() - 8f).coerceAtLeast(0f)
                                    val maxY = (containerSize.height.toFloat() - 8f).coerceAtLeast(0f)
                                    cursorX = (cursorX + dx * 1.45f).coerceIn(0f, maxX)
                                    cursorY = (cursorY + dy * 1.45f).coerceIn(0f, maxY)
                                    onCursorTouchMove(cursorX, cursorY)
                                },
                                onHoldEnd = {
                                    onCursorTouchUp(cursorX, cursorY)
                                },
                                onScroll = { deltaX, deltaY ->
                                    onCursorScroll(cursorX, cursorY, deltaX, deltaY)
                                },
                                modifier = Modifier
                                    .weight(if (showKeyboard) 0.35f else 1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }

        // Virtual cursor rendered above the web viewport & panel when trackpad is active.
        if (showTrackpad) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val hotspotOffsetX = with(density) { (46.dp * (7.5f / 32f)).toPx() }
            val hotspotOffsetY = with(density) { (46.dp * (4.2f / 32f)).toPx() }
            CanoverDesktopCursor(
                colors = cursorColors,
                hasVelvetTexture = baseTheme == FenixBaseTheme.VELVET,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (cursorX - hotspotOffsetX).roundToInt(),
                            y = (cursorY - hotspotOffsetY).roundToInt(),
                        )
                    },
            )
        }
    }
}

@Composable
internal fun CanoverDesktopCursor(
    colors: DesktopCursorColors,
    hasVelvetTexture: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val velvetPaint = remember(hasVelvetTexture) {
        if (!hasVelvetTexture) {
            null
        } else {
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                style = Paint.Style.FILL
                shader = BitmapShader(
                    sharedVelvetGrainBitmap,
                    Shader.TileMode.REPEAT,
                    Shader.TileMode.REPEAT,
                )
            }
        }
    }
    Canvas(modifier = modifier.size(46.dp)) {
        val scaleX = size.width / 32f
        val scaleY = size.height / 32f
        val pointerPath = Path().apply {
            moveTo(7.5f, 4.2f)
            lineTo(24.2f, 16.25f)
            lineTo(16.85f, 18.75f)
            lineTo(12.45f, 25.1f)
            lineTo(10.52f, 24.83f)
            close()
        }
        withTransform({
            scale(scaleX, scaleY, pivot = Offset.Zero)
        }) {
            // Subtle shadow
            withTransform({ translate(left = 0f, top = 1.8f) }) {
                drawPath(path = pointerPath, color = colors.shadow)
            }
            // Theme-specific inside fill
            drawPath(path = pointerPath, color = colors.fill)
            if (velvetPaint != null) {
                clipPath(pointerPath) {
                    drawContext.canvas.nativeCanvas.drawRect(0f, 0f, 32f, 32f, velvetPaint)
                }
            }
            // Crisp pointer outline
            drawPath(
                path = pointerPath,
                color = colors.stroke,
                style = Stroke(width = 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

// Palette matching keyboard.svg and trackpad.svg
private val CtrlCaseColor = Color(0xFF1E293B)
private val CtrlPlateColor = Color(0xFF0F172A)
private val CtrlKeyBaseColor = Color(0xFF64748B)
private val CtrlAlphaBrush = Brush.verticalGradient(listOf(Color(0xFFF8FAFC), Color(0xFFE2E8F0)))
private val CtrlModBrush = Brush.verticalGradient(listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8)))
private val CtrlAccentBrush = Brush.verticalGradient(listOf(Color(0xFF3B82F6), Color(0xFF2563EB)))
private val CtrlLabelAlphaColor = Color(0xFF0F172A)
private val CtrlLabelSubColor = Color(0xFF475569)
private val CtrlLabelModColor = Color(0xFF1E293B)
private val CtrlLabelAccentColor = Color(0xFFFFFFFF)
private val CtrlScrollLineColor = Color(0xFFCBD5E1)
private val CtrlMidRidgeColor = Color(0xFF93C5FD)

private enum class DesktopKeyStyle {
    ALPHA,
    MODIFIER,
    ACCENT,
}

private data class DesktopKeySpec(
    val label: String,
    val keyCode: Int,
    val weight: Float = 1f,
    val style: DesktopKeyStyle = DesktopKeyStyle.ALPHA,
    val shiftedLabel: String? = null,
    val hasHomingBar: Boolean = false,
    val isSpacebar: Boolean = false,
)

private const val KEYCODE_FN_TOGGLE = -1001

@Composable
private fun DesktopKeyboardPanel(
    onDispatchKey: (keyCode: Int, metaState: Int) -> Unit,
    onRepositionDrag: (dx: Float, dy: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    var shiftActive by remember { mutableStateOf(false) }
    var superActive by remember { mutableStateOf(false) }
    var capsLockActive by remember { mutableStateOf(false) }
    var fnActive by remember { mutableStateOf(false) }

    fun currentMetaState(forLetter: Boolean): Int {
        var meta = 0
        if (ctrlActive) meta = meta or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (altActive) meta = meta or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        if (superActive) meta = meta or KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON
        val effectiveShift = if (forLetter) shiftActive xor capsLockActive else shiftActive
        if (effectiveShift) meta = meta or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        if (capsLockActive) meta = meta or KeyEvent.META_CAPS_LOCK_ON
        return meta
    }

    fun sendKey(spec: DesktopKeySpec) {
        when (spec.keyCode) {
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> ctrlActive = !ctrlActive
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> altActive = !altActive
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> shiftActive = !shiftActive
            KeyEvent.KEYCODE_META_LEFT -> superActive = !superActive
            KeyEvent.KEYCODE_CAPS_LOCK -> capsLockActive = !capsLockActive
            KEYCODE_FN_TOGGLE -> fnActive = !fnActive
            else -> {
                val isLetter = spec.label.length == 1 && spec.label[0].isLetter()
                onDispatchKey(spec.keyCode, currentMetaState(forLetter = isLetter))
                ctrlActive = false
                altActive = false
                shiftActive = false
                superActive = false
            }
        }
    }

    // Exact 60% 5-row desktop keyboard layout matching keyboard.svg (with FN layer for F-keys & arrows)
    val rows = remember(fnActive) {
        if (fnActive) {
            listOf(
                listOf(
                    DesktopKeySpec("`", KeyEvent.KEYCODE_GRAVE, 1f, DesktopKeyStyle.ACCENT, shiftedLabel = "~"),
                    DesktopKeySpec("F1", KeyEvent.KEYCODE_F1),
                    DesktopKeySpec("F2", KeyEvent.KEYCODE_F2),
                    DesktopKeySpec("F3", KeyEvent.KEYCODE_F3),
                    DesktopKeySpec("F4", KeyEvent.KEYCODE_F4),
                    DesktopKeySpec("F5", KeyEvent.KEYCODE_F5),
                    DesktopKeySpec("F6", KeyEvent.KEYCODE_F6),
                    DesktopKeySpec("F7", KeyEvent.KEYCODE_F7),
                    DesktopKeySpec("F8", KeyEvent.KEYCODE_F8),
                    DesktopKeySpec("F9", KeyEvent.KEYCODE_F9),
                    DesktopKeySpec("F10", KeyEvent.KEYCODE_F10),
                    DesktopKeySpec("F11", KeyEvent.KEYCODE_F11),
                    DesktopKeySpec("F12", KeyEvent.KEYCODE_F12),
                    DesktopKeySpec("DEL", KeyEvent.KEYCODE_FORWARD_DEL, 1.95f, DesktopKeyStyle.MODIFIER),
                ),
                listOf(
                    DesktopKeySpec("TAB ⇥", KeyEvent.KEYCODE_TAB, 1.5f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("Q", KeyEvent.KEYCODE_Q),
                    DesktopKeySpec("W", KeyEvent.KEYCODE_W),
                    DesktopKeySpec("E", KeyEvent.KEYCODE_E),
                    DesktopKeySpec("R", KeyEvent.KEYCODE_R),
                    DesktopKeySpec("T", KeyEvent.KEYCODE_T),
                    DesktopKeySpec("Y", KeyEvent.KEYCODE_Y),
                    DesktopKeySpec("U", KeyEvent.KEYCODE_U),
                    DesktopKeySpec("↑", KeyEvent.KEYCODE_DPAD_UP, style = DesktopKeyStyle.ACCENT),
                    DesktopKeySpec("O", KeyEvent.KEYCODE_O),
                    DesktopKeySpec("PGUP", KeyEvent.KEYCODE_PAGE_UP, style = DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("HOME", KeyEvent.KEYCODE_MOVE_HOME, style = DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("END", KeyEvent.KEYCODE_MOVE_END, style = DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("INS", KeyEvent.KEYCODE_INSERT, 1.45f, DesktopKeyStyle.MODIFIER),
                ),
                listOf(
                    DesktopKeySpec("CAPS", KeyEvent.KEYCODE_CAPS_LOCK, 1.8f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("A", KeyEvent.KEYCODE_A),
                    DesktopKeySpec("S", KeyEvent.KEYCODE_S),
                    DesktopKeySpec("D", KeyEvent.KEYCODE_D),
                    DesktopKeySpec("F", KeyEvent.KEYCODE_F, hasHomingBar = true),
                    DesktopKeySpec("G", KeyEvent.KEYCODE_G),
                    DesktopKeySpec("H", KeyEvent.KEYCODE_H),
                    DesktopKeySpec("←", KeyEvent.KEYCODE_DPAD_LEFT, style = DesktopKeyStyle.ACCENT),
                    DesktopKeySpec("↓", KeyEvent.KEYCODE_DPAD_DOWN, style = DesktopKeyStyle.ACCENT),
                    DesktopKeySpec("→", KeyEvent.KEYCODE_DPAD_RIGHT, style = DesktopKeyStyle.ACCENT),
                    DesktopKeySpec("PGDN", KeyEvent.KEYCODE_PAGE_DOWN, style = DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("'", KeyEvent.KEYCODE_APOSTROPHE, shiftedLabel = "\""),
                    DesktopKeySpec("ENTER ↵", KeyEvent.KEYCODE_ENTER, 2.2f, DesktopKeyStyle.ACCENT),
                ),
                listOf(
                    DesktopKeySpec("⇧ SHIFT", KeyEvent.KEYCODE_SHIFT_LEFT, 2.3f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("Z", KeyEvent.KEYCODE_Z),
                    DesktopKeySpec("X", KeyEvent.KEYCODE_X),
                    DesktopKeySpec("C", KeyEvent.KEYCODE_C),
                    DesktopKeySpec("V", KeyEvent.KEYCODE_V),
                    DesktopKeySpec("B", KeyEvent.KEYCODE_B),
                    DesktopKeySpec("N", KeyEvent.KEYCODE_N),
                    DesktopKeySpec("M", KeyEvent.KEYCODE_M),
                    DesktopKeySpec(",", KeyEvent.KEYCODE_COMMA, shiftedLabel = "<"),
                    DesktopKeySpec(".", KeyEvent.KEYCODE_PERIOD, shiftedLabel = ">"),
                    DesktopKeySpec("/", KeyEvent.KEYCODE_SLASH, shiftedLabel = "?"),
                    DesktopKeySpec("SHIFT ⇧", KeyEvent.KEYCODE_SHIFT_RIGHT, 2.75f, DesktopKeyStyle.MODIFIER),
                ),
                listOf(
                    DesktopKeySpec("CTRL", KeyEvent.KEYCODE_CTRL_LEFT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("⌘/WIN", KeyEvent.KEYCODE_META_LEFT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("ALT", KeyEvent.KEYCODE_ALT_LEFT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("", KeyEvent.KEYCODE_SPACE, 6.25f, DesktopKeyStyle.ALPHA, isSpacebar = true),
                    DesktopKeySpec("←", KeyEvent.KEYCODE_DPAD_LEFT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("FN", KEYCODE_FN_TOGGLE, 1.25f, DesktopKeyStyle.ACCENT),
                    DesktopKeySpec("↓", KeyEvent.KEYCODE_DPAD_DOWN, 1.15f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("→", KeyEvent.KEYCODE_DPAD_RIGHT, 1.2f, DesktopKeyStyle.MODIFIER),
                ),
            )
        } else {
            listOf(
                listOf(
                    DesktopKeySpec("ESC", KeyEvent.KEYCODE_ESCAPE, 1f, DesktopKeyStyle.ACCENT),
                    DesktopKeySpec("1", KeyEvent.KEYCODE_1, shiftedLabel = "!"),
                    DesktopKeySpec("2", KeyEvent.KEYCODE_2, shiftedLabel = "@"),
                    DesktopKeySpec("3", KeyEvent.KEYCODE_3, shiftedLabel = "#"),
                    DesktopKeySpec("4", KeyEvent.KEYCODE_4, shiftedLabel = "$"),
                    DesktopKeySpec("5", KeyEvent.KEYCODE_5, shiftedLabel = "%"),
                    DesktopKeySpec("6", KeyEvent.KEYCODE_6, shiftedLabel = "^"),
                    DesktopKeySpec("7", KeyEvent.KEYCODE_7, shiftedLabel = "&"),
                    DesktopKeySpec("8", KeyEvent.KEYCODE_8, shiftedLabel = "*"),
                    DesktopKeySpec("9", KeyEvent.KEYCODE_9, shiftedLabel = "("),
                    DesktopKeySpec("0", KeyEvent.KEYCODE_0, shiftedLabel = ")"),
                    DesktopKeySpec("-", KeyEvent.KEYCODE_MINUS, shiftedLabel = "_"),
                    DesktopKeySpec("=", KeyEvent.KEYCODE_EQUALS, shiftedLabel = "+"),
                    DesktopKeySpec("⌫ BKSP", KeyEvent.KEYCODE_DEL, 1.95f, DesktopKeyStyle.MODIFIER),
                ),
                listOf(
                    DesktopKeySpec("TAB ⇥", KeyEvent.KEYCODE_TAB, 1.5f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("Q", KeyEvent.KEYCODE_Q),
                    DesktopKeySpec("W", KeyEvent.KEYCODE_W),
                    DesktopKeySpec("E", KeyEvent.KEYCODE_E),
                    DesktopKeySpec("R", KeyEvent.KEYCODE_R),
                    DesktopKeySpec("T", KeyEvent.KEYCODE_T),
                    DesktopKeySpec("Y", KeyEvent.KEYCODE_Y),
                    DesktopKeySpec("U", KeyEvent.KEYCODE_U),
                    DesktopKeySpec("I", KeyEvent.KEYCODE_I),
                    DesktopKeySpec("O", KeyEvent.KEYCODE_O),
                    DesktopKeySpec("P", KeyEvent.KEYCODE_P),
                    DesktopKeySpec("[", KeyEvent.KEYCODE_LEFT_BRACKET, shiftedLabel = "{"),
                    DesktopKeySpec("]", KeyEvent.KEYCODE_RIGHT_BRACKET, shiftedLabel = "}"),
                    DesktopKeySpec("\\", KeyEvent.KEYCODE_BACKSLASH, 1.45f, DesktopKeyStyle.MODIFIER, shiftedLabel = "|"),
                ),
                listOf(
                    DesktopKeySpec("CAPS", KeyEvent.KEYCODE_CAPS_LOCK, 1.8f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("A", KeyEvent.KEYCODE_A),
                    DesktopKeySpec("S", KeyEvent.KEYCODE_S),
                    DesktopKeySpec("D", KeyEvent.KEYCODE_D),
                    DesktopKeySpec("F", KeyEvent.KEYCODE_F, hasHomingBar = true),
                    DesktopKeySpec("G", KeyEvent.KEYCODE_G),
                    DesktopKeySpec("H", KeyEvent.KEYCODE_H),
                    DesktopKeySpec("J", KeyEvent.KEYCODE_J, hasHomingBar = true),
                    DesktopKeySpec("K", KeyEvent.KEYCODE_K),
                    DesktopKeySpec("L", KeyEvent.KEYCODE_L),
                    DesktopKeySpec(";", KeyEvent.KEYCODE_SEMICOLON, shiftedLabel = ":"),
                    DesktopKeySpec("'", KeyEvent.KEYCODE_APOSTROPHE, shiftedLabel = "\""),
                    DesktopKeySpec("ENTER ↵", KeyEvent.KEYCODE_ENTER, 2.2f, DesktopKeyStyle.ACCENT),
                ),
                listOf(
                    DesktopKeySpec("⇧ SHIFT", KeyEvent.KEYCODE_SHIFT_LEFT, 2.3f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("Z", KeyEvent.KEYCODE_Z),
                    DesktopKeySpec("X", KeyEvent.KEYCODE_X),
                    DesktopKeySpec("C", KeyEvent.KEYCODE_C),
                    DesktopKeySpec("V", KeyEvent.KEYCODE_V),
                    DesktopKeySpec("B", KeyEvent.KEYCODE_B),
                    DesktopKeySpec("N", KeyEvent.KEYCODE_N),
                    DesktopKeySpec("M", KeyEvent.KEYCODE_M),
                    DesktopKeySpec(",", KeyEvent.KEYCODE_COMMA, shiftedLabel = "<"),
                    DesktopKeySpec(".", KeyEvent.KEYCODE_PERIOD, shiftedLabel = ">"),
                    DesktopKeySpec("/", KeyEvent.KEYCODE_SLASH, shiftedLabel = "?"),
                    DesktopKeySpec("SHIFT ⇧", KeyEvent.KEYCODE_SHIFT_RIGHT, 2.75f, DesktopKeyStyle.MODIFIER),
                ),
                listOf(
                    DesktopKeySpec("CTRL", KeyEvent.KEYCODE_CTRL_LEFT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("⌘/WIN", KeyEvent.KEYCODE_META_LEFT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("ALT", KeyEvent.KEYCODE_ALT_LEFT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("", KeyEvent.KEYCODE_SPACE, 6.25f, DesktopKeyStyle.ALPHA, isSpacebar = true),
                    DesktopKeySpec("ALT", KeyEvent.KEYCODE_ALT_RIGHT, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("FN", KEYCODE_FN_TOGGLE, 1.25f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("☰", KeyEvent.KEYCODE_MENU, 1.15f, DesktopKeyStyle.MODIFIER),
                    DesktopKeySpec("CTRL", KeyEvent.KEYCODE_CTRL_RIGHT, 1.2f, DesktopKeyStyle.MODIFIER),
                ),
            )
        }
    }

    // Inner recessed plate matching keyboard.svg (#0f172a)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CtrlPlateColor)
            .padding(5.dp)
            .pointerInput(ctrlActive) {
                if (ctrlActive) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onRepositionDrag(dragAmount.x, dragAmount.y)
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(3.5.dp),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                ) {
                    row.forEach { spec ->
                        val isActive =
                            when (spec.keyCode) {
                                KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> ctrlActive
                                KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> altActive
                                KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> shiftActive
                                KeyEvent.KEYCODE_META_LEFT -> superActive
                                KeyEvent.KEYCODE_CAPS_LOCK -> capsLockActive
                                KEYCODE_FN_TOGGLE -> fnActive
                                else -> false
                            }
                        val effectiveStyle = if (isActive) DesktopKeyStyle.ACCENT else spec.style
                        val faceBrush = when (effectiveStyle) {
                            DesktopKeyStyle.ALPHA -> CtrlAlphaBrush
                            DesktopKeyStyle.MODIFIER -> CtrlModBrush
                            DesktopKeyStyle.ACCENT -> CtrlAccentBrush
                        }
                        val labelColor = when (effectiveStyle) {
                            DesktopKeyStyle.ALPHA -> CtrlLabelAlphaColor
                            DesktopKeyStyle.MODIFIER -> CtrlLabelModColor
                            DesktopKeyStyle.ACCENT -> CtrlLabelAccentColor
                        }
                        val subLabelColor = if (effectiveStyle == DesktopKeyStyle.ACCENT) {
                            Color(0xFFDBEAFE)
                        } else {
                            CtrlLabelSubColor
                        }
                        val isLetter = spec.label.length == 1 && spec.label[0].isLetter()
                        val letterUppercase = shiftActive xor capsLockActive
                        val primaryText = if (isLetter) {
                            if (letterUppercase) spec.label.uppercase() else spec.label.lowercase()
                        } else {
                            spec.label
                        }

                        // Sculpted keycap with base (#64748b) + inset gradient top face
                        Box(
                            modifier = Modifier
                                .weight(spec.weight)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(CtrlKeyBaseColor)
                                .clickable { sendKey(spec) }
                                .padding(start = 1.dp, top = 1.dp, end = 1.dp, bottom = 3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(faceBrush),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    spec.isSpacebar -> {
                                        Box(
                                            modifier = Modifier
                                                .width(40.dp)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(1.5.dp))
                                                .background(Color(0xFF94A3B8)),
                                        )
                                    }
                                    spec.shiftedLabel != null -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Text(
                                                text = spec.shiftedLabel,
                                                fontSize = 8.sp,
                                                lineHeight = 9.sp,
                                                fontWeight = if (shiftActive) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (shiftActive) labelColor else subLabelColor,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = primaryText,
                                                fontSize = 11.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (shiftActive) subLabelColor else labelColor,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = primaryText,
                                                fontSize = when {
                                                    spec.style != DesktopKeyStyle.ALPHA -> 9.sp
                                                    primaryText.length > 2 -> 9.sp
                                                    else -> 11.5.sp
                                                },
                                                fontWeight = FontWeight.Bold,
                                                color = labelColor,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Clip,
                                            )
                                            if (spec.hasHomingBar) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .padding(bottom = 3.dp)
                                                        .width(10.dp)
                                                        .height(2.dp)
                                                        .clip(RoundedCornerShape(1.dp))
                                                        .background(CtrlKeyBaseColor),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Traditional trackpad layout matching trackpad.svg:
 * - Dark inner plate (#0f172a)
 * - Recessed matte glass touch surface (#f8fafc -> #e2e8f0) with subtle center crosshair
 *   and right-edge dashed scroll strip (▲ SCROLL ▼)
 * - Separate physical bottom buttons: LEFT CLICK, accent MID (scroll-drag / scroll-mode toggle),
 *   and RIGHT CLICK.
 */
@Composable
private fun VirtualTrackpadPanel(
    onMove: (dx: Float, dy: Float) -> Unit,
    onTap: (isRightClick: Boolean) -> Unit,
    onHoldStart: () -> Unit,
    onHoldMove: (dx: Float, dy: Float) -> Unit,
    onHoldEnd: () -> Unit,
    onScroll: (deltaX: Float, deltaY: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    var scrollLockActive by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CtrlPlateColor)
            .padding(5.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // 1. Dedicated Touchpad Surface (Top) with recessed bevel base (#64748b)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CtrlKeyBaseColor)
                    .padding(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 3.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(CtrlAlphaBrush),
                ) {
                    // Main matte/glass touch area with subtle center orientation crosshair
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(scrollLockActive) {
                                val slop = viewConfiguration.touchSlop
                                val doubleTapWindowMs = 230L
                                var lastTapUpTimeMs = 0L
                                var pendingSingleTapJob: Job? = null
                                var pendingHoldEndJob: Job? = null

                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    if (pendingHoldEndJob?.isActive == true) {
                                        pendingHoldEndJob?.cancel()
                                        pendingHoldEndJob = null
                                        onHoldEnd()
                                    }
                                    val nowMs = System.currentTimeMillis()
                                    val isDoubleTapHold =
                                        !scrollLockActive && (nowMs - lastTapUpTimeMs) <= doubleTapWindowMs
                                    var holdEnded = false
                                    if (isDoubleTapHold) {
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = null
                                        onHoldStart()
                                    }

                                    var totalDist = 0f
                                    var usedTwoFingerScroll = false
                                    val holdStartTimeMs = nowMs

                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pressedChanges = event.changes.filter { it.pressed }
                                            if (pressedChanges.isEmpty()) {
                                                event.changes.forEach { it.consume() }
                                                break
                                            }

                                            if (pressedChanges.size >= 2 && !isDoubleTapHold) {
                                                usedTwoFingerScroll = true
                                                val avgDeltaX = pressedChanges
                                                    .map { it.positionChange().x }
                                                    .average()
                                                    .toFloat()
                                                val avgDeltaY = pressedChanges
                                                    .map { it.positionChange().y }
                                                    .average()
                                                    .toFloat()
                                                if (avgDeltaX != 0f || avgDeltaY != 0f) {
                                                    onScroll(avgDeltaX, avgDeltaY)
                                                }
                                                event.changes.forEach { it.consume() }
                                            } else {
                                                val change = pressedChanges.first()
                                                val delta = change.positionChange()
                                                if (delta != Offset.Zero) {
                                                    totalDist += delta.getDistance()
                                                    when {
                                                        scrollLockActive -> onScroll(delta.x, delta.y)
                                                        isDoubleTapHold -> onHoldMove(delta.x, delta.y)
                                                        !usedTwoFingerScroll -> onMove(delta.x, delta.y)
                                                    }
                                                }
                                                change.consume()
                                            }
                                        }

                                        if (isDoubleTapHold) {
                                            val heldMs = System.currentTimeMillis() - holdStartTimeMs
                                            val remainingLongPressMs = (580L - heldMs).coerceAtLeast(0L)
                                            if (remainingLongPressMs > 0L && totalDist <= slop) {
                                                pendingHoldEndJob = coroutineScope.launch {
                                                    delay(remainingLongPressMs)
                                                    holdEnded = true
                                                    onHoldEnd()
                                                }
                                            } else {
                                                holdEnded = true
                                                onHoldEnd()
                                            }
                                            lastTapUpTimeMs = 0L
                                        } else if (!scrollLockActive && !usedTwoFingerScroll && totalDist <= slop) {
                                            lastTapUpTimeMs = System.currentTimeMillis()
                                            pendingSingleTapJob?.cancel()
                                            pendingSingleTapJob = coroutineScope.launch {
                                                delay(doubleTapWindowMs)
                                                onTap(false)
                                            }
                                        }
                                    } finally {
                                        if (isDoubleTapHold && !holdEnded && pendingHoldEndJob?.isActive != true) {
                                            holdEnded = true
                                            onHoldEnd()
                                        }
                                    }
                                }
                            },
                    ) {
                        // Subtle center orientation crosshair from trackpad.svg
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val arm = 8.dp.toPx()
                            val strokeW = 1.5.dp.toPx()
                            val crosshairColor = if (scrollLockActive) Color(0xFF3B82F6) else CtrlScrollLineColor
                            drawLine(
                                color = crosshairColor,
                                start = Offset(cx - arm, cy),
                                end = Offset(cx + arm, cy),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = crosshairColor,
                                start = Offset(cx, cy - arm),
                                end = Offset(cx, cy + arm),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Traditional Right-Edge Scroll Strip (dashed divider + ▲ SCROLL ▼)
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val deltaY = change.positionChange().y
                                        if (deltaY != 0f) {
                                            onScroll(0f, deltaY)
                                        }
                                        change.consume()
                                    }
                                }
                            },
                    ) {
                        // Dashed vertical separator
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val padY = 8.dp.toPx()
                            drawLine(
                                color = CtrlScrollLineColor,
                                start = Offset(0.75.dp.toPx(), padY),
                                end = Offset(0.75.dp.toPx(), (size.height - padY).coerceAtLeast(padY)),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "▲",
                                fontSize = 8.sp,
                                color = CtrlKeyBaseColor,
                            )
                            Text(
                                text = "SCROLL",
                                fontSize = 7.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CtrlKeyBaseColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.rotate(-90f),
                            )
                            Text(
                                text = "▼",
                                fontSize = 8.sp,
                                color = CtrlKeyBaseColor,
                            )
                        }
                    }
                }
            }

            // 2. Separate Physical Click Buttons (Bottom Row matching trackpad.svg)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // LEFT CLICK button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(CtrlKeyBaseColor)
                        .clickable { onTap(false) }
                        .padding(start = 1.5.dp, top = 1.5.dp, end = 1.5.dp, bottom = 3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(CtrlModBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "LEFT CLICK",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CtrlLabelModColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // MID button (Accent blue with tactile ridge — tap toggles 2D scroll lock, drag scrolls immediately)
                Box(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (scrollLockActive) Color(0xFF93C5FD) else CtrlKeyBaseColor)
                        .pointerInput(Unit) {
                            val slop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                var moved = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    val delta = change.positionChange()
                                    if (delta != Offset.Zero) {
                                        moved += delta.getDistance()
                                        onScroll(delta.x, delta.y)
                                    }
                                    change.consume()
                                }
                                if (moved <= slop) {
                                    scrollLockActive = !scrollLockActive
                                }
                            }
                        }
                        .padding(start = 1.5.dp, top = 1.5.dp, end = 1.5.dp, bottom = 3.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(CtrlAccentBrush),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(if (scrollLockActive) Color.White else CtrlMidRidgeColor),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "MID",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CtrlLabelAccentColor,
                            maxLines = 1,
                        )
                    }
                }

                // RIGHT CLICK button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(CtrlKeyBaseColor)
                        .clickable { onTap(true) }
                        .padding(start = 1.5.dp, top = 1.5.dp, end = 1.5.dp, bottom = 3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(CtrlModBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "RIGHT CLICK",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CtrlLabelModColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
