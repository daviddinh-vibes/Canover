/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.Manifest.permission.ACCESS_LOCAL_NETWORK
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDirections
import androidx.navigation.findNavController
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.lang.ref.WeakReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mozilla.components.browser.state.state.selectedOrDefaultSearchEngine
import mozilla.components.concept.engine.Engine
import mozilla.components.service.fxrelay.eligibility.Eligible
import mozilla.components.support.base.feature.ViewBoundFeatureWrapper
import mozilla.components.support.ktx.android.view.showKeyboard
import mozilla.components.support.utils.BuildManufacturerChecker
import mozilla.components.support.utils.DateTimeProvider
import mozilla.components.support.utils.DefaultDateTimeProvider
import mozilla.components.support.utils.ext.navigateToDefaultBrowserAppsSettings
import mozilla.components.ui.icons.R as iconsR
import mozilla.components.ui.widgets.withCenterAlignedButtons
import org.mozilla.fenix.FeatureFlags
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.components.Components
import org.mozilla.fenix.databinding.AmoCollectionOverrideDialogBinding
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.getPreferenceKey
import org.mozilla.fenix.ext.navigateToAppDetailsSettings
import org.mozilla.fenix.ext.navigateToNotificationsSettings
import org.mozilla.fenix.ext.openInNewTab
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.ext.showToolbarWithIconButton
import org.mozilla.fenix.home.maybeNavigateToSystemSetToDefaultAction
import org.mozilla.fenix.home.maybeRequestDefaultBrowserPrompt
import org.mozilla.fenix.library.history.CanoverHistoryRetention
import org.mozilla.fenix.library.history.HistoryRetentionPeriod
import org.mozilla.fenix.nimbus.FxNimbus
import org.mozilla.fenix.snackbar.FenixSnackbarDelegate
import org.mozilla.fenix.snackbar.SnackbarBinding
import org.mozilla.fenix.utils.Settings
import org.mozilla.fenix.utils.technicalLabel

/** Main settings screen. */
@Suppress("LargeClass", "TooManyFunctions")
class SettingsFragment : PreferenceFragmentCompat(), SystemInsetsPaddedFragment {

    private val args by navArgs<SettingsFragmentArgs>()
    private lateinit var components: Components
    private val snackbarBinding = ViewBoundFeatureWrapper<SnackbarBinding>()

    private val requestLocalNetworkPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            localNetworkPermissionRequestAttempted = true
            setupLocalNetworkPreference(isGranted)
        }

    private var localNetworkPermissionRequestAttempted = false

    private val dateTimeProvider: DateTimeProvider by lazy { DefaultDateTimeProvider() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        components = requireContext().components

        findPreference<Preference>(getPreferenceKey(R.string.pref_key_translation))?.isVisible =
            FxNimbus.features.translations.value().globalSettingsEnabled &&
                components.core.store.state.translationEngine.isEngineSupported == true

    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)
        findPreference<Preference>(getString(R.string.pref_key_flex_change_workspaces))?.isVisible =
            org.mozilla.fenix.flex.FlexEdition.isFlexEdition
        if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
            findPreference<Preference>(getString(R.string.pref_key_canover_ai_page_assistant))?.let { aiPref ->
                aiPref.isVisible = false
                aiPref.parent?.removePreference(aiPref)
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        snackbarBinding.set(
            feature =
                SnackbarBinding(
                    context = requireContext(),
                    browserStore = components.core.store,
                    appStore = components.appStore,
                    snackbarDelegate = FenixSnackbarDelegate(view),
                    navController = findNavController(),
                    tabsUseCases = components.useCases.tabsUseCases,
                    customTabSessionId = null,
                ),
            owner = this,
            view = view,
        )
    }

    override fun onResume() {
        super.onResume()

        // Use nimbus to set the title, and a trivial addition
        val nimbusValidation = FxNimbus.features.nimbusValidation.value()

        val title = nimbusValidation.settingsTitle
        val suffix = nimbusValidation.settingsPunctuation
        val toolbarTitle = "$title$suffix"

        val showSearch = !args.searchInProgress

        if (showSearch) {
            showToolbarWithIconButton(
                title = toolbarTitle,
                contentDescription = getString(R.string.settings_search_button_content_description),
                iconResId = iconsR.drawable.mozac_ic_search_24,
                onClick = {
                    findNavController().navigate(R.id.action_settingsFragment_to_settingsSearchFragment)
                },
            )
        } else {
            showToolbar(toolbarTitle)
        }

        update(settings = requireComponents.settings)

        requireView()
            .findViewById<RecyclerView>(R.id.recycler_view)
            ?.hideInitialScrollBar(viewLifecycleOwner.lifecycleScope)

        args.preferenceToScrollTo?.let {
            scrollToPreferenceWithHighlight(it)
        }
    }

    private fun update(settings: Settings) {
        val aboutPreference = requirePreference<Preference>(R.string.pref_key_about)
        val appName = getString(R.string.app_name)
        aboutPreference.title = getString(R.string.preferences_about, appName)

        val deleteBrowsingDataPreference =
            requirePreference<Preference>(R.string.pref_key_delete_browsing_data_on_quit_preference)
        deleteBrowsingDataPreference.summary =
            if (settings.shouldDeleteBrowsingDataOnQuit) {
                getString(R.string.delete_browsing_data_quit_on)
            } else {
                getString(R.string.delete_browsing_data_quit_off)
            }

        val tabSettingsPreference = requirePreference<Preference>(R.string.pref_key_tabs)
        tabSettingsPreference.summary = settings.getTabTimeoutString()

        val autofillPreference = requirePreference<Preference>(R.string.pref_key_credit_cards)
        autofillPreference.title =
            if (settings.addressFeature) {
                getString(R.string.preferences_autofill)
            } else {
                getString(R.string.preferences_credit_cards_2)
            }

        val openLinksInAppsSettingsPreference = requirePreference<Preference>(R.string.pref_key_open_links_in_apps)
        openLinksInAppsSettingsPreference.summary = settings.getOpenLinksInAppsString()

        applyTechnicalTermsTitles(settings)

        setupPreferences(settings)

    }

    /**
     * "Use technical terms" (Hidden settings, owner spec 2026-11-17): swap the listed advanced
     * rows to their internal codenames while the mode is on; restore friendly titles otherwise.
     */
    @VisibleForTesting
    internal fun applyTechnicalTermsTitles(settings: Settings) {
        requirePreference<Preference>(R.string.pref_key_https_only_settings).title =
            settings.technicalLabel(requireContext(), R.string.preferences_https_only_title, "https_only_settings")
        requirePreference<Preference>(R.string.pref_key_doh_settings).title =
            settings.technicalLabel(requireContext(), R.string.preference_doh_title, "doh_settings")
        requirePreference<Preference>(R.string.pref_key_home).title =
            settings.technicalLabel(requireContext(), R.string.preferences_home_2, "home")
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        // Hide the scrollbar so the animation looks smoother
        val recyclerView = requireView().findViewById<RecyclerView>(R.id.recycler_view)
        recyclerView.isVerticalScrollBarEnabled = false

        val directions: NavDirections? =
            when (preference.key) {
                // General preferences
                resources.getString(R.string.pref_key_search_settings) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToSearchEngineFragment()
                }

                resources.getString(R.string.pref_key_tabs) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToTabsSettingsFragment()
                }

                resources.getString(R.string.pref_key_home) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToHomeSettingsFragment()
                }

                resources.getString(R.string.pref_key_customize) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToCustomizationFragment()
                }

                resources.getString(R.string.pref_key_flex_change_workspaces) -> {
                    findNavController().navigate(R.id.flexChangeWorkspacesFragment)
                    return true
                }

                resources.getString(R.string.pref_key_canover_ai_page_assistant) -> {
                    if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
                        null
                    } else {
                        SettingsFragmentDirections.actionSettingsFragmentToAiPageAssistantSettingsFragment()
                    }
                }

                resources.getString(R.string.pref_key_passwords) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToSavedLoginsAuthFragment()
                }

                resources.getString(R.string.pref_key_email_masks) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToEmailMasksSettingsFragment()
                }

                resources.getString(R.string.pref_key_credit_cards) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToAutofillSettingFragment()
                }

                resources.getString(R.string.pref_key_accessibility) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToAccessibilityFragment()
                }

                resources.getString(R.string.pref_key_language) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToLocaleSettingsFragment()
                }

                resources.getString(R.string.pref_key_translation) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToTranslationsSettingsFragment()
                }

                // Privacy and security preferences
                resources.getString(R.string.pref_key_https_only_settings) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToHttpsOnlyFragment()
                }

                resources.getString(R.string.pref_key_tracking_protection_settings) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToTrackingProtectionFragment()
                }

                resources.getString(R.string.pref_key_doh_settings) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToDohSettingsFragment()
                }

                resources.getString(R.string.pref_key_site_permissions) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToSitePermissionsFragment()
                }

                resources.getString(R.string.pref_key_delete_browsing_data) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToDeleteBrowsingDataFragment()
                }

                resources.getString(R.string.pref_key_delete_browsing_data_on_quit_preference) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToDeleteBrowsingDataOnQuitFragment()
                }

                resources.getString(R.string.pref_key_notifications) -> {
                    context?.navigateToNotificationsSettings {}
                    null
                }

                resources.getString(R.string.pref_key_local_network_access) -> {
                    handleLocalNetworkPermissionClick()
                    null
                }

                // Advanced preferences
                resources.getString(R.string.pref_key_addons) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToAddonsFragment()
                }

                resources.getString(R.string.pref_key_link_sharing) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToLinkSharingFragment()
                }

                resources.getString(R.string.pref_key_open_links_in_apps) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToOpenLinksInAppsFragment()
                }

                resources.getString(R.string.pref_key_downloads) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToOpenDownloadsSettingsFragment()
                }

                // About preferences
                resources.getString(R.string.pref_key_about) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToAboutFragment()
                }

                resources.getString(R.string.pref_key_extra_settings) -> {
                    SettingsFragmentDirections.actionSettingsFragmentToExtraSettingsFragment()
                }

                else -> null
            }
        directions?.let { navigateFromSettings(directions) }
        return super.onPreferenceTreeClick(preference)
    }

    private fun setupPreferences(settings: Settings) {
        // The former debug rows (LeakCanary, remote debugging, Gecko logs, install local extension) moved into Hidden
        // settings; UPDATE-317/318.
        setLinkSharingPreference()
        setupHttpsOnlyPreferences(settings)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            setupLocalNetworkPreference(
                ContextCompat.checkSelfPermission(
                    requireContext(),
                    ACCESS_LOCAL_NETWORK,
                ) == PackageManager.PERMISSION_GRANTED
            )
        } else {
            requirePreference<Preference>(R.string.pref_key_local_network_access).isVisible = false
        }
        setupSearchPreference(components.core.store.state.search.selectedOrDefaultSearchEngine?.name)
        setupHomepagePreference(settings)
        setupTrackingProtectionPreference(settings)
        setupDnsOverHttpsPreference(settings)
        setupEmailMaskPreference(settings, requireComponents)
        setupAutofillPreferences(settings)
        setupHistoryPreferences(settings)
    }

    @VisibleForTesting
    internal fun setupHistoryPreferences(settings: Settings) {
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_save_browsing_history).apply {
            isChecked = settings.shouldSaveBrowsingHistory
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }

        val retentionPref = requirePreference<ListPreference>(R.string.pref_key_history_retention_days)
        val initialPeriod = HistoryRetentionPeriod.fromPrefValue(settings.historyRetentionDays)
        retentionPref.value = initialPeriod.prefValue
        updateHistoryRetentionSummary(retentionPref, initialPeriod.prefValue)
        retentionPref.onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, newValue ->
                val nextValue = newValue as? String ?: return@OnPreferenceChangeListener false
                val nextPeriod = HistoryRetentionPeriod.fromPrefValue(nextValue)
                val currentPeriod = HistoryRetentionPeriod.fromPrefValue(retentionPref.value)
                if (nextPeriod == currentPeriod) {
                    return@OnPreferenceChangeListener false
                }
                if (nextPeriod == HistoryRetentionPeriod.FOREVER) {
                    applyHistoryRetentionSelection(settings, retentionPref, nextPeriod, enforceNow = false)
                    return@OnPreferenceChangeListener true
                }
                val label = historyRetentionLabel(retentionPref, nextPeriod.prefValue)
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(getString(R.string.history_retention_confirm_title, label))
                    .setMessage(getString(R.string.history_retention_confirm_message, label))
                    .setPositiveButton(R.string.history_retention_confirm_action) { _, _ ->
                        applyHistoryRetentionSelection(settings, retentionPref, nextPeriod, enforceNow = true)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
                false
            }
    }

    private fun applyHistoryRetentionSelection(
        settings: Settings,
        preference: ListPreference,
        period: HistoryRetentionPeriod,
        enforceNow: Boolean,
    ) {
        settings.historyRetentionDays = period.prefValue
        preference.value = period.prefValue
        updateHistoryRetentionSummary(preference, period.prefValue)
        if (enforceNow) {
            lifecycleScope.launch(Dispatchers.IO) {
                CanoverHistoryRetention.enforce(
                    historyStorage = components.core.historyStorage,
                    metadataService = components.core.historyMetadataService,
                    period = period,
                )
            }
        }
    }

    private fun updateHistoryRetentionSummary(preference: ListPreference, value: String) {
        preference.summary = historyRetentionLabel(preference, value)
    }

    private fun historyRetentionLabel(preference: ListPreference, value: String): String {
        val index = preference.findIndexOfValue(value)
        return preference.entries?.getOrNull(index)?.toString()
            ?: getString(R.string.history_retention_forever)
    }

    private fun setupAutofillPreferences(settings: Settings) {
        if (settings.isAutofillSupported) {
            return
        }

        requirePreference<Preference>(R.string.pref_key_passwords).isVisible = false
        requirePreference<Preference>(R.string.pref_key_credit_cards).isVisible = false
    }

    private val setToDefaultPromptRequestLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            with(requireContext()) {
                maybeNavigateToSystemSetToDefaultAction(result.resultCode, components.settings, dateTimeProvider) {
                    navigateToDefaultBrowserAppsSettings(BuildManufacturerChecker())
                }
            }
        }

    /**
     * For >=Q -> Use new RoleManager API to show in-app browser switching dialog. For <Q && >=N -> Navigate user to
     * Android Default Apps Settings. For <N -> Open sumo page to show user how to change default app.
     */
    private fun getClickListenerForMakeDefaultBrowser(): Preference.OnPreferenceClickListener {
        return Preference.OnPreferenceClickListener {
            maybeRequestDefaultBrowserPrompt(
                WeakReference((requireActivity() as? HomeActivity)),
                setToDefaultPromptRequestLauncher,
            )
            true
        }
    }

    private fun navigateFromSettings(directions: NavDirections) {
        view?.findNavController()?.let { navController ->
            if (navController.currentDestination?.id == R.id.settingsFragment) {
                navController.navigate(directions)
            }
        }
    }

    // Extension function for hiding the scroll bar on initial loading. We must do this so the
    // animation to the next screen doesn't animate the initial scroll bar (it ignores
    // isVerticalScrollBarEnabled being set to false).
    private fun RecyclerView.hideInitialScrollBar(scope: CoroutineScope) {
        scope.launch {
            val originalSize = scrollBarSize
            scrollBarSize = 0
            delay(SCROLL_INDICATOR_DELAY)
            scrollBarSize = originalSize
        }
    }

    @VisibleForTesting
    internal fun setupNotificationPreference(areNotificationsEnabled: Boolean) {
        findPreference<Preference>(getPreferenceKey(R.string.pref_key_notifications))?.apply {
            summary =
                if (areNotificationsEnabled) {
                    getString(R.string.notifications_allowed_summary)
                } else {
                    getString(R.string.notifications_not_allowed_summary)
                }
        }
    }

    private fun handleLocalNetworkPermissionClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            val isGranted =
                ContextCompat.checkSelfPermission(
                    requireContext(),
                    ACCESS_LOCAL_NETWORK,
                ) == PackageManager.PERMISSION_GRANTED

            if (isGranted) {
                context?.navigateToAppDetailsSettings {}
            } else {
                val shouldShowRationale = shouldShowRequestPermissionRationale(ACCESS_LOCAL_NETWORK)
                if (shouldShowRationale || !localNetworkPermissionRequestAttempted) {
                    requestLocalNetworkPermissionLauncher.launch(ACCESS_LOCAL_NETWORK)
                } else {
                    context?.navigateToAppDetailsSettings {}
                }
            }
        } else {
            context?.navigateToAppDetailsSettings {}
        }
    }

    internal fun setupLocalNetworkPreference(isLocalNetworkAccessAllowed: Boolean) {
        with(requirePreference<Preference>(R.string.pref_key_local_network_access)) {
            summary =
                if (isLocalNetworkAccessAllowed) {
                    getString(R.string.local_network_access_allowed_summary)
                } else {
                    getString(R.string.local_network_access_not_allowed_summary)
                }
        }
    }

    @VisibleForTesting
    internal fun setupHomepagePreference(settings: Settings) {
        with(requirePreference<Preference>(R.string.pref_key_home)) {
            summary =
                when {
                    settings.alwaysOpenTheHomepageWhenOpeningTheApp ->
                        getString(R.string.opening_screen_homepage_summary)

                    settings.openHomepageAfterFourHoursOfInactivity ->
                        getString(R.string.opening_screen_after_four_hours_of_inactivity_summary)

                    settings.alwaysOpenTheLastTabWhenOpeningTheApp ->
                        getString(R.string.opening_screen_last_tab_summary)

                    else -> null
                }
        }
    }

    @VisibleForTesting
    internal fun setupSearchPreference(selectedOrDefaultSearchEngineName: String?) {
        with(requirePreference<Preference>(R.string.pref_key_search_settings)) {
            summary = selectedOrDefaultSearchEngineName
        }
    }

    @VisibleForTesting
    internal fun setupTrackingProtectionPreference(settings: Settings) {
        with(requirePreference<Preference>(R.string.pref_key_tracking_protection_settings)) {
            summary =
                when {
                    !settings.shouldUseTrackingProtection -> getString(R.string.tracking_protection_off)
                    settings.useStandardTrackingProtection -> getString(R.string.tracking_protection_standard)
                    settings.useStrictTrackingProtection -> getString(R.string.tracking_protection_strict)
                    settings.useCustomTrackingProtection -> getString(R.string.tracking_protection_custom)
                    else -> null
                }
        }
    }

    private fun setupDnsOverHttpsPreference(settings: Settings) {
        with(requirePreference<Preference>(R.string.pref_key_doh_settings)) {
            isVisible = settings.showDohEntryPoint
            summary =
                when (settings.getDohSettingsMode()) {
                    Engine.DohSettingsMode.DEFAULT -> getString(R.string.preference_doh_default_protection)
                    Engine.DohSettingsMode.OFF -> getString(R.string.preference_doh_off)
                    Engine.DohSettingsMode.INCREASED -> getString(R.string.preference_doh_increased_protection)
                    Engine.DohSettingsMode.MAX -> getString(R.string.preference_doh_max_protection)
                }
        }
    }

    @VisibleForTesting
    internal fun setupEmailMaskPreference(settings: Settings, components: Components) {
        findPreference<Preference>(getPreferenceKey(R.string.pref_key_email_masks))?.let {
            it.isVisible =
                settings.isEmailMaskFeatureEnabled &&
                    components.relayEligibilityStore.state.eligibilityState is Eligible
        }
    }

    @VisibleForTesting
    internal fun setLinkSharingPreference() {
        with(requirePreference<Preference>(R.string.pref_key_link_sharing)) {
            isVisible = FxNimbus.features.sentFromFirefox.value().enabled
        }
    }

    @VisibleForTesting
    internal fun setupHttpsOnlyPreferences(settings: Settings) {
        val httpsOnlyPreference = requirePreference<Preference>(R.string.pref_key_https_only_settings)
        httpsOnlyPreference.summary =
            when {
                !settings.shouldUseHttpsOnly -> getString(R.string.preferences_https_only_off)
                settings.shouldUseHttpsOnlyInAllTabs -> getString(R.string.preferences_https_only_on_all)
                settings.shouldUseHttpsOnlyInPrivateTabsOnly -> getString(R.string.preferences_https_only_on_private)
                else -> null
            }
    }

    companion object {
        private const val SCROLL_INDICATOR_DELAY = 10L
    }
}
