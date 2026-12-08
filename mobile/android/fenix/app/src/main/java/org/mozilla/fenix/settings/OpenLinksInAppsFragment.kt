/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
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
import androidx.core.widget.NestedScrollView
import androidx.navigation.fragment.navArgs
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.designsystem.CanoverColors
import org.mozilla.fenix.e2e.CanoverTabletContentWidthCallbacks
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.utils.Settings
import org.mozilla.fenix.utils.view.addToRadioGroup

/** Lets the user choose how open links in apps feature behaves and manage per-site exceptions. */
class OpenLinksInAppsFragment : PreferenceFragmentCompat(), SystemInsetsPaddedFragment {
    private lateinit var radioAlways: RadioButtonPreference
    private lateinit var radioAskBeforeOpening: RadioButtonPreference
    private lateinit var radioNever: RadioButtonPreference
    private lateinit var mediaCategory: PreferenceCategory
    private lateinit var radioYoutubeAlways: RadioButtonPreference
    private lateinit var radioYoutubeAsk: RadioButtonPreference
    private lateinit var radioYoutubeNever: RadioButtonPreference
    private val args by navArgs<OpenLinksInAppsFragmentArgs>()

    private lateinit var domainInput: EditText
    private lateinit var modeAlwaysButton: Button
    private lateinit var modeAskButton: Button
    private lateinit var modeNeverButton: Button
    private lateinit var addExceptionButton: Button
    private lateinit var errorTextView: TextView
    private lateinit var emptyExceptionsView: TextView
    private lateinit var exceptionsListContainer: LinearLayout
    private var selectedNewExceptionMode: String = ""

    private val settings: Settings
        get() = requireContext().components.settings

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.open_links_in_apps_preferences, rootKey)

        radioAlways = requirePreference(R.string.pref_key_open_links_in_apps_always)
        radioAskBeforeOpening = requirePreference(R.string.pref_key_open_links_in_apps_ask)
        radioNever = requirePreference(R.string.pref_key_open_links_in_apps_never)

        mediaCategory = requirePreference(R.string.pref_key_media_category)
        radioYoutubeAlways = requirePreference(R.string.pref_key_open_links_in_youtube_always)
        radioYoutubeAsk = requirePreference(R.string.pref_key_open_links_in_youtube_ask)
        radioYoutubeNever = requirePreference(R.string.pref_key_open_links_in_youtube_never)

        // only show the Always option in normal browsing mode
        radioAlways.isVisible = settings.lastKnownMode == BrowsingMode.Normal
        radioYoutubeAlways.isVisible = settings.lastKnownMode == BrowsingMode.Normal
        mediaCategory.isVisible = settings.openLinksInYoutubeFeatureEnabled
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val preferencesView = super.onCreateView(inflater, container, savedInstanceState)
        val context = requireContext()

        preferencesView.findViewById<View>(android.R.id.list_container)?.let { listContainer ->
            (listContainer.layoutParams as? LinearLayout.LayoutParams)?.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                weight = 0f
            }
        }

        selectedNewExceptionMode =
            savedInstanceState?.getString(KEY_SELECTED_EXCEPTION_MODE)
                ?: if (settings.lastKnownMode == BrowsingMode.Normal) {
                    getString(R.string.pref_key_open_links_in_apps_always)
                } else {
                    getString(R.string.pref_key_open_links_in_apps_ask)
                }

        val exceptionsSection = buildExceptionsSection(context)
        savedInstanceState?.getString(KEY_DRAFT_DOMAIN)?.let { domainInput.setText(it) }

        val contentColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                preferencesView,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
            addView(
                exceptionsSection,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        return NestedScrollView(context).apply {
            isFillViewport = true
            addView(
                contentColumn,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView?.apply {
            isNestedScrollingEnabled = false
            layoutParams = layoutParams?.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        }

        val exceptionsSection = view.findViewById<View>(R.id.open_links_exceptions_section)
        if (exceptionsSection != null) {
            exceptionsSection.addOnLayoutChangeListener { section, left, _, right, _, oldLeft, _, oldRight, _ ->
                val newWidth = right - left
                if (newWidth > 0 && newWidth != oldRight - oldLeft) {
                    section.post {
                        CanoverTabletContentWidthCallbacks.applyCenteredTabletPadding(
                            target = section,
                            containerWidthPx = section.width.takeIf { it > 0 } ?: newWidth,
                            density = resources.displayMetrics.density,
                        )
                    }
                }
            }
        }

        setupPreferences()
        refreshExceptionsUi()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::domainInput.isInitialized) {
            outState.putString(KEY_DRAFT_DOMAIN, domainInput.text?.toString().orEmpty())
            outState.putString(KEY_SELECTED_EXCEPTION_MODE, selectedNewExceptionMode)
        }
    }

    override fun onResume() {
        super.onResume()
        runCatching { showToolbar(getString(R.string.preferences_open_links_in_apps)) }

        setupPreferences()
        refreshExceptionsUi()
        if (arguments != null) {
            runCatching { args.preferenceToScrollTo }.getOrNull()?.let {
                scrollToPreferenceWithHighlight(it)
            }
        }
    }

    private fun setupPreferences() {
        val isNormalMode = settings.lastKnownMode == BrowsingMode.Normal
        radioAlways.isVisible = isNormalMode
        radioYoutubeAlways.isVisible = isNormalMode

        when (settings.openLinksInExternalApp) {
            getString(R.string.pref_key_open_links_in_apps_always) ->
                if (isNormalMode) {
                    radioAlways.setCheckedWithoutClickListener(true)
                    radioAskBeforeOpening.setCheckedWithoutClickListener(false)
                    radioNever.setCheckedWithoutClickListener(false)
                } else {
                    radioAlways.setCheckedWithoutClickListener(false)
                    radioAskBeforeOpening.setCheckedWithoutClickListener(true)
                    radioNever.setCheckedWithoutClickListener(false)
                }
            getString(R.string.pref_key_open_links_in_apps_ask) -> {
                radioAlways.setCheckedWithoutClickListener(false)
                radioAskBeforeOpening.setCheckedWithoutClickListener(true)
                radioNever.setCheckedWithoutClickListener(false)
            }
            getString(R.string.pref_key_open_links_in_apps_never) -> {
                radioAlways.setCheckedWithoutClickListener(false)
                radioAskBeforeOpening.setCheckedWithoutClickListener(false)
                radioNever.setCheckedWithoutClickListener(true)
            }
        }

        radioAlways.onClickListener(::onClickAlwaysOption)
        radioAskBeforeOpening.onClickListener(::onClickAskOption)
        radioNever.onClickListener(::onClickNeverOption)

        when (settings.openLinksInYoutube) {
            getString(R.string.pref_key_open_links_in_youtube_always) ->
                radioYoutubeAlways.setCheckedWithoutClickListener(true)
            getString(R.string.pref_key_open_links_in_youtube_ask) ->
                radioYoutubeAsk.setCheckedWithoutClickListener(true)
            getString(R.string.pref_key_open_links_in_youtube_never) ->
                radioYoutubeNever.setCheckedWithoutClickListener(true)
        }

        radioYoutubeAlways.onClickListener(::onClickYoutubeAlwaysOption)
        radioYoutubeAsk.onClickListener(::onClickYoutubeAskOption)
        radioYoutubeNever.onClickListener(::onClickYoutubeNeverOption)

        setupRadioGroups()
    }

    private fun setupRadioGroups() {
        addToRadioGroup(
            radioAlways,
            radioAskBeforeOpening,
            radioNever,
        )
        addToRadioGroup(
            radioYoutubeAlways,
            radioYoutubeAsk,
            radioYoutubeNever,
        )
    }

    private fun buildExceptionsSection(context: Context): View {
        val palette = CanoverColors.forContext(context)
        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val root = LinearLayout(context).apply {
            id = R.id.open_links_exceptions_section
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }

        val categoryHeader = TextView(context).apply {
            setText(R.string.preferences_open_links_in_apps_exceptions_category)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.keyText)
            setPadding(dp(4), dp(8), dp(4), dp(4))
        }
        root.addView(categoryHeader)

        val introText = TextView(context).apply {
            setText(R.string.preferences_open_links_in_apps_exceptions_intro)
            textSize = 13f
            setTextColor(palette.keyText)
            alpha = 0.8f
            setPadding(dp(4), 0, dp(4), dp(12))
        }
        root.addView(introText)

        val editorCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(palette.cardTop)
                cornerRadius = 16f * density
                setStroke(dp(1).coerceAtLeast(1), palette.cardStroke)
            }
        }

        domainInput = EditText(context).apply {
            id = R.id.open_links_exception_domain_input
            setHint(R.string.preferences_open_links_in_apps_exception_domain_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_DONE
            setSingleLine(true)
            setTextColor(palette.keyText)
            setHintTextColor(palette.dotEmpty)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submitException()
                    true
                } else {
                    false
                }
            }
        }
        editorCard.addView(
            domainInput,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(10) },
        )

        val modeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val alwaysKey = getString(R.string.pref_key_open_links_in_apps_always)
        val askKey = getString(R.string.pref_key_open_links_in_apps_ask)
        val neverKey = getString(R.string.pref_key_open_links_in_apps_never)

        modeAlwaysButton = createModeChipButton(
            context = context,
            buttonId = R.id.open_links_exception_mode_always,
            label = getString(R.string.preferences_open_links_in_apps_always),
        ) {
            selectedNewExceptionMode = alwaysKey
            refreshNewExceptionModeButtons()
        }
        modeAskButton = createModeChipButton(
            context = context,
            buttonId = R.id.open_links_exception_mode_ask,
            label = getString(R.string.preferences_open_links_in_apps_ask),
        ) {
            selectedNewExceptionMode = askKey
            refreshNewExceptionModeButtons()
        }
        modeNeverButton = createModeChipButton(
            context = context,
            buttonId = R.id.open_links_exception_mode_never,
            label = getString(R.string.preferences_open_links_in_apps_never),
        ) {
            selectedNewExceptionMode = neverKey
            refreshNewExceptionModeButtons()
        }

        modeRow.addView(
            modeAlwaysButton,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            },
        )
        modeRow.addView(
            modeAskButton,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            },
        )
        modeRow.addView(
            modeNeverButton,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        editorCard.addView(
            modeRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(10) },
        )

        errorTextView = TextView(context).apply {
            id = R.id.open_links_exception_error
            setTextColor(ERROR_TEXT_COLOR)
            textSize = 13f
            visibility = View.GONE
            setPadding(0, 0, 0, dp(8))
        }
        editorCard.addView(errorTextView)

        addExceptionButton = Button(context).apply {
            id = R.id.open_links_exception_add_button
            setText(R.string.preferences_open_links_in_apps_exception_add)
            isAllCaps = false
            minHeight = dp(44)
            setTextColor(palette.keyText)
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(palette.keyTop)
                cornerRadius = 12f * density
                setStroke(dp(1).coerceAtLeast(1), palette.keyStroke)
            }
            setOnClickListener { submitException() }
        }
        editorCard.addView(
            addExceptionButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        root.addView(
            editorCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(12) },
        )

        emptyExceptionsView = TextView(context).apply {
            id = R.id.open_links_exceptions_empty_view
            setText(R.string.preferences_open_links_in_apps_exception_empty)
            textSize = 13f
            setTextColor(palette.keyText)
            alpha = 0.7f
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        root.addView(emptyExceptionsView)

        exceptionsListContainer = LinearLayout(context).apply {
            id = R.id.open_links_exceptions_list_container
            orientation = LinearLayout.VERTICAL
        }
        root.addView(
            exceptionsListContainer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        return root
    }

    private fun createModeChipButton(
        context: Context,
        buttonId: Int,
        label: String,
        onClick: () -> Unit,
    ): Button {
        val density = resources.displayMetrics.density
        val padH = (8 * density).toInt()
        val padV = (6 * density).toInt()
        return Button(context).apply {
            id = buttonId
            text = label
            isAllCaps = false
            textSize = 12f
            minHeight = (38 * density).toInt()
            minimumHeight = (38 * density).toInt()
            minWidth = 0
            minimumWidth = 0
            setPadding(padH, padV, padH, padV)
            setOnClickListener { onClick() }
        }
    }

    private fun styleModeChipButton(
        button: Button,
        selected: Boolean,
        palette: CanoverColors,
    ) {
        val density = resources.displayMetrics.density
        button.isSelected = selected
        button.setTypeface(button.typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
        button.setTextColor(palette.keyText)
        button.background = GradientDrawable().apply {
            setColor(if (selected) palette.keyBottomPressed else palette.keyTop)
            cornerRadius = 10f * density
            setStroke(
                ((if (selected) 2f else 1f) * density).toInt().coerceAtLeast(1),
                if (selected) palette.dotFilled else palette.keyStroke,
            )
        }
    }

    private fun refreshNewExceptionModeButtons() {
        if (!::modeAlwaysButton.isInitialized) return
        val palette = CanoverColors.forContext(requireContext())
        val isNormalMode = settings.lastKnownMode == BrowsingMode.Normal
        val alwaysKey = getString(R.string.pref_key_open_links_in_apps_always)
        val askKey = getString(R.string.pref_key_open_links_in_apps_ask)
        val neverKey = getString(R.string.pref_key_open_links_in_apps_never)

        modeAlwaysButton.visibility = if (isNormalMode) View.VISIBLE else View.GONE
        if (!isNormalMode && selectedNewExceptionMode == alwaysKey) {
            selectedNewExceptionMode = askKey
        }

        styleModeChipButton(modeAlwaysButton, selectedNewExceptionMode == alwaysKey, palette)
        styleModeChipButton(modeAskButton, selectedNewExceptionMode == askKey, palette)
        styleModeChipButton(modeNeverButton, selectedNewExceptionMode == neverKey, palette)
    }

    private fun submitException() {
        val rawDomain = domainInput.text?.toString().orEmpty()
        val saved = settings.setOpenLinksInAppsException(rawDomain, selectedNewExceptionMode)
        if (!saved) {
            errorTextView.setText(R.string.preferences_open_links_in_apps_exception_invalid_domain)
            errorTextView.visibility = View.VISIBLE
            return
        }
        errorTextView.visibility = View.GONE
        errorTextView.text = ""
        domainInput.setText("")
        hideKeyboard()
        refreshExceptionsUi()
    }

    private fun refreshExceptionsUi() {
        if (!::exceptionsListContainer.isInitialized) return
        refreshNewExceptionModeButtons()

        val context = requireContext()
        val palette = CanoverColors.forContext(context)
        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val isNormalMode = settings.lastKnownMode == BrowsingMode.Normal
        val alwaysKey = getString(R.string.pref_key_open_links_in_apps_always)
        val askKey = getString(R.string.pref_key_open_links_in_apps_ask)
        val neverKey = getString(R.string.pref_key_open_links_in_apps_never)

        val exceptions = settings.getOpenLinksInAppsExceptions()
        exceptionsListContainer.removeAllViews()
        emptyExceptionsView.visibility = if (exceptions.isEmpty()) View.VISIBLE else View.GONE

        for ((domain, mode) in exceptions) {
            val rowCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable().apply {
                    setColor(palette.cardTop)
                    cornerRadius = 14f * density
                    setStroke(dp(1).coerceAtLeast(1), palette.cardStroke)
                }
            }

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val labelColumn = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
            val domainText = TextView(context).apply {
                id = R.id.open_links_exception_row_domain
                text = domain
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(palette.keyText)
            }
            val summaryText = TextView(context).apply {
                id = R.id.open_links_exception_row_summary
                text = modeDisplayString(mode, isNormalMode)
                textSize = 13f
                setTextColor(palette.keyText)
                alpha = 0.8f
            }
            labelColumn.addView(domainText)
            labelColumn.addView(summaryText)
            topRow.addView(
                labelColumn,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )

            val removeButton = createModeChipButton(
                context = context,
                buttonId = R.id.open_links_exception_row_remove_button,
                label = getString(R.string.preferences_open_links_in_apps_exception_remove),
            ) {
                settings.removeOpenLinksInAppsException(domain)
                refreshExceptionsUi()
            }
            styleModeChipButton(removeButton, selected = false, palette = palette)
            topRow.addView(
                removeButton,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
            rowCard.addView(
                topRow,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(8) },
            )

            val rowModes = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val rowAlways = createModeChipButton(
                context = context,
                buttonId = R.id.open_links_exception_row_mode_always,
                label = getString(R.string.preferences_open_links_in_apps_always),
            ) {
                settings.setOpenLinksInAppsException(domain, alwaysKey)
                refreshExceptionsUi()
            }.apply {
                visibility = if (isNormalMode) View.VISIBLE else View.GONE
            }
            val rowAsk = createModeChipButton(
                context = context,
                buttonId = R.id.open_links_exception_row_mode_ask,
                label = getString(R.string.preferences_open_links_in_apps_ask),
            ) {
                settings.setOpenLinksInAppsException(domain, askKey)
                refreshExceptionsUi()
            }
            val rowNever = createModeChipButton(
                context = context,
                buttonId = R.id.open_links_exception_row_mode_never,
                label = getString(R.string.preferences_open_links_in_apps_never),
            ) {
                settings.setOpenLinksInAppsException(domain, neverKey)
                refreshExceptionsUi()
            }

            styleModeChipButton(rowAlways, mode == alwaysKey, palette)
            styleModeChipButton(rowAsk, mode == askKey || (!isNormalMode && mode == alwaysKey), palette)
            styleModeChipButton(rowNever, mode == neverKey, palette)

            rowModes.addView(
                rowAlways,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                },
            )
            rowModes.addView(
                rowAsk,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                },
            )
            rowModes.addView(
                rowNever,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )

            rowCard.addView(
                rowModes,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )

            exceptionsListContainer.addView(
                rowCard,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(8) },
            )
        }
    }

    private fun modeDisplayString(modePrefKey: String, isNormalMode: Boolean): String =
        when (modePrefKey) {
            getString(R.string.pref_key_open_links_in_apps_always) ->
                if (isNormalMode) {
                    getString(R.string.preferences_open_links_in_apps_always)
                } else {
                    getString(R.string.preferences_open_links_in_apps_ask)
                }
            getString(R.string.pref_key_open_links_in_apps_ask) ->
                getString(R.string.preferences_open_links_in_apps_ask)
            else -> getString(R.string.preferences_open_links_in_apps_never)
        }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view?.windowToken, 0)
    }

    private fun onClickAlwaysOption() {
        settings.openLinksInExternalApp = getString(R.string.pref_key_open_links_in_apps_always)
    }

    private fun onClickAskOption() {
        settings.openLinksInExternalApp = getString(R.string.pref_key_open_links_in_apps_ask)
    }

    private fun onClickNeverOption() {
        settings.openLinksInExternalApp = getString(R.string.pref_key_open_links_in_apps_never)
    }

    private fun onClickYoutubeAlwaysOption() {
        settings.openLinksInYoutube = getString(R.string.pref_key_open_links_in_youtube_always)
    }

    private fun onClickYoutubeAskOption() {
        settings.openLinksInYoutube = getString(R.string.pref_key_open_links_in_youtube_ask)
    }

    private fun onClickYoutubeNeverOption() {
        settings.openLinksInYoutube = getString(R.string.pref_key_open_links_in_youtube_never)
    }

    companion object {
        private const val KEY_DRAFT_DOMAIN = "draft_domain"
        private const val KEY_SELECTED_EXCEPTION_MODE = "selected_exception_mode"
        private const val ERROR_TEXT_COLOR = 0xFFEF4444.toInt()
    }
}
