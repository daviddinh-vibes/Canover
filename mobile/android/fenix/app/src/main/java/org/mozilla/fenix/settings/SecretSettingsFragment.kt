/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.navigation.NavDirections
import androidx.navigation.findNavController
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.system.exitProcess
import mozilla.components.compose.base.button.FilledButton
import mozilla.components.feature.addons.ui.AddonFilePicker
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.Config
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.application
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.ext.showToolbarWithIconButton
import org.mozilla.fenix.settings.biometric.AppLockRateLimiter
import org.mozilla.fenix.theme.FirefoxTheme
import org.mozilla.fenix.utils.SecretSettingsPrefDefaults
import org.mozilla.fenix.utils.Settings

/**
 * Hidden settings screen (owner-decided name for the former Secret Settings) allowing users to
 * configure Canover developer options not intended for general release. Opened from the About
 * page via the three-tap unlock or the "Hidden settings" entry at the bottom of About.
 */
class SecretSettingsFragment : PreferenceFragmentCompat(), SystemInsetsPaddedFragment {

    private val args by navArgs<SecretSettingsFragmentArgs>()

    private var addonFilePicker: AddonFilePicker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The add-on file picker must register its activity-result launcher before the fragment
        // reaches STARTED, so it is created here and not lazily on the first click.
        addonFilePicker =
            AddonFilePicker(requireContext(), requireComponents.addonManager).also { picker ->
                picker.registerForResults(this)
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val context = inflater.context
        val preferencesView =
            checkNotNull(super.onCreateView(inflater, container, savedInstanceState)) {
                "PreferenceFragmentCompat returned null from onCreateView"
            }

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams =
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )

            // View for the list of preferences.
            addView(
                preferencesView,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f),
            )

            // View for the bottom aligned reset button.
            addView(
                ComposeView(context).apply {
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        FirefoxTheme {
                            FilledButton(
                                text = stringResource(R.string.preferences_debug_settings_reset_defaults),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                                onClick = ::showResetConfirmationDialog,
                            )
                        }
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
    }

    override fun onResume() {
        super.onResume()

        val showSearch = !args.searchInProgress

        if (showSearch) {
            showToolbarWithIconButton(
                title = getString(R.string.preferences_debug_settings),
                contentDescription = getString(R.string.settings_search_button_content_description),
                iconResId = iconsR.drawable.mozac_ic_search_24,
                onClick = {
                    findNavController().navigate(R.id.action_secretSettingsFragment_to_secretSettingsSearchFragment)
                },
            )
        } else {
            showToolbar(getString(R.string.preferences_debug_settings))
        }

        applyTechnicalTermsToTitles(requireComponents.settings)

        args.preferenceToScrollTo?.let {
            scrollToPreferenceWithHighlight(it)
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val settings = requireComponents.settings

        setPreferencesFromResource(R.xml.secret_settings_preferences, rootKey)

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_use_technical_terms).apply {
            isChecked = settings.useTechnicalTerms
            onPreferenceChangeListener =
                object : SharedPreferenceUpdater() {
                    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                        if (!super.onPreferenceChange(preference, newValue)) {
                            return false
                        }
                        // The toggle lives on this screen, so refresh affected row titles in place.
                        applyTechnicalTermsToTitles(requireComponents.settings)
                        return true
                    }
                }
        }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_persistent_debug_menu).apply {
            isVisible = true
            isChecked = settings.isDebugMenuPersistentlyRevealed
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }

        // Canover developer settings (UPDATE-317/318): rows moved here from Settings and Extra
        // settings. "Allow screenshots in sensitive areas" is deliberately independent of the
        // "Show hidden settings" visibility toggle: it keeps working even while the section is
        // hidden from the About page (owner decision).
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_dev_debug_allow_capture_of_secure_screens)
            .apply {
                isChecked = settings.allowScreenCaptureInSecureScreens
                applyTechnicalTermsToTitles(settings)
                onPreferenceChangeListener =
                    object : SharedPreferenceUpdater() {
                        override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                            if (!super.onPreferenceChange(preference, newValue)) {
                                return false
                            }
                            (activity as? HomeActivity)?.updateSecureWindowFlags()
                            return true
                        }
                    }
            }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_app_lock_rate_limit)
            .apply {
                isChecked = settings.appLockRateLimitEnabled
                onPreferenceChangeListener =
                    object : SharedPreferenceUpdater() {
                        override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                            if (!super.onPreferenceChange(preference, newValue)) {
                                return false
                            }
                            if (newValue == false) {
                                AppLockRateLimiter(requireContext(), settings.preferences).registerSuccess()
                            }
                            return true
                        }
                    }
            }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_show_ai_in_private_mode)
            .apply {
                isChecked = settings.showAiInPrivateMode
                onPreferenceChangeListener =
                    Preference.OnPreferenceChangeListener { _, newValue ->
                        val enabled = newValue == true
                        settings.showAiInPrivateMode = enabled
                        if (!enabled) {
                            settings.canoverAiPrivateConsentGranted = false
                        }
                        true
                    }
            }

        requirePreference<Preference>(R.string.pref_key_randomize_visuals).apply {
            onPreferenceClickListener =
                Preference.OnPreferenceClickListener {
                    org.mozilla.fenix.theme.randomizeVelvetTexture()
                    org.mozilla.fenix.theme.randomizeStardustPattern()
                    Toast.makeText(
                        requireContext(),
                        R.string.preferences_randomize_visuals_toast,
                        Toast.LENGTH_SHORT,
                    ).show()
                    requireActivity().recreate()
                    true
                }
        }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_flex_bring_back_velvet).apply {
            isVisible = org.mozilla.fenix.flex.FlexEdition.isFlexEdition
            val flexPrefs = org.mozilla.fenix.flex.data.FlexPreferences(requireContext())
            isChecked = flexPrefs.bringBackVelvetTheme
            onPreferenceChangeListener =
                Preference.OnPreferenceChangeListener { _, newValue ->
                    flexPrefs.bringBackVelvetTheme = newValue == true
                    true
                }
        }
        requirePreference<Preference>(R.string.pref_key_flex_settings_shortcut).apply {
            isVisible = org.mozilla.fenix.flex.FlexEdition.isFlexEdition
        }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_leakcanary).apply {
            // LeakCanary is only packaged in non-release builds.
            isVisible = !Config.channel.isReleased
            onPreferenceChangeListener =
                Preference.OnPreferenceChangeListener { _, newValue ->
                    requireContext().application.updateLeakCanaryState(newValue == true)
                    true
                }
        }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_remote_debugging).apply {
            onPreferenceChangeListener =
                Preference.OnPreferenceChangeListener { preference, newValue ->
                    val enabled = newValue as Boolean
                    settings.preferences.edit { putBoolean(preference.key, enabled) }
                    requireComponents.core.engine.settings.remoteDebuggingEnabled = enabled
                    true
                }
        }

        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_enable_gecko_logs).apply {
            onPreferenceChangeListener =
                Preference.OnPreferenceChangeListener { _, newValue ->
                    settings.enableGeckoLogs = newValue as Boolean
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.quit_application),
                        Toast.LENGTH_LONG,
                    ).show()
                    Handler(Looper.getMainLooper()).postDelayed(
                        {
                            exitProcess(0)
                        },
                        RESTART_DELAY_MILLIS,
                    )
                    true
                }
        }

    }

    /**
     * Rows on this screen whose titles follow the "Use technical terms" toggle: the screenshots
     * row is shown as the owner-specified codename title while the mode is on.
     */
    private fun applyTechnicalTermsToTitles(settings: Settings) {
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_dev_debug_allow_capture_of_secure_screens)
            .setTitle(
                if (settings.useTechnicalTerms) {
                    R.string.preferences_disable_flag_secure_globally
                } else {
                    R.string.preferences_allow_screenshots_in_sensitive_areas
                },
            )
    }

    private fun showResetConfirmationDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.preferences_debug_settings_reset_defaults)
            .setMessage(R.string.preferences_debug_settings_reset_defaults_message)
            .setPositiveButton(R.string.preferences_debug_settings_reset_defaults_confirm) { _, _ ->
                SecretSettingsPrefDefaults(requireComponents.settings).resetAll(preferenceScreen) {
                    (activity as? HomeActivity)?.updateSecureWindowFlags()
                }
                reloadPreferenceFragment()
            }
            .setNegativeButton(R.string.preferences_debug_settings_reset_defaults_cancel) { dialog, _ ->
                dialog.cancel()
            }
            .show()
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        val directions =
            when (preference.key) {
                resources.getString(R.string.pref_key_show_debug_info) -> {
                    SecretSettingsFragmentDirections.actionSecretSettingsFragmentToDebugInfoBottomSheetFragment()
                }
                resources.getString(R.string.pref_key_flex_settings_shortcut) -> {
                    SecretSettingsFragmentDirections.actionSecretSettingsFragmentToFlexSettingsShortcutFragment()
                }

                // Only displayed when Hidden settings are unlocked
                resources.getString(R.string.pref_key_install_local_addon) -> {
                    addonFilePicker?.launch()
                    return super.onPreferenceTreeClick(preference)
                }

                else -> return super.onPreferenceTreeClick(preference)
            }
        navigateFromSecretSettings(directions)
        return true
    }

    private fun reloadPreferenceFragment() {
        setPreferencesFromResource(R.xml.secret_settings_preferences, null)
        onCreatePreferences(null, null)
    }

    private fun navigateFromSecretSettings(directions: NavDirections) {
        view?.findNavController()?.let { navController ->
            if (navController.currentDestination?.id == R.id.secretSettingsPreference) {
                navController.navigate(directions)
            }
        }
    }

    companion object {
        // Delay before the app restarts after toggling Gecko logs (matches SettingsFragment).
        private const val RESTART_DELAY_MILLIS = 2000L
    }
}
