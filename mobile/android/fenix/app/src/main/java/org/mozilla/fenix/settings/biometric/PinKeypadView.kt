/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.util.AttributeSet
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.VisibleForTesting
import kotlin.math.exp
import kotlin.math.sin
import org.mozilla.fenix.R
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.mozilla.fenix.utils.SystemMotionSettings

/**
 * The Canover PIN pad, drawn straight onto the canvas so it always matches the design files
 * (pindark.svg / pinlight.svg) regardless of the app theme, button styling or Material theming.
 *
 * The design is a rounded card holding a PIN display bar (padlock, four dots, clear button) and a
 * 3x4 key grid: digits 1-9, then the confirm tick, 0 and backspace. Following Material/Android
 * numeric keypad standards, the 1-2-3 grid layout intentionally remains left-to-right under RTL
 * locales while surrounding host labels and announcements adapt to the locale direction.
 * Colours follow the active theme's light or dark mode; its accent is reserved for the filled dots.
 *
 * Everything is drawn in design units (the 500x560 viewBox of the SVG) and uniformly scaled to the
 * view, so the proportions stay correct on phones and tablets.
 *
 * Motion is deliberately soft: presses ease in and out with a critically damped curve (no overshoot,
 * no bounce), a ripple blooms inside the touched key on release, dots grow into place, and the
 * padlock breathes almost imperceptibly. Every animated value uses the same easing, so the parts
 * move as if through the same liquid. Animation is switched off when either system animation scale
 * is 0 (prefers-reduced-motion), and the frame loop idles when there is nothing to animate.
 */
class PinKeypadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    /** Called with the entered PIN whenever the user submits a valid one. */
    var onPinCompleted: ((String) -> Unit)? = null

    /** Called whenever the entered digits change (before any auto-submit check). */
    var onPinChanged: ((String) -> Unit)? = null

    /**
     * When false every key press is ignored, touch and hardware alike. Used while a wrong-PIN
     * lockout is running; the pad keeps rendering and animating so the layout does not jump.
     */
    var inputEnabled = true
        set(value) {
            if (field == value) return
            field = value
            sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        }

    /**
     * Whether the confirm (tick) key in the bottom-left cell is drawn and interactive.
     * Unlock prompts set this to false because the PIN auto-submits once [submitLength] digits
     * are entered; PIN setup leaves it true so the user can choose a 4-to-8-digit PIN.
     */
    var showConfirmKey = true
        set(value) {
            if (field == value) return
            field = value
            if (!value && pressed?.label == CONFIRM) {
                pressed = null
            }
            invalidate()
            sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        }

    /**
     * When set, the PIN is submitted automatically as soon as this many digits have been typed.
     * The lock screen sets it to the stored PIN length; PIN setup leaves it null so the user
     * taps the confirm key instead.
     */
    var submitLength: Int? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        }

    /** Overrides the dot count; otherwise the saved submit length or full PIN capacity is used. */
    var displayDotCount: Int? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        }

    /** Test seam for verifying that the sound preference gates click playback. */
    internal var keySoundEffectForTesting: (() -> Unit)? = null

    private val soundPreferences = context.getSharedPreferences(Settings.FENIX_PREFERENCES, Context.MODE_PRIVATE)
    private var keySoundsEnabled = true
    private var soundPreferenceListenerRegistered = false
    private val soundPreferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
        if (key == context.getString(R.string.pref_key_pin_key_sounds)) {
            keySoundsEnabled = preferences.getBoolean(key, true)
        }
    }

    private var entered = ""

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = scaledDesignTextSize()
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val tempRect = RectF()
    private val iconPath = Path()
    private val ripplePath = Path()

    private var palette = PinEntryPalette.forContext(context)
    private var paletteUiMode = context.resources.configuration.uiMode
    private var pressed: Key? = null

    private val keys: List<Key> = listOf(
        Key(KEY_COLUMNS[0], KEY_ROWS[0], "1"),
        Key(KEY_COLUMNS[1], KEY_ROWS[0], "2"),
        Key(KEY_COLUMNS[2], KEY_ROWS[0], "3"),
        Key(KEY_COLUMNS[0], KEY_ROWS[1], "4"),
        Key(KEY_COLUMNS[1], KEY_ROWS[1], "5"),
        Key(KEY_COLUMNS[2], KEY_ROWS[1], "6"),
        Key(KEY_COLUMNS[0], KEY_ROWS[2], "7"),
        Key(KEY_COLUMNS[1], KEY_ROWS[2], "8"),
        Key(KEY_COLUMNS[2], KEY_ROWS[2], "9"),
        Key(KEY_COLUMNS[1], KEY_ROWS[3], "0"),
        Key(KEY_COLUMNS[2], KEY_ROWS[3], BACKSPACE),
        // The design leaves this cell empty; it holds the confirm key so PINs can be 4-8 digits.
        Key(KEY_COLUMNS[0], KEY_ROWS[3], CONFIRM),
    )

    /** Screen-reader actions mirror all visible keys without exposing the entered PIN digits. */
    private val accessibilityActions = keys.map { key ->
        val actionId = when (key.label) {
            BACKSPACE -> R.id.pin_key_action_delete
            CONFIRM -> R.id.pin_key_action_submit
            else -> DIGIT_ACCESSIBILITY_ACTION_IDS.getValue(key.label)
        }
        val label = when (key.label) {
            BACKSPACE -> context.getString(R.string.app_lock_accessibility_delete)
            CONFIRM -> context.getString(R.string.app_lock_accessibility_submit)
            else -> context.getString(R.string.app_lock_accessibility_enter_digit, key.label)
        }
        AccessibilityActionSpec(actionId, label, key)
    } + AccessibilityActionSpec(
        R.id.pin_key_action_clear,
        context.getString(R.string.app_lock_accessibility_clear),
        CLEAR_KEY,
    )

    // ---- Motion state -------------------------------------------------------------------------
    // Per-key press progress (0 = idle, 1 = fully pressed), eased towards the target every frame.
    private val keyPress = FloatArray(keys.size)
    // Per-dot fill progress, so dots grow into place instead of snapping.
    private val dotFill = FloatArray(AppPinManager.MAX_PIN_LENGTH)
    // Clear-button press progress (the "x" in the display bar).
    private var clearPress = 0f
    // Ripples blooming inside a key after it was released.
    private val ripples = mutableListOf<Ripple>()
    // Padlock breathing phase, 0..1 over BREATH_PERIOD_SECONDS.
    private var breathPhase = 0f
    private var animationsEnabled = true
    private var loopRunning = false
    private var lastFrameNanos = 0L
    private var isWindowFocused = false
    private var isWindowVisible = true

    private val frameCallback = Choreographer.FrameCallback { frameTimeNanos ->
        loopRunning = false
        if (!shouldAnimateFrames()) {
            lastFrameNanos = 0L
            return@FrameCallback
        }

        val deltaSeconds = if (lastFrameNanos == 0L) {
            DEFAULT_FRAME_SECONDS
        } else {
            (frameTimeNanos - lastFrameNanos) / NANOS_PER_SECOND
        }
        lastFrameNanos = frameTimeNanos
        val step = deltaSeconds.coerceIn(0f, MAX_FRAME_SECONDS)

        var busy = false

        val pressedIndex = keys.indexOfFirst { it === pressed }
        keys.indices.forEach { index ->
            val target = if (index == pressedIndex) 1f else 0f
            val next = ease(keyPress[index], target, PRESS_RATE, step)
            if (next != keyPress[index]) {
                keyPress[index] = next
                busy = true
            }
        }

        val clearTarget = if (pressed === CLEAR_KEY) 1f else 0f
        val clearNext = ease(clearPress, clearTarget, PRESS_RATE, step)
        if (clearNext != clearPress) {
            clearPress = clearNext
            busy = true
        }

        dotFill.indices.forEach { index ->
            val target = if (index < entered.length) 1f else 0f
            val next = ease(dotFill[index], target, DOT_RATE, step)
            if (next != dotFill[index]) {
                dotFill[index] = next
                busy = true
            }
        }

        val iterator = ripples.iterator()
        while (iterator.hasNext()) {
            val ripple = iterator.next()
            ripple.progress += step / RIPPLE_SECONDS
            if (ripple.progress >= 1f) iterator.remove() else busy = true
        }

        // Gentle breathing of the padlock; it settles while a key is being pressed so the two
        // motions never fight each other.
        breathPhase = (breathPhase + step / BREATH_PERIOD_SECONDS) % 1f
        busy = true

        invalidate()
        if (busy && shouldAnimateFrames()) scheduleFrame() else lastFrameNanos = 0L
    }

    // Design-units to pixels scale plus centring offsets, set in onSizeChanged.
    private var unitScale = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    init {
        keySoundsEnabled = soundPreferences.getBoolean(context.getString(R.string.pref_key_pin_key_sounds), true)
        soundPreferences.registerOnSharedPreferenceChangeListener(soundPreferenceListener)
        soundPreferenceListenerRegistered = true
        isClickable = true
        isFocusable = true
        // Hold focus in touch mode too, so hardware-keyboard/a11y key entry reaches onKeyDown;
        // suppress the default focus highlight, the drawn design has no focused state.
        isFocusableInTouchMode = true
        defaultFocusHighlightEnabled = false
        animationsEnabled = !SystemMotionSettings.isReducedMotion(context)
    }

    /** Clears the entered digits back to empty dots. */
    fun reset() {
        entered = ""
        startAnimating()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        val defaultWidth = (DEFAULT_WIDTH_DP * density).toInt()
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)

        val maxWidth = if (widthMode == MeasureSpec.UNSPECIFIED) {
            defaultWidth
        } else {
            MeasureSpec.getSize(widthMeasureSpec)
        }
        val screenHeightCap = (
            resources.displayMetrics.heightPixels - (RESERVED_VERTICAL_CHROME_DP * density).toInt()
            ).coerceAtLeast((MIN_PAD_HEIGHT_DP * density).toInt())

        // Grow to the largest pad that still fits the height on offer, so it fills the screen in
        // portrait without overflowing in landscape (even inside a ScrollView).
        val availableHeight = when (heightMode) {
            MeasureSpec.EXACTLY -> MeasureSpec.getSize(heightMeasureSpec)
            MeasureSpec.AT_MOST -> minOf(MeasureSpec.getSize(heightMeasureSpec), screenHeightCap)
            else -> screenHeightCap
        }
        val widthFromHeight = (availableHeight * DESIGN_WIDTH / DESIGN_HEIGHT).toInt()

        val width = minOf(maxWidth, widthFromHeight).coerceAtLeast(1)
        setMeasuredDimension(width, (width * DESIGN_HEIGHT / DESIGN_WIDTH).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Keep the design aspect ratio and centre it in whatever space we were given.
        unitScale = minOf(w / DESIGN_WIDTH, h / DESIGN_HEIGHT)
        offsetX = (w - DESIGN_WIDTH * unitScale) / 2f
        offsetY = (h - DESIGN_HEIGHT * unitScale) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        refreshPaletteIfNeeded()

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(unitScale, unitScale)

        drawCard(canvas)
        drawDisplayBar(canvas)
        drawKeys(canvas)

        canvas.restore()
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        val dotCount = displayDotCount ?: submitLength ?: AppPinManager.MAX_PIN_LENGTH
        info.className = "android.view.View"
        info.contentDescription = context.getString(
            R.string.app_lock_accessibility_keypad_description,
            entered.length,
            dotCount,
        )
        info.hintText = context.getString(R.string.app_lock_accessibility_keypad_hint)
        info.isClickable = true
        info.isEnabled = inputEnabled
        if (inputEnabled) {
            accessibilityActions
                .filterNot { it.key.label == CONFIRM && (!showConfirmKey || !canSubmit()) }
                .forEach { action ->
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction(action.id, action.label))
                }
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val accessibilityAction = accessibilityActions.firstOrNull { it.id == action }
            ?: return super.performAccessibilityAction(action, arguments)
        if (!inputEnabled || (accessibilityAction.key.label == CONFIRM && (!showConfirmKey || !canSubmit()))) {
            return false
        }

        addRipple(accessibilityAction.key)
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        playKeySoundEffect()
        performClick()
        onKey(accessibilityAction.key)
        return true
    }

    private fun playKeySoundEffect() {
        if (keySoundsEnabled) {
            keySoundEffectForTesting?.invoke() ?: playSoundEffect(SoundEffectConstants.CLICK)
        }
    }

    private fun drawCard(canvas: Canvas) {
        tempRect.set(
            CARD_INSET,
            CARD_INSET,
            DESIGN_WIDTH - CARD_INSET,
            DESIGN_HEIGHT - CARD_INSET,
        )
        fillPaint.shader = LinearGradient(
            0f,
            tempRect.top,
            0f,
            tempRect.bottom,
            palette.cardTop,
            palette.cardBottom,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(tempRect, CARD_RADIUS, CARD_RADIUS, fillPaint)
        fillPaint.shader = null

        strokePaint.color = palette.cardStroke
        strokePaint.strokeWidth = 1.5f
        canvas.drawRoundRect(tempRect, CARD_RADIUS, CARD_RADIUS, strokePaint)

        // Inner hairline highlight: the slight glass edge from the design.
        tempRect.set(
            tempRect.left + 1f,
            tempRect.top + 1f,
            tempRect.right - 1f,
            tempRect.bottom - 1f,
        )
        strokePaint.color = palette.cardHighlight
        strokePaint.strokeWidth = 1f
        canvas.drawRoundRect(tempRect, CARD_RADIUS - 1f, CARD_RADIUS - 1f, strokePaint)
    }

    private fun drawDisplayBar(canvas: Canvas) {
        tempRect.set(DISPLAY_LEFT, DISPLAY_TOP, DISPLAY_RIGHT, DISPLAY_BOTTOM)
        fillPaint.shader = null
        fillPaint.color = palette.displayFill
        canvas.drawRoundRect(tempRect, DISPLAY_RADIUS, DISPLAY_RADIUS, fillPaint)

        strokePaint.color = palette.displayStroke
        strokePaint.strokeWidth = 1.5f
        canvas.drawRoundRect(tempRect, DISPLAY_RADIUS, DISPLAY_RADIUS, strokePaint)

        drawPadlock(canvas)
        drawDots(canvas)
        drawClearButton(canvas)
    }

    /**
     * The padlock at the start of the display bar, same geometry as the design files.
     *
     * It "breathes": an almost imperceptible scale and opacity cycle that pauses whenever a key is
     * being pressed, so the two motions never compete.
     */
    private fun drawPadlock(canvas: Canvas) {
        val breath = sin(breathPhase * TWO_PI)
        // Breathing fades out while the user is touching the pad.
        val calm = 1f - (keyPress.maxOrNull() ?: 0f).coerceIn(0f, 1f) * 0.75f
        val scale = 1f + BREATH_SCALE * breath * calm

        iconPaint.color = palette.iconColor
        iconPaint.alpha = (255 * (1f + BREATH_ALPHA * breath * calm)).toInt().coerceIn(0, 255)
        iconPaint.strokeWidth = 2f

        canvas.save()
        canvas.translate(LOCK_X + LOCK_CENTER_X, LOCK_Y + LOCK_CENTER_Y)
        canvas.scale(scale, scale)
        canvas.translate(-(LOCK_X + LOCK_CENTER_X), -(LOCK_Y + LOCK_CENTER_Y))
        canvas.translate(LOCK_X, LOCK_Y)

        tempRect.set(2f, 7f, 16f, 17f)
        canvas.drawRoundRect(tempRect, 2f, 2f, iconPaint)

        iconPath.reset()
        iconPath.moveTo(5f, 7f)
        iconPath.lineTo(5f, 5f)
        iconPath.cubicTo(5f, 2.79f, 6.79f, 1f, 9f, 1f)
        iconPath.cubicTo(11.21f, 1f, 13f, 2.79f, 13f, 5f)
        iconPath.lineTo(13f, 7f)
        canvas.drawPath(iconPath, iconPaint)

        canvas.restore()
        iconPaint.alpha = 255
    }

    /** The PIN dots. Each dot eases between the empty and filled states instead of snapping. */
    private fun drawDots(canvas: Canvas) {
        val count = displayDotCount ?: submitLength ?: AppPinManager.MAX_PIN_LENGTH
        val startX = DISPLAY_CENTER_X - (DOT_SPACING * (count - 1)) / 2f
        repeat(count) { index ->
            val fill = dotFill.getOrElse(index) { if (index < entered.length) 1f else 0f }
            fillPaint.color = blend(palette.dotEmpty, palette.dotFilled, fill)
            val radius = DOT_RADIUS_EMPTY + (DOT_RADIUS - DOT_RADIUS_EMPTY) * fill
            canvas.drawCircle(startX + DOT_SPACING * index, DISPLAY_CENTER_Y, radius, fillPaint)
        }
    }

    /** The "x" button inside the display bar that clears every entered digit. */
    private fun drawClearButton(canvas: Canvas) {
        val scale = 1f - PRESS_SCALE * clearPress
        canvas.save()
        canvas.translate(CLEAR_CX, DISPLAY_CENTER_Y)
        canvas.scale(scale, scale)
        canvas.translate(-CLEAR_CX, -DISPLAY_CENTER_Y)

        fillPaint.color = blend(palette.keyTop, palette.keyTopPressed, clearPress)
        canvas.drawCircle(CLEAR_CX, DISPLAY_CENTER_Y, CLEAR_RADIUS, fillPaint)

        strokePaint.color = palette.keyStroke
        strokePaint.strokeWidth = 1f
        canvas.drawCircle(CLEAR_CX, DISPLAY_CENTER_Y, CLEAR_RADIUS, strokePaint)

        iconPaint.color = palette.iconColor
        iconPaint.strokeWidth = 1.5f
        val half = 3.5f
        canvas.drawLine(
            CLEAR_CX - half,
            DISPLAY_CENTER_Y - half,
            CLEAR_CX + half,
            DISPLAY_CENTER_Y + half,
            iconPaint,
        )
        canvas.drawLine(
            CLEAR_CX + half,
            DISPLAY_CENTER_Y - half,
            CLEAR_CX - half,
            DISPLAY_CENTER_Y + half,
            iconPaint,
        )
        iconPaint.strokeWidth = 2f

        drawRipple(canvas, CLEAR_CX, DISPLAY_CENTER_Y, CLEAR_RADIUS)
        canvas.restore()
    }

    private fun drawKeys(canvas: Canvas) {
        keys.forEachIndexed { index, key ->
            if (key.label == CONFIRM && !showConfirmKey) return@forEachIndexed
            val press = keyPress.getOrElse(index) { 0f }
            val enabled = key.label != CONFIRM || canSubmit()
            val alpha = if (enabled) 255 else 90

            canvas.save()
            // Pressed keys settle inwards slightly; the easing never overshoots.
            val scale = 1f - PRESS_SCALE * press
            canvas.translate(key.cx, key.cy)
            canvas.scale(scale, scale)
            canvas.translate(-key.cx, -key.cy)

            fillPaint.shader = LinearGradient(
                0f,
                key.cy - KEY_RADIUS,
                0f,
                key.cy + KEY_RADIUS,
                blend(palette.keyTop, palette.keyTopPressed, press),
                blend(palette.keyBottom, palette.keyBottomPressed, press),
                Shader.TileMode.CLAMP,
            )
            fillPaint.alpha = alpha
            canvas.drawCircle(key.cx, key.cy, KEY_RADIUS, fillPaint)
            fillPaint.shader = null
            fillPaint.alpha = 255

            strokePaint.color = blend(palette.keyStroke, palette.iconColor, press * 0.5f)
            strokePaint.alpha = alpha
            strokePaint.strokeWidth = 1f + press * 0.3f
            canvas.drawCircle(key.cx, key.cy, KEY_RADIUS, strokePaint)
            strokePaint.alpha = 255

            when (key.label) {
                BACKSPACE -> drawBackspace(canvas, key)
                CONFIRM -> drawConfirm(canvas, key, alpha)
                else -> {
                    textPaint.color = palette.keyText
                    canvas.drawText(key.label, key.cx, key.cy + TEXT_BASELINE_OFFSET, textPaint)
                }
            }

            drawRipple(canvas, key.cx, key.cy, KEY_RADIUS)
            canvas.restore()
        }
    }

    /**
     * A soft ring that grows outward from where the user released and fades away, clipped to the
     * key that is being drawn so it reads as liquid spreading inside that key.
     *
     * The ripple keeps its own centre: it is drawn here for every key, and the clip of the other
     * eleven keys simply excludes it, so only the touched key blooms.
     */
    private fun drawRipple(canvas: Canvas, clipCx: Float, clipCy: Float, radius: Float) {
        if (ripples.isEmpty()) return
        canvas.save()
        ripplePath.reset()
        ripplePath.addCircle(clipCx, clipCy, radius, Path.Direction.CW)
        canvas.clipPath(ripplePath)

        ripples.forEach { ripple ->
            val progress = ripple.progress
            if (progress <= 0f || progress >= 1f) return@forEach
            // Only the key that contains the ripple centre can show it.
            val dx = ripple.cx - clipCx
            val dy = ripple.cy - clipCy
            if (dx * dx + dy * dy > radius * radius) return@forEach

            val eased = 1f - (1f - progress) * (1f - progress)
            fillPaint.shader = null
            fillPaint.color = palette.dotFilled
            fillPaint.alpha = ((1f - progress) * (1f - progress) * RIPPLE_ALPHA).toInt()
            canvas.drawCircle(ripple.cx, ripple.cy, radius * (0.35f + 0.8f * eased), fillPaint)
            fillPaint.alpha = 255
        }
        canvas.restore()
    }

    /** Checkmark for the confirm key, dimmed until enough digits have been entered. */
    private fun drawConfirm(canvas: Canvas, key: Key, alpha: Int) {
        iconPaint.color = palette.iconColor
        iconPaint.alpha = alpha
        iconPaint.strokeWidth = 3f
        canvas.drawLine(key.cx - 11f, key.cy, key.cx - 3f, key.cy + 8f, iconPaint)
        canvas.drawLine(key.cx - 3f, key.cy + 8f, key.cx + 12f, key.cy - 9f, iconPaint)
        iconPaint.alpha = 255
        iconPaint.strokeWidth = 2f
    }

    /** Backspace glyph, traced from the design files. */
    private fun drawBackspace(canvas: Canvas, key: Key) {
        iconPaint.color = palette.iconColor
        iconPaint.strokeWidth = 2f
        canvas.save()
        // In the design the icon group sits at translate(211, 27) while the key centre is at
        // (222, 38), so the icon origin is a fixed (-11, -11) from the key centre.
        canvas.translate(key.cx + BACKSPACE_OFFSET_X, key.cy + BACKSPACE_OFFSET_Y)

        iconPath.reset()
        iconPath.moveTo(7f, 2f)
        iconPath.lineTo(1f, 9f)
        iconPath.lineTo(7f, 16f)
        iconPath.lineTo(20f, 16f)
        iconPath.cubicTo(21.1f, 16f, 22f, 15.1f, 22f, 14f)
        iconPath.lineTo(22f, 4f)
        iconPath.cubicTo(22f, 2.9f, 21.1f, 2f, 20f, 2f)
        iconPath.close()
        canvas.drawPath(iconPath, iconPaint)

        canvas.drawLine(12f, 6f, 17f, 11f, iconPaint)
        canvas.drawLine(17f, 6f, 12f, 11f, iconPaint)

        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!inputEnabled) {
            // Lockout: swallow touches without feedback so dead keys do not click or ripple.
            pressed = null
            return true
        }
        val x = (event.x - offsetX) / unitScale
        val y = (event.y - offsetY) / unitScale

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = hitTest(x, y)
                startAnimating()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val key = hitTest(x, y)
                if (key !== pressed) {
                    pressed = key
                    startAnimating()
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val key = pressed
                pressed = null
                if (key != null && key === hitTest(x, y)) {
                    addRipple(key)
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    playKeySoundEffect()
                    performClick()
                    onKey(key)
                }
                startAnimating()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                pressed = null
                startAnimating()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /** A ripple blooms from the centre of the released key. */
    private fun addRipple(key: Key) {
        if (!animationsEnabled) return
        ripples.clear()
        ripples.add(Ripple(key.cx, key.cy))
    }

    /** Kicks the frame loop; safe to call on every touch event. */
    private fun startAnimating() {
        if (!animationsEnabled) {
            // Reduced motion: snap straight to the target state instead of easing.
            val pressedIndex = keys.indexOfFirst { it === pressed }
            keys.indices.forEach { keyPress[it] = if (it == pressedIndex) 1f else 0f }
            clearPress = if (pressed === CLEAR_KEY) 1f else 0f
            dotFill.indices.forEach { dotFill[it] = if (it < entered.length) 1f else 0f }
            ripples.clear()
            invalidate()
            return
        }
        if (shouldAnimateFrames()) {
            scheduleFrame()
        }
        invalidate()
    }

    private fun scheduleFrame() {
        if (loopRunning) return
        loopRunning = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun shouldAnimateFrames(): Boolean =
        animationsEnabled && isAttachedToWindow && isShown && isWindowFocused && isWindowVisible

    private fun stopAnimationLoop() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        loopRunning = false
        lastFrameNanos = 0L
    }

    private fun updateAnimationLoopState() {
        if (shouldAnimateFrames()) {
            startAnimating()
        } else {
            stopAnimationLoop()
        }
    }

    private fun scaledDesignTextSize(fontScale: Float = resources.configuration.fontScale): Float =
        DESIGN_TEXT_SIZE * fontScale.coerceIn(1f, MAX_KEY_FONT_SCALE)

    @VisibleForTesting
    internal fun currentKeyTextSizeForTesting(): Float = textPaint.textSize

    @VisibleForTesting
    internal fun isAnimationLoopScheduledForTesting(): Boolean = loopRunning

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopAnimationLoop()
        if (soundPreferenceListenerRegistered) {
            soundPreferences.unregisterOnSharedPreferenceChangeListener(soundPreferenceListener)
            soundPreferenceListenerRegistered = false
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        keySoundsEnabled = soundPreferences.getBoolean(context.getString(R.string.pref_key_pin_key_sounds), true)
        if (!soundPreferenceListenerRegistered) {
            soundPreferences.registerOnSharedPreferenceChangeListener(soundPreferenceListener)
            soundPreferenceListenerRegistered = true
        }
        isWindowFocused = hasWindowFocus()
        isWindowVisible = windowVisibility == VISIBLE
        updateAnimationLoopState()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateAnimationLoopState()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        isWindowVisible = visibility == VISIBLE
        updateAnimationLoopState()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        isWindowFocused = hasWindowFocus
        updateAnimationLoopState()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        textPaint.textSize = scaledDesignTextSize(newConfig.fontScale)
        invalidate()
    }

    override fun performClick(): Boolean = super.performClick()

    /** Lets hardware keyboards and accessibility keyboard entry drive the pad. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val digit = when {
            keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ->
                (keyCode - KeyEvent.KEYCODE_0).toString()

            keyCode in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 ->
                (keyCode - KeyEvent.KEYCODE_NUMPAD_0).toString()

            else -> null
        }
        return when {
            digit != null -> {
                keys.first { it.label == digit }.let { onKey(it) }
                true
            }

            keyCode == KeyEvent.KEYCODE_DEL -> {
                keys.first { it.label == BACKSPACE }.let { onKey(it) }
                true
            }

            keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (!showConfirmKey) return super.onKeyDown(keyCode, event)
                keys.first { it.label == CONFIRM }.let { onKey(it) }
                true
            }

            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun hitTest(x: Float, y: Float): Key? {
        if (isInClearButton(x, y)) return CLEAR_KEY
        val reach = KEY_RADIUS + KEY_TOUCH_SLOP
        return keys.firstOrNull { key ->
            if (key.label == CONFIRM && !showConfirmKey) return@firstOrNull false
            val dx = x - key.cx
            val dy = y - key.cy
            dx * dx + dy * dy <= reach * reach
        }
    }

    private fun isInClearButton(x: Float, y: Float): Boolean {
        val dx = x - CLEAR_CX
        val dy = y - DISPLAY_CENTER_Y
        val reach = CLEAR_RADIUS + KEY_TOUCH_SLOP
        return dx * dx + dy * dy <= reach * reach
    }

    private fun onKey(key: Key) {
        if (!inputEnabled) return
        val maxDigits = submitLength ?: AppPinManager.MAX_PIN_LENGTH
        var digitAdded = false
        when {
            key === CLEAR_KEY -> entered = ""
            key.label == BACKSPACE -> entered = entered.dropLast(1)
            key.label == CONFIRM -> {
                if (showConfirmKey && canSubmit()) {
                    onPinCompleted?.invoke(entered)
                }
                return
            }

            entered.length < maxDigits -> {
                entered += key.label
                digitAdded = true
            }
        }
        startAnimating()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        val dotCount = displayDotCount ?: submitLength ?: AppPinManager.MAX_PIN_LENGTH
        announceCompat(
            context.getString(
                R.string.app_lock_accessibility_pin_progress,
                entered.length,
                dotCount,
            ),
        )
        if (digitAdded) {
            onPinChanged?.invoke(entered)
            // The lock screen knows how long the PIN is, so it can submit without a confirm tap.
            if (submitLength != null && entered.length == submitLength) {
                onPinCompleted?.invoke(entered)
            }
        }
    }

    /** A PIN can be submitted once it has at least [AppPinManager.MIN_PIN_LENGTH] digits. */
    private fun canSubmit(): Boolean = entered.length >= AppPinManager.MIN_PIN_LENGTH

    private fun refreshPaletteIfNeeded() {
        val uiMode = resources.configuration.uiMode
        if (uiMode != paletteUiMode) {
            paletteUiMode = uiMode
            palette = PinEntryPalette.forContext(context)
        }
    }

    /**
     * Critically damped approach towards [target]. Every animated value uses this, which is what
     * makes the pad feel like it moves through one soft medium: no overshoot, no bounce, and the
     * speed follows the distance left to travel.
     */
    private fun ease(current: Float, target: Float, rate: Float, deltaSeconds: Float): Float {
        if (deltaSeconds <= 0f) return current
        val next = target + (current - target) * exp(-rate * deltaSeconds)
        return if (kotlin.math.abs(next - target) < SETTLE_EPSILON) target else next
    }

    /** Linear blend between two ARGB colours, used to fade keys and dots between states. */
    private fun blend(from: Int, to: Int, fraction: Float): Int {
        val t = fraction.coerceIn(0f, 1f)
        if (t == 0f) return from
        if (t == 1f) return to
        val a = (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t).toInt()
        val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt()
        val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt()
        val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt()
        return Color.argb(a, r, g, b)
    }

    private class Key(val cx: Float, val cy: Float, val label: String)

    private class AccessibilityActionSpec(val id: Int, val label: String, val key: Key)

    /** A ripple that blooms inside a key; [progress] runs 0..1 and is removed at 1. */
    private class Ripple(val cx: Float, val cy: Float, var progress: Float = 0f)

    companion object {
        private const val CLEAR = "clear"
        private const val BACKSPACE = "backspace"
        private const val CONFIRM = "confirm"

        private val DIGIT_ACCESSIBILITY_ACTION_IDS = mapOf(
            "0" to R.id.pin_key_action_digit_0,
            "1" to R.id.pin_key_action_digit_1,
            "2" to R.id.pin_key_action_digit_2,
            "3" to R.id.pin_key_action_digit_3,
            "4" to R.id.pin_key_action_digit_4,
            "5" to R.id.pin_key_action_digit_5,
            "6" to R.id.pin_key_action_digit_6,
            "7" to R.id.pin_key_action_digit_7,
            "8" to R.id.pin_key_action_digit_8,
            "9" to R.id.pin_key_action_digit_9,
        )

        /** The "clear everything" action behind the x button in the display bar. */
        private val CLEAR_KEY = Key(CLEAR_CX, DISPLAY_CENTER_Y, CLEAR)

        // Design canvas: the SVG viewBox.
        private const val DESIGN_WIDTH = 500f
        private const val DESIGN_HEIGHT = 560f
        private const val DEFAULT_WIDTH_DP = 320
        private const val RESERVED_VERTICAL_CHROME_DP = 200
        private const val MIN_PAD_HEIGHT_DP = 240

        // Card.
        private const val CARD_INSET = 20f
        private const val CARD_RADIUS = 32f

        // PIN display bar.
        private const val DISPLAY_LEFT = 45f
        private const val DISPLAY_TOP = 45f
        private const val DISPLAY_RIGHT = 455f
        private const val DISPLAY_BOTTOM = 105f
        private const val DISPLAY_RADIUS = 20f
        private const val DISPLAY_CENTER_X = (DISPLAY_LEFT + DISPLAY_RIGHT) / 2f
        private const val DISPLAY_CENTER_Y = (DISPLAY_TOP + DISPLAY_BOTTOM) / 2f

        // Padlock icon origin.
        private const val LOCK_X = 65f
        private const val LOCK_Y = 64f

        // Clear button inside the display bar.
        private const val CLEAR_CX = 424f
        private const val CLEAR_RADIUS = 14f

        // Dots.
        private const val DOT_SPACING = 22f
        private const val DOT_RADIUS = 6f
        private const val DOT_RADIUS_EMPTY = 4.5f

        // Keys: three columns and four rows, from the design transforms.
        private val KEY_COLUMNS = floatArrayOf(158f, 250f, 342f)
        private val KEY_ROWS = floatArrayOf(168f, 260f, 352f, 444f)
        private const val KEY_RADIUS = 38f
        private const val KEY_TOUCH_SLOP = 5f

        // Text.
        private const val DESIGN_TEXT_SIZE = 24f
        private const val MAX_KEY_FONT_SCALE = 1.25f
        private const val TEXT_BASELINE_OFFSET = 8f

        // Backspace icon origin relative to its key centre, straight from the design transforms.
        private const val BACKSPACE_OFFSET_X = -11f
        private const val BACKSPACE_OFFSET_Y = -11f

        // Padlock centre in design units, used as the pivot for the breathing motion.
        private const val LOCK_CENTER_X = 9f
        private const val LOCK_CENTER_Y = 9f

        // ---- Motion tuning -------------------------------------------------------------------
        // Easing rates: higher settles faster. Tuned to feel immediate - a press reaches its
        // target in roughly one frame-and-a-half, so the pad never feels laggy under the finger.
        private const val PRESS_RATE = 48f
        private const val DOT_RATE = 30f
        private const val SETTLE_EPSILON = 0.002f

        // A pressed key settles inwards by this fraction of its radius.
        private const val PRESS_SCALE = 0.055f

        // Ripple lifetime and peak opacity (0-255).
        private const val RIPPLE_SECONDS = 0.26f
        private const val RIPPLE_ALPHA = 60f

        // Padlock breathing: a full cycle takes this long and moves the scale by +/-1.2%.
        private const val BREATH_PERIOD_SECONDS = 4.8f
        private const val BREATH_SCALE = 0.012f
        private const val BREATH_ALPHA = 0.06f

        private const val TWO_PI = 6.2831855f
        private const val NANOS_PER_SECOND = 1_000_000_000f
        private const val DEFAULT_FRAME_SECONDS = 0.016f
        private const val MAX_FRAME_SECONDS = 0.05f

    }
}
