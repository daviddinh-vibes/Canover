/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings

/**
 * In-window forgotten-PIN recovery panel shared between the browser lock screen
 * ([AppLockController]) and in-app PIN verification ([PinVerifyOverlay]).
 *
 * Lives strictly inside the host overlay window rather than an AlertDialog so touches work
 * reliably on Huawei/HarmonyOS (BUG-020).
 *
 * Owner-approved policy (D-03):
 * - When [Settings.appLockSecurityQuestionsEnabled] is OFF (or no valid questions are saved),
 *   only the destructive data-wipe reset (Option 2) is shown.
 * - When ON with saved questions, both security-question recovery (Option 4) and data-wipe
 *   reset (Option 2) are shown.
 */
internal class AppLockRecoveryView(
    context: Context,
    private val pinManager: AppPinManager = AppPinManager(context),
    private val rateLimiter: AppLockRateLimiter = AppLockRateLimiter(
        context,
        context.components.settings.preferences,
    ),
    private val settings: Settings = context.components.settings,
    private val wipeAction: suspend () -> Unit = { AppLockDataResetter(context).wipeAll() },
    private val onBackToPin: () -> Unit,
    private val onPinReset: () -> Unit,
    private val onDataWiped: () -> Unit,
    private val scopeProvider: () -> CoroutineScope = {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    },
) : FrameLayout(context) {

    private val palette = PinEntryPalette.forContext(context)
    private val density = context.resources.displayMetrics.density
    private val countdown = LockoutCountdown { remaining -> onLockoutTick(remaining) }

    private val scrollView: ScrollView
    private val backButton: Button
    private val questionsSection: LinearLayout
    private val questionsInputsContainer: LinearLayout
    private val answerInputs = mutableListOf<EditText>()
    private val questionsStatus: TextView
    private val verifyButton: Button

    private val wipeSection: LinearLayout
    private val wipeConfirmCheckBox: CheckBox
    private val wipeButton: Button

    private val newPinContainer: LinearLayout
    private val newPinTitle: TextView
    private val newPinKeypad: PinKeypadView
    private val twoStepPinSetup: TwoStepPinSetupCoordinator

    private var wipeJob: Job? = null
    private var isWiping = false

    init {
        id = R.id.app_lock_recovery_panel
        isClickable = true
        isFocusable = true
        setBackgroundColor(palette.background)

        val outerPad = dp(20)
        val innerPad = dp(16)
        val blockGap = dp(16)

        val scrollContent = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(outerPad, outerPad, outerPad, outerPad)
        }

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(context).apply {
            setText(R.string.app_lock_recovery_title)
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.keyText)
        }
        ViewCompat.setAccessibilityHeading(titleView, true)
        headerRow.addView(
            titleView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )

        backButton = createSecondaryButton(context.getString(R.string.app_lock_recovery_back_to_pin)).apply {
            id = R.id.app_lock_recovery_back_button
            setOnClickListener {
                if (!isWiping) {
                    cancelTimers()
                    onBackToPin()
                }
            }
        }
        headerRow.addView(
            backButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        scrollContent.addView(
            headerRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = blockGap },
        )

        // Option 4 card: security questions recovery
        questionsSection = createCardContainer(innerPad).apply {
            id = R.id.app_lock_recovery_questions_section
        }
        questionsSection.addView(
            createSectionHeading(context.getString(R.string.app_lock_recovery_questions_heading)),
        )
        questionsSection.addView(
            createBodyText(context.getString(R.string.app_lock_recovery_questions_intro)).apply {
                setPadding(0, dp(4), 0, dp(12))
            },
        )

        questionsInputsContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        questionsStatus = TextView(context).apply {
            id = R.id.app_lock_recovery_questions_status
            textSize = 14f
            setTextColor(ERROR_TEXT_COLOR)
            visibility = View.GONE
            setPadding(0, dp(8), 0, dp(4))
        }

        verifyButton = createPrimaryActionButton(
            context.getString(R.string.app_lock_recovery_verify_answers),
        ).apply {
            id = R.id.app_lock_recovery_verify_button
            setOnClickListener { verifySecurityAnswers() }
        }

        questionsSection.addView(
            questionsInputsContainer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        questionsSection.addView(questionsStatus)
        questionsSection.addView(
            verifyButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) },
        )

        scrollContent.addView(
            questionsSection,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = blockGap },
        )

        // Option 2 card: destructive reset & data wipe
        wipeSection = createCardContainer(innerPad).apply {
            id = R.id.app_lock_recovery_wipe_section
        }
        wipeSection.addView(
            createSectionHeading(context.getString(R.string.app_lock_recovery_wipe_heading)),
        )
        wipeSection.addView(
            createBodyText(context.getString(R.string.app_lock_recovery_wipe_warning)).apply {
                setPadding(0, dp(6), 0, dp(6))
            },
        )
        wipeSection.addView(
            createBodyText(context.getString(R.string.app_lock_recovery_wipe_settings_disclaimer)).apply {
                id = R.id.app_lock_recovery_wipe_disclaimer
                setTypeface(typeface, Typeface.ITALIC)
                setPadding(0, 0, 0, dp(12))
            },
        )

        wipeConfirmCheckBox = CheckBox(context).apply {
            id = R.id.app_lock_recovery_wipe_checkbox
            setText(R.string.app_lock_recovery_wipe_confirm_checkbox)
            setTextColor(palette.keyText)
            textSize = 14f
            setOnCheckedChangeListener { _, isChecked ->
                updateWipeButtonEnabledState(isChecked && !isWiping)
            }
        }
        wipeSection.addView(
            wipeConfirmCheckBox,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(12) },
        )

        wipeButton = createDestructiveButton(context.getString(R.string.app_lock_recovery_wipe_button)).apply {
            id = R.id.app_lock_recovery_wipe_button
            setOnClickListener { confirmAndWipeData() }
        }
        updateWipeButtonEnabledState(false)
        wipeSection.addView(
            wipeButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        scrollContent.addView(
            wipeSection,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        scrollView = ScrollView(context).apply {
            isFillViewport = true
            addView(
                scrollContent,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        addView(
            scrollView,
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )

        // New PIN setup view shown inside the same overlay once security questions verify cleanly.
        val pinPadSpacing = dp(24)
        newPinContainer = LinearLayout(context).apply {
            id = R.id.app_lock_recovery_new_pin_container
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(pinPadSpacing, pinPadSpacing, pinPadSpacing, pinPadSpacing)
        }
        newPinTitle = TextView(context).apply {
            id = R.id.app_lock_recovery_new_pin_title
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(palette.keyText)
        }
        ViewCompat.setAccessibilityHeading(newPinTitle, true)
        newPinContainer.addView(
            newPinTitle,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = pinPadSpacing },
        )

        newPinKeypad = PinKeypadView(context).apply {
            id = R.id.app_lock_recovery_new_pin_keypad
        }
        newPinContainer.addView(
            newPinKeypad,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        val backFromNewPin = createSecondaryButton(context.getString(R.string.app_lock_recovery_back_to_pin))
        backFromNewPin.setOnClickListener { openRecovery() }
        newPinContainer.addView(
            backFromNewPin,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) },
        )

        twoStepPinSetup = TwoStepPinSetupCoordinator(
            instructions = newPinTitle,
            keypad = newPinKeypad,
            onConfirmed = { newPin ->
                pinManager.setPin(newPin)
                AppLockSession.shared.onUnlocked()
                onPinReset()
            },
        )

        addView(
            newPinContainer,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
    }

    /** Populates recovery choices according to current settings and shows the recovery panel. */
    fun openRecovery() {
        countdown.cancel()
        scrollView.visibility = View.VISIBLE
        newPinContainer.visibility = View.GONE
        questionsInputsContainer.removeAllViews()
        answerInputs.clear()
        wipeConfirmCheckBox.isChecked = false
        updateWipeButtonEnabledState(false)
        wipeButton.setText(R.string.app_lock_recovery_wipe_button)

        val configured = pinManager.configuredSecurityQuestions()
        if (settings.appLockSecurityQuestionsEnabled && configured.isNotEmpty()) {
            questionsSection.visibility = View.VISIBLE
            for (i in configured.indices) {
                val isLast = i == configured.lastIndex
                val labelId = when (i) {
                    0 -> R.id.app_lock_recovery_q1_label
                    1 -> R.id.app_lock_recovery_q2_label
                    else -> View.generateViewId()
                }
                val inputId = when (i) {
                    0 -> R.id.app_lock_recovery_q1_input
                    1 -> R.id.app_lock_recovery_q2_input
                    else -> View.generateViewId()
                }
                val label = createQuestionLabel(labelId).apply { text = configured[i] }
                val input = createAnswerInput(
                    viewId = inputId,
                    imeAction = if (isLast) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT,
                ).apply {
                    if (isLast) {
                        setOnEditorActionListener { _, actionId, _ ->
                            if (actionId == EditorInfo.IME_ACTION_DONE) {
                                verifySecurityAnswers()
                                true
                            } else {
                                false
                            }
                        }
                    }
                }
                questionsInputsContainer.addView(label)
                questionsInputsContainer.addView(
                    input,
                    inputLayoutParams(bottomMarginDp = if (isLast) 8 else 12),
                )
                answerInputs.add(input)
            }
            val remaining = rateLimiter.remainingLockoutSeconds()
            if (remaining > 0) {
                verifyButton.isEnabled = false
                questionsStatus.visibility = View.VISIBLE
                countdown.start(remaining)
            } else {
                verifyButton.isEnabled = true
                questionsStatus.visibility = View.GONE
                questionsStatus.text = ""
            }
        } else {
            questionsSection.visibility = View.GONE
            questionsStatus.visibility = View.GONE
            questionsStatus.text = ""
        }
    }

    /** Handles a system back gesture; returns true when consumed within recovery. */
    fun handleBackPressed(): Boolean {
        if (visibility != View.VISIBLE) return false
        if (isWiping) return true
        if (newPinContainer.visibility == View.VISIBLE) {
            openRecovery()
        } else {
            cancelTimers()
            onBackToPin()
        }
        return true
    }

    /** Stops active countdown timers and hides soft keyboard if open. */
    fun cancelTimers() {
        countdown.cancel()
        hideKeyboard()
    }

    override fun onDetachedFromWindow() {
        countdown.cancel()
        super.onDetachedFromWindow()
    }

    private fun verifySecurityAnswers() {
        if (isWiping) return
        val remaining = rateLimiter.remainingLockoutSeconds()
        if (remaining > 0) {
            verifyButton.isEnabled = false
            questionsStatus.visibility = View.VISIBLE
            countdown.start(remaining)
            return
        }

        val answers = answerInputs.map { it.text?.toString().orEmpty() }
        val tooShort = answers.isEmpty() || answers.any {
            AppPinManager.normalizeAnswer(it).length < AppPinManager.MIN_SECURITY_ANSWER_LENGTH
        }
        if (tooShort) {
            showQuestionsError(context.getString(R.string.app_lock_recovery_answer_too_short))
            return
        }

        if (pinManager.verifySecurityAnswers(answers)) {
            rateLimiter.registerSuccess()
            answerInputs.forEach { it.setText("") }
            hideKeyboard()
            questionsStatus.visibility = View.GONE
            scrollView.visibility = View.GONE
            newPinContainer.visibility = View.VISIBLE
            twoStepPinSetup.reset()
            newPinKeypad.requestFocus()
        } else {
            val lockoutSeconds = rateLimiter.registerFailure()
            if (lockoutSeconds > 0) {
                verifyButton.isEnabled = false
                questionsStatus.visibility = View.VISIBLE
                countdown.start(lockoutSeconds)
                questionsStatus.announceCompat(questionsStatus.text)
            } else {
                showQuestionsError(context.getString(R.string.app_lock_recovery_wrong_answers))
            }
        }
    }

    private fun confirmAndWipeData() {
        if (isWiping || !wipeConfirmCheckBox.isChecked) return
        isWiping = true
        countdown.cancel()
        hideKeyboard()
        backButton.isEnabled = false
        verifyButton.isEnabled = false
        wipeConfirmCheckBox.isEnabled = false
        updateWipeButtonEnabledState(false)
        wipeButton.setText(R.string.app_lock_recovery_wiping)

        wipeJob = scopeProvider().launch {
            try {
                wipeAction()
            } finally {
                isWiping = false
                onDataWiped()
            }
        }
    }

    private fun onLockoutTick(remainingSeconds: Int) {
        if (remainingSeconds <= 0) {
            verifyButton.isEnabled = true
            questionsStatus.visibility = View.GONE
            questionsStatus.text = ""
        } else {
            questionsStatus.visibility = View.VISIBLE
            questionsStatus.text =
                context.getString(R.string.app_lock_rate_limited_title, remainingSeconds)
        }
    }

    private fun showQuestionsError(message: String) {
        questionsStatus.visibility = View.VISIBLE
        questionsStatus.text = message
        questionsStatus.announceCompat(message)
    }

    private fun hideKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(windowToken, 0)
    }

    private fun updateWipeButtonEnabledState(enabled: Boolean) {
        wipeButton.isEnabled = enabled
        wipeButton.background = GradientDrawable().apply {
            setColor(if (enabled) DESTRUCTIVE_ENABLED_COLOR else DESTRUCTIVE_DISABLED_COLOR)
            cornerRadius = dpF(12)
        }
    }

    private fun createCardContainer(innerPad: Int): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(innerPad, innerPad, innerPad, innerPad)
        background = GradientDrawable().apply {
            setColor(palette.cardTop)
            cornerRadius = dpF(16)
            setStroke(dp(1), palette.cardStroke)
        }
    }

    private fun createSectionHeading(text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 16f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(palette.keyText)
        ViewCompat.setAccessibilityHeading(this, true)
    }

    private fun createBodyText(text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 14f
        setTextColor(palette.iconColor)
    }

    private fun createQuestionLabel(viewId: Int): TextView = TextView(context).apply {
        id = viewId
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(palette.keyText)
        setPadding(0, 0, 0, dp(4))
    }

    private fun createAnswerInput(viewId: Int, imeAction: Int): EditText = EditText(context).apply {
        id = viewId
        setHint(R.string.app_lock_security_questions_answer_hint)
        setTextColor(palette.keyText)
        setHintTextColor(palette.iconColor)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = imeAction
        isSingleLine = true
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = GradientDrawable().apply {
            setColor(palette.displayFill)
            cornerRadius = dpF(10)
            setStroke(dp(1), palette.displayStroke)
        }
    }

    private fun inputLayoutParams(bottomMarginDp: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = dp(bottomMarginDp) }

    private fun createSecondaryButton(label: String): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextColor(palette.keyText)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = GradientDrawable().apply {
            setColor(palette.keyTop)
            cornerRadius = dpF(10)
            setStroke(dp(1), palette.keyStroke)
        }
    }

    private fun createPrimaryActionButton(label: String): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = GradientDrawable().apply {
            setColor(PRIMARY_ACTION_COLOR)
            cornerRadius = dpF(12)
        }
    }

    private fun createDestructiveButton(label: String): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setPadding(dp(14), dp(10), dp(14), dp(10))
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    private fun dpF(value: Int): Float = value * density

    companion object {
        private const val PRIMARY_ACTION_COLOR = 0xFF2563EB.toInt()
        private const val DESTRUCTIVE_ENABLED_COLOR = 0xFFDC2626.toInt()
        private const val DESTRUCTIVE_DISABLED_COLOR = 0x66DC2626
        private const val ERROR_TEXT_COLOR = 0xFFEF4444.toInt()
    }
}
