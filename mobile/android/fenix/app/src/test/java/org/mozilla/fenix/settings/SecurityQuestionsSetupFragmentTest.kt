/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.google.android.material.R as materialR
import io.mockk.every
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
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.settings.biometric.AppLockRateLimiter
import org.mozilla.fenix.settings.biometric.PinChallengeHost
import org.mozilla.fenix.settings.biometric.PinKeypadView
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SecurityQuestionsSetupFragmentTest {

    private lateinit var settings: Settings
    private lateinit var fragment: SecurityQuestionsSetupFragment
    private lateinit var pinManager: AppPinManager

    @Before
    fun setUp() {
        settings = Settings(testContext)
        settings.preferences.edit { clear() }
        every { testContext.components.settings } returns settings
        pinManager = AppPinManager(testContext, settings.preferences)
        pinManager.setPin("1234")
        settings.appLockEnabled = true

        val activity = Robolectric.buildActivity(AppCompatActivity::class.java)
            .create()
            .start()
            .resume()
            .get()
        activity.setTheme(materialR.style.Theme_Material3_DayNight_NoActionBar)

        fragment = SecurityQuestionsSetupFragment()
        activity.supportFragmentManager
            .beginTransaction()
            .add(fragment, "SecurityQuestionsSetupFragmentTest")
            .commitNow()
    }

    @After
    fun tearDown() {
        settings.preferences.edit { clear() }
    }

    @Test
    fun `blank question shows error without enabling security questions`() {
        val view = fragment.requireView()
        view.findViewById<EditText>(R.id.security_question_one_input).setText("   ")
        view.findViewById<EditText>(R.id.security_answer_one_input).setText("Oakwood")
        view.findViewById<EditText>(R.id.security_question_two_input).setText("First pet?")
        view.findViewById<EditText>(R.id.security_answer_two_input).setText("Biscuit")
        view.findViewById<Button>(R.id.security_questions_save_button).performClick()

        val errorView = view.findViewById<TextView>(R.id.security_questions_error)
        assertEquals(View.VISIBLE, errorView.visibility)
        assertEquals(
            fragment.getString(R.string.app_lock_security_questions_empty_error),
            errorView.text.toString(),
        )
        assertFalse(settings.appLockSecurityQuestionsEnabled)
        assertFalse(pinManager.hasSecurityQuestions())
    }

    @Test
    fun `duplicate questions show error without enabling security questions`() {
        val view = fragment.requireView()
        view.findViewById<EditText>(R.id.security_question_one_input).setText("Favorite color?")
        view.findViewById<EditText>(R.id.security_answer_one_input).setText("Cobalt")
        view.findViewById<EditText>(R.id.security_question_two_input).setText("  favorite   COLOR? ")
        view.findViewById<EditText>(R.id.security_answer_two_input).setText("Emerald")
        view.findViewById<Button>(R.id.security_questions_save_button).performClick()

        val errorView = view.findViewById<TextView>(R.id.security_questions_error)
        assertEquals(View.VISIBLE, errorView.visibility)
        assertEquals(
            fragment.getString(R.string.app_lock_security_questions_duplicate_error),
            errorView.text.toString(),
        )
        assertFalse(settings.appLockSecurityQuestionsEnabled)
        assertFalse(pinManager.hasSecurityQuestions())
    }

    @Test
    fun `short answers show error without enabling security questions`() {
        val view = fragment.requireView()
        view.findViewById<EditText>(R.id.security_question_one_input).setText("First school?")
        view.findViewById<EditText>(R.id.security_answer_one_input).setText("ab")
        view.findViewById<EditText>(R.id.security_question_two_input).setText("First pet?")
        view.findViewById<EditText>(R.id.security_answer_two_input).setText("Valid Answer")
        view.findViewById<Button>(R.id.security_questions_save_button).performClick()

        val errorView = view.findViewById<TextView>(R.id.security_questions_error)
        assertEquals(View.VISIBLE, errorView.visibility)
        assertEquals(
            fragment.getString(R.string.app_lock_security_questions_answer_too_short),
            errorView.text.toString(),
        )
        assertFalse(settings.appLockSecurityQuestionsEnabled)
        assertFalse(pinManager.hasSecurityQuestions())
    }

    @Test
    fun `valid custom questions and answers persist prompts and enable security questions setting`() {
        val view = fragment.requireView()
        view.findViewById<EditText>(R.id.security_question_one_input).setText("First school name?")
        view.findViewById<EditText>(R.id.security_answer_one_input).setText("Oakwood")
        view.findViewById<EditText>(R.id.security_question_two_input).setText("Childhood pet?")
        view.findViewById<EditText>(R.id.security_answer_two_input).setText("Biscuit")
        view.findViewById<Button>(R.id.security_questions_save_button).performClick()

        assertTrue(settings.appLockSecurityQuestionsEnabled)
        assertTrue(pinManager.hasSecurityQuestions())
        assertEquals(
            listOf("First school name?", "Childhood pet?"),
            pinManager.configuredSecurityQuestions(),
        )
        assertTrue(pinManager.verifySecurityAnswers("oakwood", "BISCUIT"))
    }

    @Test
    fun `decreasing count to one saves a single security question and disables decrease`() {
        val view = fragment.requireView()
        val decreaseButton = view.findViewById<Button>(R.id.security_questions_decrease_button)
        val countValue = view.findViewById<TextView>(R.id.security_questions_count_value)
        val rowsContainer = view.findViewById<LinearLayout>(R.id.security_questions_rows_container)

        assertEquals("2", countValue.text.toString())
        assertTrue(decreaseButton.isEnabled)

        decreaseButton.performClick()

        assertEquals("1", countValue.text.toString())
        assertEquals(1, rowsContainer.childCount)
        assertFalse(decreaseButton.isEnabled)

        view.findViewById<EditText>(R.id.security_question_one_input).setText("Favorite mountain?")
        view.findViewById<EditText>(R.id.security_answer_one_input).setText("Matterhorn")
        view.findViewById<Button>(R.id.security_questions_save_button).performClick()

        assertEquals(listOf("Favorite mountain?"), pinManager.configuredSecurityQuestions())
        assertTrue(pinManager.verifySecurityAnswers(listOf("matterhorn")))
    }

    @Test
    fun `increasing count adds questions and removing middle row keeps remaining text`() {
        val view = fragment.requireView()
        val increaseButton = view.findViewById<Button>(R.id.security_questions_increase_button)
        val addButton = view.findViewById<Button>(R.id.security_questions_add_button)
        val rowsContainer = view.findViewById<LinearLayout>(R.id.security_questions_rows_container)
        val countValue = view.findViewById<TextView>(R.id.security_questions_count_value)

        increaseButton.performClick()
        assertEquals("3", countValue.text.toString())
        assertEquals(3, rowsContainer.childCount)

        promptInput(rowsContainer, 0).setText("Question one?")
        answerInput(rowsContainer, 0).setText("AnswerOne")
        promptInput(rowsContainer, 1).setText("Question two?")
        answerInput(rowsContainer, 1).setText("AnswerTwo")
        promptInput(rowsContainer, 2).setText("Question three?")
        answerInput(rowsContainer, 2).setText("AnswerThree")

        rowsContainer.getChildAt(1)
            .findViewById<Button>(R.id.security_question_row_remove_button)
            .performClick()

        assertEquals("2", countValue.text.toString())
        assertEquals("Question one?", promptInput(rowsContainer, 0).text.toString())
        assertEquals("Question three?", promptInput(rowsContainer, 1).text.toString())

        addButton.performClick()
        promptInput(rowsContainer, 2).setText("Question extra?")
        answerInput(rowsContainer, 2).setText("AnswerExtra")
        view.findViewById<Button>(R.id.security_questions_save_button).performClick()

        assertEquals(
            listOf("Question one?", "Question three?", "Question extra?"),
            pinManager.configuredSecurityQuestions(),
        )
        assertTrue(pinManager.verifySecurityAnswers(listOf("answerone", "answerthree", "answerextra")))
    }

    @Test
    fun `cannot exceed maximum question count and restores saved count in setup`() {
        pinManager.setSecurityQuestions(
            listOf(
                AppPinManager.SecurityQuestion("Saved Q1?", "AnswerOne"),
                AppPinManager.SecurityQuestion("Saved Q2?", "AnswerTwo"),
                AppPinManager.SecurityQuestion("Saved Q3?", "AnswerThree"),
            ),
        )

        val secondFragment = SecurityQuestionsSetupFragment()
        fragment.requireActivity().supportFragmentManager
            .beginTransaction()
            .add(secondFragment, "SecurityQuestionsSetupFragmentPreFillThreeTest")
            .commitNow()

        val view = secondFragment.requireView()
        val rowsContainer = view.findViewById<LinearLayout>(R.id.security_questions_rows_container)
        val increaseButton = view.findViewById<Button>(R.id.security_questions_increase_button)
        val addButton = view.findViewById<Button>(R.id.security_questions_add_button)

        assertEquals(3, rowsContainer.childCount)
        assertEquals("Saved Q1?", promptInput(rowsContainer, 0).text.toString())
        assertEquals("Saved Q2?", promptInput(rowsContainer, 1).text.toString())
        assertEquals("Saved Q3?", promptInput(rowsContainer, 2).text.toString())

        increaseButton.performClick()
        increaseButton.performClick()
        increaseButton.performClick()
        assertEquals(AppPinManager.MAX_SECURITY_QUESTIONS, rowsContainer.childCount)
        assertFalse(increaseButton.isEnabled)
        assertEquals(View.GONE, addButton.visibility)

        val savedState = Bundle()
        secondFragment.onSaveInstanceState(savedState)
        assertEquals(AppPinManager.MAX_SECURITY_QUESTIONS, savedState.getStringArrayList("questions")?.size)
    }

    private fun promptInput(container: LinearLayout, index: Int): EditText {
        val row = container.getChildAt(index) as LinearLayout
        return row.getChildAt(1) as EditText
    }

    private fun answerInput(container: LinearLayout, index: Int): EditText {
        val row = container.getChildAt(index) as LinearLayout
        return row.getChildAt(2) as EditText
    }

    @Test
    fun `opening setup screen pre-fills previously saved custom questions`() {
        pinManager.setSecurityQuestions(
            firstQuestion = "Saved Q1?",
            firstAnswer = "AnswerOne",
            secondQuestion = "Saved Q2?",
            secondAnswer = "AnswerTwo",
        )

        val secondFragment = SecurityQuestionsSetupFragment()
        fragment.requireActivity().supportFragmentManager
            .beginTransaction()
            .add(secondFragment, "SecurityQuestionsSetupFragmentPreFillTest")
            .commitNow()

        val view = secondFragment.requireView()
        assertEquals(
            "Saved Q1?",
            view.findViewById<EditText>(R.id.security_question_one_input).text.toString(),
        )
        assertEquals(
            "Saved Q2?",
            view.findViewById<EditText>(R.id.security_question_two_input).text.toString(),
        )
    }

    @Test
    fun `changing question count in setup works end to end through lock screen PIN recovery`() {
        val view = fragment.requireView()
        val increaseButton = view.findViewById<Button>(R.id.security_questions_increase_button)
        val rowsContainer = view.findViewById<LinearLayout>(R.id.security_questions_rows_container)

        increaseButton.performClick()
        promptInput(rowsContainer, 0).setText("First school?")
        answerInput(rowsContainer, 0).setText("Oakwood")
        promptInput(rowsContainer, 1).setText("First pet?")
        answerInput(rowsContainer, 1).setText("Biscuit")
        promptInput(rowsContainer, 2).setText("Favorite color?")
        answerInput(rowsContainer, 2).setText("Cerulean")
        view.findViewById<Button>(R.id.security_questions_save_button).performClick()

        val testScope = TestScope(UnconfinedTestDispatcher())
        var pinResetCount = 0
        val host = PinChallengeHost(
            context = testContext,
            titleText = "Unlock",
            pinManager = pinManager,
            rateLimiter = AppLockRateLimiter(settings.preferences) { 1_000_000L },
            settings = settings,
            wipeAction = {},
            onPinVerified = {},
            onPinReset = { pinResetCount++ },
            onDataWiped = {},
            scopeProvider = { testScope },
        )

        host.rootView.findViewById<Button>(R.id.app_lock_forgot_pin_button).performClick()
        val recoverySection =
            host.rootView.findViewById<LinearLayout>(R.id.app_lock_recovery_questions_section)
        val recoveryInputs = recoverySection.getChildAt(2) as LinearLayout
        assertEquals(6, recoveryInputs.childCount)
        assertEquals("Favorite color?", (recoveryInputs.getChildAt(4) as TextView).text.toString())

        (recoveryInputs.getChildAt(1) as EditText).setText("oakwood")
        (recoveryInputs.getChildAt(3) as EditText).setText("biscuit")
        (recoveryInputs.getChildAt(5) as EditText).setText("cerulean")
        host.rootView.findViewById<Button>(R.id.app_lock_recovery_verify_button).performClick()

        val newPinKeypad =
            host.rootView.findViewById<PinKeypadView>(R.id.app_lock_recovery_new_pin_keypad)
        newPinKeypad.onPinCompleted?.invoke("4321")
        newPinKeypad.onPinCompleted?.invoke("4321")

        assertEquals(1, pinResetCount)
        assertTrue(pinManager.verifyPin("4321"))
        assertFalse(pinManager.verifyPin("1234"))
    }

    @Test
    fun `clicking cancel button discards unsaved changes and pops back stack`() {
        pinManager.setSecurityQuestions(
            firstQuestion = "Original Q1?",
            firstAnswer = "OriginalOne",
            secondQuestion = "Original Q2?",
            secondAnswer = "OriginalTwo",
        )
        settings.appLockSecurityQuestionsEnabled = true

        val secondFragment = SecurityQuestionsSetupFragment()
        val fm = fragment.requireActivity().supportFragmentManager
        fm.beginTransaction()
            .replace(android.R.id.content, secondFragment, "SecurityQuestionsSetupCancelTest")
            .addToBackStack("setup")
            .commit()
        fm.executePendingTransactions()

        val view = secondFragment.requireView()
        view.findViewById<EditText>(R.id.security_question_one_input).setText("Changed Q1?")
        view.findViewById<EditText>(R.id.security_answer_one_input).setText("ChangedOne")

        val cancelButton = view.findViewById<Button>(R.id.security_questions_cancel_button)
        assertEquals(
            secondFragment.getString(R.string.app_lock_security_questions_cancel),
            cancelButton.text.toString(),
        )
        cancelButton.performClick()
        fm.executePendingTransactions()

        assertEquals(0, fm.backStackEntryCount)
        assertEquals(
            listOf("Original Q1?", "Original Q2?"),
            pinManager.configuredSecurityQuestions(),
        )
        assertTrue(pinManager.verifySecurityAnswers("originalone", "originaltwo"))
    }
}
