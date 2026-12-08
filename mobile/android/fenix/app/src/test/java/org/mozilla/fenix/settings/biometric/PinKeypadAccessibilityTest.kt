/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.app.Activity
import android.content.res.Configuration
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.utils.Settings
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows

@RunWith(RobolectricTestRunner::class)
class PinKeypadAccessibilityTest {

    @Test
    fun `keypad exposes a masked progress description and available actions`() {
        val keypad = PinKeypadView(testContext).apply { displayDotCount = 6 }

        val node = accessibilityNode(keypad)
        val actions = node.actionList.associate { it.id to it.label.toString() }

        assertEquals("PIN keypad. 0 of 6 digits entered.", node.contentDescription)
        assertEquals("Use the available actions to enter a digit.", node.hintText)
        (0..9).forEach { digit ->
            assertEquals(
                "Enter digit $digit",
                actions[DIGIT_ACTION_IDS[digit]],
            )
        }
        assertEquals("Delete last digit", actions[R.id.pin_key_action_delete])
        assertEquals("Clear PIN", actions[R.id.pin_key_action_clear])
        assertFalse(actions.containsKey(R.id.pin_key_action_submit))
    }

    @Test
    fun `accessible digit delete and clear actions update only the entered count`() {
        val keypad = PinKeypadView(testContext).apply { displayDotCount = 6 }

        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_1, null))
        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_2, null))
        assertEquals("PIN keypad. 2 of 6 digits entered.", accessibilityNode(keypad).contentDescription)

        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_delete, null))
        assertEquals("PIN keypad. 1 of 6 digits entered.", accessibilityNode(keypad).contentDescription)

        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_clear, null))
        assertEquals("PIN keypad. 0 of 6 digits entered.", accessibilityNode(keypad).contentDescription)
    }

    @Test
    fun `submit action is available and submits a PIN without exposing it in node text`() {
        val keypad = PinKeypadView(testContext)
        var submittedPin: String? = null
        keypad.onPinCompleted = { submittedPin = it }
        (0..3).forEach { digit ->
            assertTrue(keypad.performAccessibilityAction(DIGIT_ACTION_IDS[digit], null))
        }

        val node = accessibilityNode(keypad)
        val submitAction = node.actionList.firstOrNull { it.id == R.id.pin_key_action_submit }

        assertNotNull(submitAction)
        assertEquals("Submit PIN", submitAction!!.label)
        assertEquals("PIN keypad. 4 of 8 digits entered.", node.contentDescription)
        assertFalse(node.text?.contains("0123") == true)
        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_submit, null))
        assertEquals("0123", submittedPin)
    }

    @Test
    fun `unlock keypad hides confirm key and auto-submits when submitLength is reached`() {
        val density = testContext.resources.displayMetrics.density
        val width = (500 * density).toInt()
        val height = (560 * density).toInt()
        val keypad = PinKeypadView(testContext).apply {
            showConfirmKey = false
            submitLength = 4
            displayDotCount = 4
            measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, width, height)
        }
        var submittedPin: String? = null
        keypad.onPinCompleted = { submittedPin = it }

        assertEquals("PIN keypad. 0 of 4 digits entered.", accessibilityNode(keypad).contentDescription)
        // Tapping the bottom-left confirm cell (158, 444) does nothing when showConfirmKey is false.
        val scale = width / 500f
        tapAt(keypad, 158f * scale, 444f * scale)
        assertFalse(keypad.performAccessibilityAction(R.id.pin_key_action_submit, null))

        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_1, null))
        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_2, null))
        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_3, null))
        assertEquals("PIN keypad. 3 of 4 digits entered.", accessibilityNode(keypad).contentDescription)
        assertFalse(
            accessibilityNode(keypad).actionList.any { it.id == R.id.pin_key_action_submit },
        )

        assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_4, null))
        assertEquals("1234", submittedPin)
    }

    @Test
    fun `disabled keypad hides actions and rejects accessibility input`() {
        val keypad = PinKeypadView(testContext).apply { inputEnabled = false }

        assertTrue(accessibilityNode(keypad).actionList.none { it.id in PIN_ACTION_IDS })
        assertFalse(keypad.performAccessibilityAction(R.id.pin_key_action_digit_1, null))
        assertEquals("PIN keypad. 0 of 8 digits entered.", accessibilityNode(keypad).contentDescription)
    }

    @Test
    fun `PIN sound preference gates key click playback without changing key input`() {
        var soundCount = 0
        val settings = Settings(testContext)
        val originalSoundSetting = settings.pinKeySoundsEnabled
        val keypad = PinKeypadView(testContext).apply {
            keySoundEffectForTesting = { soundCount++ }
        }

        try {
            settings.pinKeySoundsEnabled = false
            assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_1, null))
            assertEquals(0, soundCount)
            assertEquals("PIN keypad. 1 of 8 digits entered.", accessibilityNode(keypad).contentDescription)

            settings.pinKeySoundsEnabled = true
            assertTrue(keypad.performAccessibilityAction(R.id.pin_key_action_digit_2, null))
            assertEquals(1, soundCount)
            assertEquals("PIN keypad. 2 of 8 digits entered.", accessibilityNode(keypad).contentDescription)
        } finally {
            settings.pinKeySoundsEnabled = originalSoundSetting
        }
    }

    @Test
    fun `compact 280dp layout accepts touch at the expanded 48dp target edge`() {
        val density = testContext.resources.displayMetrics.density
        val width = (280 * density).toInt()
        val height = (width * 560f / 500f).toInt()
        val keypad =
            PinKeypadView(testContext).apply {
                displayDotCount = 6
                measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
                )
                layout(0, 0, width, height)
            }
        val scale = width / 500f
        val x = (158f + 42.5f) * scale
        val y = 168f * scale
        val down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(0, 1, MotionEvent.ACTION_UP, x, y, 0)

        keypad.onTouchEvent(down)
        keypad.onTouchEvent(up)
        down.recycle()
        up.recycle()

        assertEquals("PIN keypad. 1 of 6 digits entered.", accessibilityNode(keypad).contentDescription)
    }

    @Test
    fun `200 percent font scale caps keypad key text size so digits stay inside key bounds`() {
        val keypad = PinKeypadView(testContext)
        val scaledConfig = Configuration(testContext.resources.configuration).apply {
            fontScale = 2.0f
        }

        keypad.dispatchConfigurationChanged(scaledConfig)

        assertEquals(30f, keypad.currentKeyTextSizeForTesting(), 0.01f)
    }

    @Test
    fun `landscape ScrollView UNSPECIFIED height constrains keypad to fit viewport height`() {
        val metrics = testContext.resources.displayMetrics
        val origWidth = metrics.widthPixels
        val origHeight = metrics.heightPixels
        try {
            metrics.widthPixels = 1920
            metrics.heightPixels = 1200
            val keypad = PinKeypadView(testContext)
            keypad.measure(
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            assertTrue(
                "Expected landscape keypad height (${keypad.measuredHeight}) < 1200",
                keypad.measuredHeight < 1200,
            )
            assertTrue(
                "Expected landscape keypad width (${keypad.measuredWidth}) < 1000",
                keypad.measuredWidth < 1000,
            )
        } finally {
            metrics.widthPixels = origWidth
            metrics.heightPixels = origHeight
        }
    }

    @Test
    fun `RTL layout direction preserves 1-2-3 keypad order and accessibility actions`() {
        val density = testContext.resources.displayMetrics.density
        val width = (500 * density).toInt()
        val height = (560 * density).toInt()
        val keypad = PinKeypadView(testContext).apply {
            displayDotCount = 6
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, width, height)
        }
        val scale = width / 500f
        val entered = mutableListOf<String>()
        keypad.onPinCompleted = { entered.add(it) }

        // Tap top-left key (digit 1) and top-right key (digit 3) in RTL configuration.
        tapAt(keypad, 158f * scale, 168f * scale)
        tapAt(keypad, 342f * scale, 168f * scale)
        assertEquals("PIN keypad. 2 of 6 digits entered.", accessibilityNode(keypad).contentDescription)

        val actions = accessibilityNode(keypad).actionList.associate { it.id to it.label.toString() }
        assertEquals("Enter digit 1", actions[R.id.pin_key_action_digit_1])
        assertEquals("Enter digit 3", actions[R.id.pin_key_action_digit_3])
    }

    @Test
    fun `breathing animation loop pauses when window loses focus or becomes hidden`() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val keypad = PinKeypadView(activity)
        container.addView(keypad)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        keypad.dispatchWindowVisibilityChanged(View.VISIBLE)
        keypad.onWindowFocusChanged(true)
        assertTrue(
            "Expected loop scheduled (attached=${keypad.isAttachedToWindow}, shown=${keypad.isShown}, winVis=${keypad.windowVisibility})",
            keypad.isAnimationLoopScheduledForTesting(),
        )

        keypad.onWindowFocusChanged(false)
        assertFalse(keypad.isAnimationLoopScheduledForTesting())

        keypad.onWindowFocusChanged(true)
        assertTrue(keypad.isAnimationLoopScheduledForTesting())

        keypad.dispatchWindowVisibilityChanged(View.GONE)
        assertFalse(keypad.isAnimationLoopScheduledForTesting())

        keypad.dispatchWindowVisibilityChanged(View.VISIBLE)
        assertTrue(keypad.isAnimationLoopScheduledForTesting())

        keypad.visibility = View.GONE
        assertFalse(keypad.isAnimationLoopScheduledForTesting())

        keypad.visibility = View.VISIBLE
        assertTrue(keypad.isAnimationLoopScheduledForTesting())
    }

    private fun tapAt(view: View, x: Float, y: Float) {
        val down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(0, 1, MotionEvent.ACTION_UP, x, y, 0)
        view.onTouchEvent(down)
        view.onTouchEvent(up)
        down.recycle()
        up.recycle()
    }

    private fun accessibilityNode(keypad: PinKeypadView): AccessibilityNodeInfo =
        keypad.createAccessibilityNodeInfo()

    private companion object {
        val DIGIT_ACTION_IDS =
            listOf(
                R.id.pin_key_action_digit_0,
                R.id.pin_key_action_digit_1,
                R.id.pin_key_action_digit_2,
                R.id.pin_key_action_digit_3,
                R.id.pin_key_action_digit_4,
                R.id.pin_key_action_digit_5,
                R.id.pin_key_action_digit_6,
                R.id.pin_key_action_digit_7,
                R.id.pin_key_action_digit_8,
                R.id.pin_key_action_digit_9,
            )

        val PIN_ACTION_IDS =
            DIGIT_ACTION_IDS + listOf(
                R.id.pin_key_action_delete,
                R.id.pin_key_action_clear,
                R.id.pin_key_action_submit,
            )
    }
}
