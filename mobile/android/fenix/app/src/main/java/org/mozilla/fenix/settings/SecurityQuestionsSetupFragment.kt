/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import org.mozilla.fenix.R
import org.mozilla.fenix.designsystem.CanoverColors
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.utils.AppPinManager

/**
 * Configures between [AppPinManager.MIN_SECURITY_QUESTIONS] and
 * [AppPinManager.MAX_SECURITY_QUESTIONS] distinct custom forgotten-PIN recovery security questions
 * and answers using inline text fields and count controls (avoiding popup/dialog menus per
 * BUG-020).
 */
class SecurityQuestionsSetupFragment : Fragment(), SystemInsetsPaddedFragment {

    private data class QuestionRowHolder(
        val root: View,
        val label: TextView,
        val removeButton: Button,
        val promptInput: EditText,
        val answerInput: EditText,
    )

    private val rows = mutableListOf<QuestionRowHolder>()
    private lateinit var rowsContainer: LinearLayout
    private lateinit var countValueView: TextView
    private lateinit var decreaseButton: Button
    private lateinit var increaseButton: Button
    private lateinit var addButton: Button
    private lateinit var errorView: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? = inflater.inflate(R.layout.fragment_security_questions_setup, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        rowsContainer = view.findViewById(R.id.security_questions_rows_container)
        countValueView = view.findViewById(R.id.security_questions_count_value)
        decreaseButton = view.findViewById(R.id.security_questions_decrease_button)
        increaseButton = view.findViewById(R.id.security_questions_increase_button)
        addButton = view.findViewById(R.id.security_questions_add_button)
        errorView = view.findViewById(R.id.security_questions_error)

        val palette = CanoverColors.forContext(requireContext())
        styleStepperButton(decreaseButton, "−", palette)
        styleStepperButton(increaseButton, "+", palette)
        styleSecondaryActionButton(addButton, palette)

        rows.clear()
        rowsContainer.removeAllViews()

        if (savedInstanceState != null) {
            val savedQuestions = savedInstanceState.getStringArrayList(KEY_QUESTIONS).orEmpty()
            val savedAnswers = savedInstanceState.getStringArrayList(KEY_ANSWERS).orEmpty()
            val targetCount = savedQuestions.size.coerceIn(
                AppPinManager.MIN_SECURITY_QUESTIONS,
                AppPinManager.MAX_SECURITY_QUESTIONS,
            )
            for (i in 0 until targetCount) {
                addQuestionRow(
                    prompt = savedQuestions.getOrNull(i).orEmpty(),
                    answer = savedAnswers.getOrNull(i).orEmpty(),
                    refresh = false,
                )
            }
        } else {
            val configured = AppPinManager(requireContext()).configuredSecurityQuestions()
            if (configured.isNotEmpty()) {
                for (prompt in configured) {
                    addQuestionRow(prompt = prompt, answer = "", refresh = false)
                }
            } else {
                repeat(AppPinManager.DEFAULT_SECURITY_QUESTION_COUNT) {
                    addQuestionRow(prompt = "", answer = "", refresh = false)
                }
            }
        }
        refreshRowControls()

        decreaseButton.setOnClickListener { removeLastRow() }
        increaseButton.setOnClickListener { addBlankRow(focusNewPrompt = false) }
        addButton.setOnClickListener { addBlankRow(focusNewPrompt = true) }

        view.findViewById<Button>(R.id.security_questions_save_button).setOnClickListener {
            saveQuestions()
        }
        view.findViewById<Button>(R.id.security_questions_cancel_button).also { cancelButton ->
            styleSecondaryActionButton(cancelButton, palette)
            cancelButton.setOnClickListener {
                cancelSetup()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::rowsContainer.isInitialized) {
            outState.putStringArrayList(
                KEY_QUESTIONS,
                ArrayList(rows.map { it.promptInput.text?.toString().orEmpty() }),
            )
            outState.putStringArrayList(
                KEY_ANSWERS,
                ArrayList(rows.map { it.answerInput.text?.toString().orEmpty() }),
            )
        }
    }

    override fun onResume() {
        super.onResume()
        showToolbar(getString(R.string.app_lock_security_questions_setup_title))
    }

    private fun addBlankRow(focusNewPrompt: Boolean) {
        if (rows.size >= AppPinManager.MAX_SECURITY_QUESTIONS) return
        val holder = addQuestionRow(prompt = "", answer = "", refresh = true)
        clearError()
        if (focusNewPrompt) {
            holder.promptInput.requestFocus()
        }
    }

    private fun removeLastRow() {
        if (rows.size <= AppPinManager.MIN_SECURITY_QUESTIONS) return
        removeRow(rows.last())
    }

    private fun removeRow(holder: QuestionRowHolder) {
        if (rows.size <= AppPinManager.MIN_SECURITY_QUESTIONS) return
        if (rows.remove(holder)) {
            rowsContainer.removeView(holder.root)
            clearError()
            refreshRowControls()
        }
    }

    private fun addQuestionRow(
        prompt: String,
        answer: String,
        refresh: Boolean,
    ): QuestionRowHolder {
        val rowView = LayoutInflater.from(requireContext())
            .inflate(R.layout.item_security_question_row, rowsContainer, false)
        val holder = QuestionRowHolder(
            root = rowView,
            label = rowView.findViewById(R.id.security_question_row_label),
            removeButton = rowView.findViewById(R.id.security_question_row_remove_button),
            promptInput = rowView.findViewById(R.id.security_question_row_prompt_input),
            answerInput = rowView.findViewById(R.id.security_question_row_answer_input),
        )
        holder.promptInput.setText(prompt)
        holder.answerInput.setText(answer)
        styleSecondaryActionButton(holder.removeButton, CanoverColors.forContext(requireContext()))
        holder.removeButton.setOnClickListener { removeRow(holder) }
        rows.add(holder)
        rowsContainer.addView(rowView)
        if (refresh) {
            refreshRowControls()
        }
        return holder
    }

    private fun refreshRowControls() {
        val canRemove = rows.size > AppPinManager.MIN_SECURITY_QUESTIONS
        val canAdd = rows.size < AppPinManager.MAX_SECURITY_QUESTIONS
        countValueView.text = rows.size.toString()
        decreaseButton.isEnabled = canRemove
        decreaseButton.alpha = if (canRemove) 1f else 0.38f
        increaseButton.isEnabled = canAdd
        increaseButton.alpha = if (canAdd) 1f else 0.38f
        addButton.visibility = if (canAdd) View.VISIBLE else View.GONE

        for (i in rows.indices) {
            val holder = rows[i]
            val number = i + 1
            val isLast = i == rows.lastIndex
            holder.label.text = getString(R.string.app_lock_security_questions_question_label, number)
            holder.promptInput.hint = getString(R.string.app_lock_security_questions_question_hint, number)
            holder.removeButton.contentDescription =
                getString(R.string.app_lock_security_questions_remove_cd, number)
            holder.removeButton.visibility = if (canRemove) View.VISIBLE else View.GONE

            // Assign distinct IDs so View state restoration never collides across dynamic rows,
            // while keeping fixed IDs on rows 0 and 1.
            holder.promptInput.id = when (i) {
                0 -> R.id.security_question_one_input
                1 -> R.id.security_question_two_input
                else -> ensureDynamicViewId(holder.promptInput.id)
            }
            holder.answerInput.id = when (i) {
                0 -> R.id.security_answer_one_input
                1 -> R.id.security_answer_two_input
                else -> ensureDynamicViewId(holder.answerInput.id)
            }

            holder.answerInput.imeOptions =
                if (isLast) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
            holder.answerInput.setOnEditorActionListener { _, actionId, _ ->
                if (isLast && actionId == EditorInfo.IME_ACTION_DONE) {
                    saveQuestions()
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun ensureDynamicViewId(currentId: Int): Int {
        val reserved = currentId == View.NO_ID ||
            currentId == R.id.security_question_row_prompt_input ||
            currentId == R.id.security_question_row_answer_input ||
            currentId == R.id.security_question_one_input ||
            currentId == R.id.security_question_two_input ||
            currentId == R.id.security_answer_one_input ||
            currentId == R.id.security_answer_two_input
        return if (reserved) View.generateViewId() else currentId
    }

    private fun saveQuestions() {
        val questions = rows.map { holder ->
            AppPinManager.SecurityQuestion(
                prompt = AppPinManager.cleanPrompt(holder.promptInput.text?.toString().orEmpty()),
                answer = holder.answerInput.text?.toString().orEmpty(),
            )
        }
        if (questions.isEmpty() || questions.any { it.prompt.isEmpty() }) {
            showError(R.string.app_lock_security_questions_empty_error)
            return
        }
        val normalizedPrompts = questions.mapTo(HashSet()) { AppPinManager.normalizeText(it.prompt) }
        if (normalizedPrompts.size != questions.size) {
            showError(R.string.app_lock_security_questions_duplicate_error)
            return
        }
        val hasShortAnswer = questions.any {
            AppPinManager.normalizeAnswer(it.answer).length < AppPinManager.MIN_SECURITY_ANSWER_LENGTH
        }
        if (hasShortAnswer) {
            showError(R.string.app_lock_security_questions_answer_too_short)
            return
        }

        val saved = runCatching {
            AppPinManager(requireContext()).setSecurityQuestions(questions)
            requireContext().components.settings.appLockSecurityQuestionsEnabled = true
        }.isSuccess

        if (!saved) {
            showError(R.string.app_lock_security_questions_save_error)
            return
        }

        clearError()
        rows.forEach { it.answerInput.setText("") }
        hideKeyboard()
        parentFragmentManager.popBackStack()
    }

    private fun cancelSetup() {
        clearError()
        rows.forEach { it.answerInput.setText("") }
        hideKeyboard()
        parentFragmentManager.popBackStack()
    }

    private fun clearError() {
        errorView.visibility = View.GONE
        errorView.text = ""
    }

    private fun showError(messageRes: Int) {
        errorView.setText(messageRes)
        errorView.visibility = View.VISIBLE
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view?.windowToken, 0)
    }

    private fun styleStepperButton(button: Button, symbol: String, palette: CanoverColors) {
        val density = resources.displayMetrics.density
        (button as? MaterialButton)?.apply {
            insetTop = 0
            insetBottom = 0
            iconPadding = 0
            strokeWidth = 0
        }
        button.text = symbol
        button.isAllCaps = false
        button.gravity = Gravity.CENTER
        button.textSize = 22f
        button.setTypeface(button.typeface, Typeface.BOLD)
        button.setTextColor(palette.keyText)
        button.minWidth = 0
        button.minimumWidth = 0
        button.minHeight = 0
        button.minimumHeight = 0
        button.setPadding(0, 0, 0, 0)
        button.backgroundTintList = null
        button.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(palette.keyTop)
            setStroke((1.5f * density).toInt().coerceAtLeast(1), palette.keyStroke)
        }
    }

    private fun styleSecondaryActionButton(button: Button, palette: CanoverColors) {
        val density = resources.displayMetrics.density
        val padH = (16 * density).toInt()
        val padV = (8 * density).toInt()
        (button as? MaterialButton)?.apply {
            insetTop = 0
            insetBottom = 0
            strokeWidth = 0
        }
        button.isAllCaps = false
        button.gravity = Gravity.CENTER
        button.setTextColor(palette.keyText)
        button.setPadding(padH, padV, padH, padV)
        button.backgroundTintList = null
        button.background = GradientDrawable().apply {
            setColor(palette.keyTop)
            cornerRadius = 12f * density
            setStroke((1.5f * density).toInt().coerceAtLeast(1), palette.keyStroke)
        }
    }

    companion object {
        private const val KEY_QUESTIONS = "questions"
        private const val KEY_ANSWERS = "answers"
    }
}
