/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AppLockRecoveryViewTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var settings: Settings
    private lateinit var pinManager: AppPinManager
    private lateinit var rateLimiter: AppLockRateLimiter
    private var nowMs = 1_000_000L

    @Before
    fun setUp() {
        settings = Settings(testContext)
        settings.preferences.edit { clear() }
        pinManager = AppPinManager(context, settings.preferences)
        rateLimiter = AppLockRateLimiter(settings.preferences) { nowMs }
        pinManager.setPin("1234")
        settings.appLockEnabled = true
    }

    @After
    fun tearDown() {
        settings.preferences.edit { clear() }
    }

    @Test
    fun `WHEN security questions setting is OFF THEN only destructive Option 2 is shown`() {
        pinManager.setSecurityQuestions(
            "What was your first school?",
            "Oakwood",
            "What was your first pet?",
            "Biscuit",
        )
        settings.appLockSecurityQuestionsEnabled = false

        val host = buildHost()
        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()

        val questionsSection =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_questions_section)
        val wipeSection =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_wipe_section)

        assertEquals(View.GONE, questionsSection.visibility)
        assertEquals(View.VISIBLE, wipeSection.visibility)
        val disclaimer = host.rootView.findViewById<TextView>(R.id.app_lock_recovery_wipe_disclaimer)
        assertEquals(View.VISIBLE, disclaimer.visibility)
        assertEquals(
            context.getString(R.string.app_lock_recovery_wipe_settings_disclaimer),
            disclaimer.text.toString(),
        )
    }

    @Test
    fun `WHEN security questions setting is ON and saved THEN Option 4 and Option 2 are both shown`() {
        pinManager.setSecurityQuestions(
            "What was your first school?",
            "Oakwood",
            "In which city were you born?",
            "Kyoto",
        )
        settings.appLockSecurityQuestionsEnabled = true

        val host = buildHost()
        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()

        val questionsSection =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_questions_section)
        val wipeSection =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_wipe_section)
        val q1Label = host.rootView.findViewById<TextView>(R.id.app_lock_recovery_q1_label)
        val q2Label = host.rootView.findViewById<TextView>(R.id.app_lock_recovery_q2_label)

        assertEquals(View.VISIBLE, questionsSection.visibility)
        assertEquals(View.VISIBLE, wipeSection.visibility)
        assertEquals(
            "What was your first school?",
            q1Label.text.toString(),
        )
        assertEquals(
            "In which city were you born?",
            q2Label.text.toString(),
        )
    }

    @Test
    fun `WHEN Option 2 wipe checkbox is toggled THEN button requires explicit confirmation before wiping`() {
        var wipeCount = 0
        var wipedCallbackCount = 0
        val host = buildHost(
            wipeAction = { wipeCount++ },
            onDataWiped = { wipedCallbackCount++ },
        )

        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()
        val checkBox = host.rootView.findViewById<CheckBox>(R.id.app_lock_recovery_wipe_checkbox)
        val wipeButton = host.rootView.findViewById<Button>(R.id.app_lock_recovery_wipe_button)

        assertFalse(wipeButton.isEnabled)
        wipeButton.performClick()
        assertEquals(0, wipeCount)

        checkBox.isChecked = true
        assertTrue(wipeButton.isEnabled)
        wipeButton.performClick()

        assertEquals(1, wipeCount)
        assertEquals(1, wipedCallbackCount)
    }

    @Test
    fun `WHEN wrong security answers exceed limit THEN rate limiter blocks further guesses`() {
        pinManager.setSecurityQuestions(
            "What was your first school?",
            "Oakwood",
            "What was your first pet?",
            "Biscuit",
        )
        settings.appLockSecurityQuestionsEnabled = true

        val host = buildHost()
        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()

        val a1Input = host.rootView.findViewById<EditText>(R.id.app_lock_recovery_q1_input)
        val a2Input = host.rootView.findViewById<EditText>(R.id.app_lock_recovery_q2_input)
        val verifyButton = host.rootView.findViewById<Button>(R.id.app_lock_recovery_verify_button)
        val status = host.rootView.findViewById<TextView>(R.id.app_lock_recovery_questions_status)

        a1Input.setText("WrongOne")
        a2Input.setText("WrongTwo")
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 1) {
            verifyButton.performClick()
        }

        assertFalse(verifyButton.isEnabled)
        assertTrue(rateLimiter.remainingLockoutSeconds() > 0)
        assertEquals(View.VISIBLE, status.visibility)
    }

    @Test
    fun `WHEN correct security answers entered THEN new PIN setup completes and saves new PIN`() {
        pinManager.setSecurityQuestions(
            "What was your first school?",
            "Oakwood High",
            "What was your first pet?",
            "Sir Biscuit",
        )
        settings.appLockSecurityQuestionsEnabled = true

        var resetCount = 0
        val host = buildHost(onPinReset = { resetCount++ })
        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()

        host.rootView.findViewById<EditText>(R.id.app_lock_recovery_q1_input)
            .setText("  oakwood   high ")
        host.rootView.findViewById<EditText>(R.id.app_lock_recovery_q2_input)
            .setText("SIR BISCUIT")
        host.rootView.findViewById<Button>(R.id.app_lock_recovery_verify_button).performClick()

        val newPinContainer =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_new_pin_container)
        val newPinKeypad =
            host.rootView.findViewById<PinKeypadView>(R.id.app_lock_recovery_new_pin_keypad)

        assertEquals(View.VISIBLE, newPinContainer.visibility)
        newPinKeypad.onPinCompleted?.invoke("5678")
        newPinKeypad.onPinCompleted?.invoke("5678")

        assertEquals(1, resetCount)
        assertTrue(pinManager.verifyPin("5678"))
        assertFalse(pinManager.verifyPin("1234"))
    }

    @Test
    fun `WHEN one or three security questions configured THEN recovery renders matching inputs and resets PIN`() {
        pinManager.setSecurityQuestions(
            listOf(
                AppPinManager.SecurityQuestion("First question?", "AlphaOne"),
                AppPinManager.SecurityQuestion("Second question?", "BetaTwo"),
                AppPinManager.SecurityQuestion("Third question?", "GammaThree"),
            ),
        )
        settings.appLockSecurityQuestionsEnabled = true

        var resetCount = 0
        val host = buildHost(onPinReset = { resetCount++ })
        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()

        val questionsSection =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_questions_section)
        val inputsContainer = questionsSection.getChildAt(2) as LinearLayout
        assertEquals(6, inputsContainer.childCount)
        assertEquals("Third question?", (inputsContainer.getChildAt(4) as TextView).text.toString())

        (inputsContainer.getChildAt(1) as EditText).setText("alphaone")
        (inputsContainer.getChildAt(3) as EditText).setText("betatwo")
        (inputsContainer.getChildAt(5) as EditText).setText("WrongThree")
        host.rootView.findViewById<Button>(R.id.app_lock_recovery_verify_button).performClick()

        val newPinContainer =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_new_pin_container)
        assertEquals(View.GONE, newPinContainer.visibility)

        (inputsContainer.getChildAt(5) as EditText).setText("gammathree")
        host.rootView.findViewById<Button>(R.id.app_lock_recovery_verify_button).performClick()
        assertEquals(View.VISIBLE, newPinContainer.visibility)

        val newPinKeypad =
            host.rootView.findViewById<PinKeypadView>(R.id.app_lock_recovery_new_pin_keypad)
        newPinKeypad.onPinCompleted?.invoke("9090")
        newPinKeypad.onPinCompleted?.invoke("9090")
        assertEquals(1, resetCount)
        assertTrue(pinManager.verifyPin("9090"))

        // Reconfigure down to 1 question and verify recovery shrinks cleanly.
        pinManager.setSecurityQuestions(
            listOf(AppPinManager.SecurityQuestion("Only question?", "SoloAnswer")),
        )
        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()
        assertEquals(2, inputsContainer.childCount)
        (inputsContainer.getChildAt(1) as EditText).setText("soloanswer")
        host.rootView.findViewById<Button>(R.id.app_lock_recovery_verify_button).performClick()
        assertEquals(View.VISIBLE, newPinContainer.visibility)
    }

    @Test
    fun `challenge host wraps content in fillable scroll view for extreme font scaling`() {
        val host = buildHost()

        val child = host.rootView.getChildAt(0)
        assertTrue(child is android.widget.ScrollView)
        assertTrue((child as android.widget.ScrollView).isFillViewport)
    }

    private fun buildHost(
        wipeAction: suspend () -> Unit = {},
        onPinVerified: () -> Unit = {},
        onPinReset: () -> Unit = {},
        onDataWiped: () -> Unit = {},
    ): PinChallengeHost {
        val testScope = TestScope(UnconfinedTestDispatcher())
        return PinChallengeHost(
            context = context,
            titleText = "Unlock",
            pinManager = pinManager,
            rateLimiter = rateLimiter,
            settings = settings,
            wipeAction = wipeAction,
            onPinVerified = onPinVerified,
            onPinReset = onPinReset,
            onDataWiped = onDataWiped,
            scopeProvider = { testScope },
        )
    }
}
