/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.findNavController
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.mozilla.fenix.R
import org.mozilla.fenix.crashes.CrashLogStore
import org.mozilla.fenix.crashes.crashReportOption
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.settings.biometric.AppLockSession
import org.mozilla.fenix.settings.biometric.AppLockTimeout
import org.mozilla.fenix.settings.backup.CanoverBackupUiCoordinator
import org.mozilla.fenix.settings.biometric.PinVerifyOverlay
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.mozilla.fenix.utils.technicalLabel

/** Extra Canover settings: app lock, download options, diagnostics. */
class ExtraSettingsFragment : PreferenceFragmentCompat(), SystemInsetsPaddedFragment {

    private lateinit var appLockTimeoutPreference: ListPreference
    private lateinit var securityQuestionsPreference: SwitchPreferenceCompat
    private lateinit var editSecurityQuestionsPreference: Preference
    private var pinVerifyOverlay: PinVerifyOverlay? = null
    private val backupCoordinator = CanoverBackupUiCoordinator(this)

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences_extra_settings, rootKey)

        val settings: Settings = requireContext().components.settings

        appLockTimeoutPreference = requirePreference(R.string.pref_key_app_lock_timeout)
        securityQuestionsPreference = requirePreference(R.string.pref_key_app_lock_security_questions)
        editSecurityQuestionsPreference = requirePreference(R.string.pref_key_app_lock_edit_security_questions)
        setupAppLockTimeoutPreference(settings)
        setupAppLockPreference(settings)
        setupSecurityQuestionsPreference(settings)
        applyTechnicalTitles(settings)

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_pin_key_sounds).apply {
            isChecked = settings.pinKeySoundsEnabled
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_canover_reduce_motion).apply {
            isChecked = settings.canoverReduceMotion
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_fab_bolt).apply {
            isChecked = settings.fabBolt
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }

        // The former "Debug mode" toggle and the "Allow screenshots in sensitive areas" switch
        // moved into Hidden settings (About > tap the wordmark three times; UPDATE-317/318).

        backupCoordinator.bindPreferences(
            exportPreference = requirePreference(R.string.pref_key_backup_export),
            restorePreference = requirePreference(R.string.pref_key_backup_restore),
        )
        requirePreference<Preference>(R.string.pref_key_extra_userscripts).onPreferenceClickListener =
            Preference.OnPreferenceClickListener {
                findNavController().navigate(R.id.flexUserscriptsFragment)
                true
            }
        setupCrashLogPreference()
    }

    /**
     * Row titles that follow the "Use technical terms" toggle in Hidden settings: the app lock
     * row shows its internal codename while the mode is on. Re-applied on resume so flipping the
     * toggle updates this screen without re-entering.
     */
    private fun applyTechnicalTitles(settings: Settings) {
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_app_lock).title =
            settings.technicalLabel(requireContext(), R.string.preferences_app_lock, "app_lock")
    }

    /**
     * Export row for Canover's local crash logs (B-lite): crashes never upload; this is the
     * only way they leave the device. The row is disabled while the store is empty.
     */
    private fun setupCrashLogPreference() {
        val store = CrashLogStore(requireContext())
        requirePreference<Preference>(R.string.pref_key_crash_logs).apply {
            updateCrashLogSummary(store)
            onPreferenceClickListener = {
                if (store.logs().isNotEmpty()) {
                    showCrashLogDialog(store)
                }
                true
            }
        }
    }

    private fun showCrashLogDialog(store: CrashLogStore) {
        val context = requireContext()
        val settings = context.components.settings
        val crashReportingAllowed =
            settings.isCrashReportingEnabled &&
                settings.crashReportOption() != mozilla.components.lib.crash.store.CrashReportOption.Never
        val paddingPx = (20 * resources.displayMetrics.density).toInt()
        val descriptionInput = EditText(context).apply {
            hint = getString(R.string.preferences_crash_logs_description_hint)
            inputType =
                InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            maxLines = 4
        }
        val inputContainer = FrameLayout(context).apply {
            setPadding(paddingPx, paddingPx / 2, paddingPx, 0)
            addView(descriptionInput)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.preferences_crash_logs)
            .setMessage(
                if (crashReportingAllowed) {
                    getString(
                        R.string.preferences_crash_logs_summary,
                        store.logs().size,
                        store.totalBytes() / 1024,
                    )
                } else {
                    getString(R.string.preferences_crash_logs_disabled_message)
                },
            )
            .setView(inputContainer)
            .setPositiveButton(
                if (crashReportingAllowed) {
                    R.string.preferences_crash_logs_share
                } else {
                    R.string.preferences_crash_logs_enable
                },
            ) { _, _ ->
                if (crashReportingAllowed) {
                    store.shareIntent(descriptionInput.text?.toString())?.let { shareIntent ->
                        startActivity(Intent.createChooser(shareIntent, getString(R.string.preferences_crash_logs)))
                    }
                } else {
                    findNavController().navigate(R.id.action_extraSettingsFragment_to_dataChoicesFragment)
                }
            }
            .setNeutralButton(R.string.preferences_crash_logs_clear) { _, _ ->
                store.clear()
                updateCrashLogSummary(store)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateCrashLogSummary(store: CrashLogStore) {
        requirePreference<Preference>(R.string.pref_key_crash_logs).apply {
            val logs = store.logs()
            isEnabled = logs.isNotEmpty()
            summary =
                if (logs.isEmpty()) {
                    getString(R.string.preferences_crash_logs_summary_none)
                } else {
                    getString(
                        R.string.preferences_crash_logs_summary,
                        logs.size,
                        store.totalBytes() / 1024,
                    )
                }
        }
    }

    private fun setupAppLockTimeoutPreference(settings: Settings) {
        with(appLockTimeoutPreference) {
            onPreferenceChangeListener = { preference, newValue ->
                val minutes =
                    (newValue as? String)?.toIntOrNull()?.takeIf {
                        it in AppLockTimeout.VALID_MINUTES
                    }
                val listPreference = preference as? ListPreference

                when {
                    minutes == null || listPreference == null -> false
                    minutes == 10 && settings.appLockTimeoutMinutes != 10 -> {
                        confirmTenMinuteTimeout(settings, listPreference)
                        false
                    }
                    else -> {
                        applyAppLockTimeout(settings, listPreference, minutes)
                        true
                    }
                }
            }
            refreshAppLockTimeout(settings)
        }
    }

    private fun confirmTenMinuteTimeout(settings: Settings, preference: ListPreference) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.app_lock_timeout_ten_minutes_confirm_title)
            .setMessage(R.string.app_lock_timeout_ten_minutes_warning)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.app_lock_timeout_ten_minutes_confirm_action) { _, _ ->
                applyAppLockTimeout(settings, preference, 10)
            }
            .show()
    }

    private fun applyAppLockTimeout(
        settings: Settings,
        preference: ListPreference,
        minutes: Int,
    ) {
        settings.appLockTimeoutMinutes = minutes
        preference.value = minutes.toString()
        refreshAppLockTimeout(settings)
    }

    private fun refreshAppLockTimeout(settings: Settings) {
        val minutes = settings.appLockTimeoutMinutes
        val entryIndex = appLockTimeoutPreference.entryValues.indexOf(minutes.toString())
        appLockTimeoutPreference.isEnabled = settings.appLockEnabled
        appLockTimeoutPreference.value = minutes.toString()
        appLockTimeoutPreference.summary =
            if (settings.appLockEnabled) {
                appLockTimeoutPreference.entries.getOrNull(entryIndex)
            } else {
                getString(R.string.preferences_app_lock_timeout_disabled)
            }
    }

    private fun setupAppLockPreference(settings: Settings) {
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_app_lock).apply {
            isChecked = settings.appLockEnabled

            onPreferenceChangeListener = { _: Preference, newValue: Any? ->
                val enabled = newValue as Boolean
                when {
                    // Turning it on goes through the PIN setup flow, which enables the
                    // setting only after the PIN has been chosen and confirmed.
                    enabled -> {
                        findNavController().navigate(R.id.action_extraSettingsFragment_to_appPinSetupFragment)
                        false
                    }

                    // Turning App lock off also removes the stored PIN, so it must be
                    // confirmed with the current PIN first (BUG-030): the switch flips only
                    // once the verification overlay has accepted it.
                    AppPinManager(requireContext()).hasPin() -> {
                        showPinVerifyOverlay(R.string.app_lock_disable_prompt_title, settings) {
                            AppPinManager(requireContext()).clearPin()
                            settings.appLockEnabled = false
                            settings.appLockSecurityQuestionsEnabled = false
                            refreshAppLockPreferences(settings)
                        }
                        false
                    }

                    // No PIN stored although the setting is on (stale state): just turn it off.
                    else -> {
                        AppPinManager(requireContext()).clearSecurityQuestions()
                        settings.appLockEnabled = false
                        settings.appLockSecurityQuestionsEnabled = false
                        refreshAppLockTimeout(settings)
                        refreshSecurityQuestionsPreference(settings)
                        true
                    }
                }
            }
        }
    }

    private fun setupSecurityQuestionsPreference(settings: Settings) {
        refreshSecurityQuestionsPreference(settings)
        securityQuestionsPreference.onPreferenceChangeListener = { _: Preference, newValue: Any? ->
            val enabled = newValue as Boolean
            val pinManager = AppPinManager(requireContext())
            when {
                !settings.appLockEnabled || !pinManager.hasPin() -> false
                enabled -> {
                    findNavController().navigate(
                        R.id.action_extraSettingsFragment_to_securityQuestionsSetupFragment,
                    )
                    false
                }
                else -> {
                    showPinVerifyOverlay(
                        R.string.app_lock_security_questions_disable_prompt_title,
                        settings,
                    ) {
                        pinManager.clearSecurityQuestions()
                        settings.appLockSecurityQuestionsEnabled = false
                        refreshAppLockPreferences(settings)
                    }
                    false
                }
            }
        }
        editSecurityQuestionsPreference.onPreferenceClickListener = {
            val pinManager = AppPinManager(requireContext())
            if (settings.appLockEnabled && pinManager.hasPin()) {
                showPinVerifyOverlay(
                    titleRes = R.string.app_lock_security_questions_edit_prompt_title,
                    settings = settings,
                ) {
                    findNavController().navigate(
                        R.id.action_extraSettingsFragment_to_securityQuestionsSetupFragment,
                    )
                }
            }
            true
        }
    }

    private fun showPinVerifyOverlay(
        titleRes: Int,
        settings: Settings,
        onVerified: () -> Unit,
    ) {
        pinVerifyOverlay?.dismiss()
        pinVerifyOverlay = PinVerifyOverlay(
            activity = requireActivity() as AppCompatActivity,
            titleText = getString(titleRes),
            onVerified = onVerified,
            onDismissed = { pinVerifyOverlay = null },
            onPinReset = {
                AppLockSession.shared.onUnlocked()
                refreshAppLockPreferences(settings)
            },
            onDataWiped = { refreshAppLockPreferences(settings) },
        ).also { it.show() }
    }

    private fun refreshAppLockPreferences(settings: Settings) {
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_app_lock).isChecked =
            settings.appLockEnabled
        refreshAppLockTimeout(settings)
        refreshSecurityQuestionsPreference(settings)
    }

    private fun refreshSecurityQuestionsPreference(settings: Settings) {
        val pinManager = AppPinManager(requireContext())
        val appLockActive = settings.appLockEnabled && pinManager.hasPin()
        val configuredCount = pinManager.configuredSecurityQuestions().size
        val questionsActive = appLockActive &&
            settings.appLockSecurityQuestionsEnabled &&
            configuredCount > 0
        securityQuestionsPreference.isEnabled = appLockActive
        securityQuestionsPreference.isChecked = questionsActive
        editSecurityQuestionsPreference.isVisible = questionsActive
        editSecurityQuestionsPreference.isEnabled = questionsActive
        if (questionsActive) {
            editSecurityQuestionsPreference.summary = if (configuredCount == 1) {
                getString(R.string.preferences_app_lock_edit_security_questions_summary_one)
            } else {
                getString(R.string.preferences_app_lock_edit_security_questions_summary_many, configuredCount)
            }
        }
    }

    override fun onDestroy() {
        // The overlay lives in the activity window; release it (and its back callback) with
        // the screen that owns it.
        pinVerifyOverlay?.dismiss()
        pinVerifyOverlay = null
        backupCoordinator.clearPendingSecrets()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        showToolbar(getString(R.string.preferences_extra_settings))
        val settings = requireContext().components.settings
        applyTechnicalTitles(settings)
        refreshAppLockPreferences(settings)
        updateCrashLogSummary(CrashLogStore(requireContext()))
        arguments?.getString("preference_to_scroll_to")?.let {
            scrollToPreferenceWithHighlight(it)
        }
    }
}
