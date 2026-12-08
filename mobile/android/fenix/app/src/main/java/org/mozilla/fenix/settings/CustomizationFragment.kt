/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.res.Configuration
import android.os.Build
import android.os.Build.VERSION.SDK_INT
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.mozilla.fenix.FeatureFlags
import org.mozilla.fenix.R
import org.mozilla.fenix.components.toolbar.ToolbarPosition
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.isTallWindow
import org.mozilla.fenix.ext.isWideWindow
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.theme.FenixAccentColor
import org.mozilla.fenix.translations.TranslationsEnabledSettings
import org.mozilla.fenix.utils.Settings
import org.mozilla.fenix.utils.technicalLabel
import org.mozilla.fenix.utils.view.addToRadioGroup

/** Lets the user customize the UI. */
@Suppress("TooManyFunctions")
class CustomizationFragment : PreferenceFragmentCompat(), SystemInsetsPaddedFragment {

    private lateinit var radioLightTheme: RadioButtonPreference
    private lateinit var radioDarkTheme: RadioButtonPreference
    private lateinit var radioSepiaTheme: RadioButtonPreference
    private lateinit var radioSepiaDarkerTheme: RadioButtonPreference
    private lateinit var radioAquaTheme: RadioButtonPreference
    private lateinit var radioAquaDarkTheme: RadioButtonPreference
    private lateinit var radioMidnightTheme: RadioButtonPreference
    private lateinit var radioVelvetTheme: RadioButtonPreference
    private lateinit var radioAstroStardustTheme: RadioButtonPreference
    private lateinit var radioDarkestTheme: RadioButtonPreference
    private lateinit var radioMossTheme: RadioButtonPreference
    private lateinit var radioSilverPurpleTheme: RadioButtonPreference
    private lateinit var radioAutoBatteryTheme: RadioButtonPreference
    private lateinit var radioFollowDeviceTheme: RadioButtonPreference
    private lateinit var radioKustomThemes: RadioButtonPreference
    private lateinit var radioHomepageSearchMiddle: RadioButtonPreference
    private lateinit var radioHomepageSearchTop: RadioButtonPreference
    private val args by navArgs<CustomizationFragmentArgs>()

    // Cached reactive feature state used when (re)building preferences.
    // Defaults match the DataStore defaults (translations on)
    private var dynamicFeaturesStatus =
        DynamicFeaturesStatus(
            isTranslationsFeatureEnabled = true,
            isTranslationsFeatureSupported = false,
        )

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.customization_preferences, rootKey)

        setupPreferences(dynamicFeaturesStatus)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.CREATED) {
                val translationsDataStore = TranslationsEnabledSettings.dataStore(requireContext())
                val browserStore = requireComponents.core.store
                combine(
                        translationsDataStore.isEnabled,
                        browserStore.stateFlow,
                    ) { areTranslationsEnabled, browserState ->
                        DynamicFeaturesStatus(
                            isTranslationsFeatureEnabled = areTranslationsEnabled,
                            isTranslationsFeatureSupported = browserState.translationEngine.isEngineSupported ?: false,
                        )
                    }
                    .distinctUntilChanged()
                    .collect { status ->
                        setupPreferences(status)
                    }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        showToolbar(getString(R.string.preferences_customize))
        syncThemeSelectionWithKustom()
        applyTechnicalTermsTitles()
        args.preferenceToScrollTo?.let {
            scrollToPreferenceWithHighlight(it)
        }
    }

    private fun setupPreferences(status: DynamicFeaturesStatus) {
        dynamicFeaturesStatus = status

        setupAppIconCategory()
        bindFollowDeviceTheme()
        bindDarkTheme()
        bindSepiaTheme()
        bindSepiaDarkerTheme()
        bindAquaTheme()
        bindAquaDarkTheme()
        bindMidnightTheme()
        bindVelvetTheme()
        bindAstroStardustTheme()
        bindMossTheme()
        bindSilverPurpleTheme()
        bindDarkestTheme()
        bindLightTheme()
        bindAutoBatteryTheme()
        setupKustomThemesPreference()
        setupRadioGroups()
        syncThemeSelectionWithKustom()
        applyTechnicalTermsTitles()
        bindAccentColor()
        bindHomepageSearchPosition()
        setupToolbarCategory()
        updateHomepageSearchPositionVisibility()
        setupTabStripDisplayCategory()
        setupTabStripLocationCategory()
        setupToolbarLayout()
        setupMenuCategory()

        // if tab strip is enabled, swipe toolbar to switch tabs should not be enabled so the
        // preference is not shown
        val tabletAndTabStripEnabled = Settings(requireContext()).isTabStripEnabled
        setupGesturesCategory(
            isSwipeToolbarToSwitchTabsVisible = !tabletAndTabStripEnabled,
        )
    }

    /**
     * "Use technical terms" (Hidden settings, owner spec 2026-11-17): show each theme's internal
     * codename instead of its friendly label while the mode is on; restore friendly labels
     * otherwise. Codenames mirror the persisted theme keys.
     */
    private fun applyTechnicalTermsTitles() {
        val settings = requireComponents.settings
        val themeTitles = listOf(
            R.string.pref_key_light_theme to R.string.preference_light_theme to "light",
            R.string.pref_key_dark_theme to R.string.preference_dark_theme to "dark",
            R.string.pref_key_sepia_theme to R.string.preference_sepia_theme to "sepia",
            R.string.pref_key_sepia_darker_theme to R.string.preference_sepia_darker_theme to "sepia-darker",
            R.string.pref_key_aqua_theme to R.string.preference_aqua_theme to "aqua",
            R.string.pref_key_aqua_dark_theme to R.string.preference_aqua_dark_theme to "aqua-dark",
            R.string.pref_key_midnight_theme to R.string.preference_midnight_theme to "midnight",
            R.string.pref_key_velvet_theme to R.string.preference_velvet_theme to "velvet",
            R.string.pref_key_astro_stardust_theme to R.string.preference_astro_stardust_theme to "astro-stardust",
            R.string.pref_key_moss_theme to R.string.preference_moss_theme to "moss",
            R.string.pref_key_silver_purple_theme to R.string.preference_silver_purple_theme to "silvera",
            R.string.pref_key_oled_theme to R.string.preference_oled_theme to "oled",
            R.string.pref_key_auto_battery_theme to R.string.preference_auto_battery_theme to "auto_battery_theme",
            R.string.pref_key_follow_device_theme to R.string.preference_follow_device_theme to "follow_device_theme",
        )
        themeTitles.forEach { (keys, codename) ->
            val (keyRes, labelRes) = keys
            requirePreference<RadioButtonPreference>(keyRes).title =
                settings.technicalLabel(requireContext(), labelRes, codename)
        }
    }

    private fun setupRadioGroups() {
        addToRadioGroup(
            radioLightTheme,
            radioDarkTheme,
            radioSepiaTheme,
            radioSepiaDarkerTheme,
            radioAquaTheme,
            radioAquaDarkTheme,
            radioMidnightTheme,
            radioVelvetTheme,
            radioAstroStardustTheme,
            radioMossTheme,
            radioSilverPurpleTheme,
            radioDarkestTheme,
            if (SDK_INT >= Build.VERSION_CODES.P) {
                radioFollowDeviceTheme
            } else {
                radioAutoBatteryTheme
            },
        )
    }

    private fun setupAppIconCategory() {
        if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
            val category = findPreference<PreferenceCategory>(
                getString(R.string.pref_key_customization_category_app_icon),
            )
            findPreference<Preference>(
                getString(R.string.pref_key_app_icon),
            )?.isVisible = false
            category?.let {
                it.isVisible = false
                preferenceScreen.removePreference(it)
            }
        }
    }

    private fun presetThemeRadioButtons(): List<RadioButtonPreference> = listOf(
        radioLightTheme,
        radioDarkTheme,
        radioSepiaTheme,
        radioSepiaDarkerTheme,
        radioAquaTheme,
        radioAquaDarkTheme,
        radioMidnightTheme,
        radioVelvetTheme,
        radioAstroStardustTheme,
        radioMossTheme,
        radioSilverPurpleTheme,
        radioDarkestTheme,
        radioAutoBatteryTheme,
        radioFollowDeviceTheme,
    )

    private fun isKustomThemeActive(): Boolean =
        org.mozilla.fenix.flex.FlexEdition.isFlexEdition &&
            org.mozilla.fenix.flex.theme.FlexKustomThemeStore(requireContext()).getActiveTheme() != null

    private fun setupKustomThemesPreference() {
        radioKustomThemes = requirePreference(R.string.pref_key_flex_kustom_themes)
        if (!org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
            radioKustomThemes.isVisible = false
            return
        }
        radioKustomThemes.isVisible = true
        radioKustomThemes.shouldSummaryBeParsedAsHtmlContent = false
        radioKustomThemes.manageCheckedStateExternally = true
        radioKustomThemes.checkedStateOverride = { isKustomThemeActive() }
        radioKustomThemes.onClickListener {
            findNavController().navigate(R.id.flexKustomThemesFragment)
        }
    }

    private fun syncThemeSelectionWithKustom() {
        if (!::radioLightTheme.isInitialized || !::radioKustomThemes.isInitialized) return
        val activeKustom = if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
            org.mozilla.fenix.flex.theme.FlexKustomThemeStore(requireContext()).getActiveTheme()
        } else {
            null
        }
        val kustomActive = activeKustom != null
        presetThemeRadioButtons().forEach { radio ->
            radio.checkedStateOverride = { persisted ->
                if (isKustomThemeActive()) false else persisted
            }
            radio.refreshCheckedState()
        }
        if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
            radioKustomThemes.isVisible = true
            radioKustomThemes.summary = if (kustomActive) {
                "Active: ${activeKustom.name}"
            } else {
                "Create, apply, or delete Kustom themes"
            }
            radioKustomThemes.refreshCheckedState()
        } else {
            radioKustomThemes.isVisible = false
        }
    }

    private fun bindLightTheme() {
        radioLightTheme = requirePreference(R.string.pref_key_light_theme)
        radioLightTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_NO, force = true)
        }
    }

    private fun bindAutoBatteryTheme() {
        radioAutoBatteryTheme = requirePreference(R.string.pref_key_auto_battery_theme)
        radioAutoBatteryTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY, force = true)
        }
    }

    private fun bindDarkTheme() {
        radioDarkTheme = requirePreference(R.string.pref_key_dark_theme)
        radioDarkTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_YES, force = true)
        }
    }

    private fun bindSepiaTheme() {
        radioSepiaTheme = requirePreference(R.string.pref_key_sepia_theme)
        radioSepiaTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_NO, force = true)
        }
    }

    private fun bindSepiaDarkerTheme() {
        radioSepiaDarkerTheme = requirePreference(R.string.pref_key_sepia_darker_theme)
        radioSepiaDarkerTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_NO, force = true)
        }
    }

    private fun bindAquaTheme() {
        radioAquaTheme = requirePreference(R.string.pref_key_aqua_theme)
        radioAquaTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_NO, force = true)
        }
    }

    private fun bindAquaDarkTheme() {
        radioAquaDarkTheme = requirePreference(R.string.pref_key_aqua_dark_theme)
        radioAquaDarkTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_YES, force = true)
        }
    }

    private fun bindMidnightTheme() {
        radioMidnightTheme = requirePreference(R.string.pref_key_midnight_theme)
        radioMidnightTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_YES, force = true)
        }
    }

    private fun bindVelvetTheme() {
        radioVelvetTheme = requirePreference(R.string.pref_key_velvet_theme)
        if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition &&
            !org.mozilla.fenix.flex.data.FlexPreferences(requireContext()).bringBackVelvetTheme
        ) {
            radioVelvetTheme.isVisible = false
            return
        }
        radioVelvetTheme.onClickListener {
            requireComponents.settings.accentColorKey = FenixAccentColor.VELVET.key
            requirePreference<ListPreference>(R.string.pref_key_accent_color).apply {
                value = FenixAccentColor.VELVET.key
                summary = getString(FenixAccentColor.VELVET.labelRes)
            }
            setNewTheme(AppCompatDelegate.MODE_NIGHT_YES, force = true)
        }
    }

    private fun bindAstroStardustTheme() {
        radioAstroStardustTheme = requirePreference(R.string.pref_key_astro_stardust_theme)
        radioAstroStardustTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_NO, force = true)
        }
    }

    private fun bindMossTheme() {
        radioMossTheme = requirePreference(R.string.pref_key_moss_theme)
        radioMossTheme.onClickListener {
            requireComponents.settings.accentColorKey = FenixAccentColor.GREEN.key
            requirePreference<ListPreference>(R.string.pref_key_accent_color).apply {
                value = FenixAccentColor.GREEN.key
                summary = getString(FenixAccentColor.GREEN.labelRes)
            }
            setNewTheme(AppCompatDelegate.MODE_NIGHT_YES, force = true)
        }
    }

    private fun bindSilverPurpleTheme() {
        radioSilverPurpleTheme = requirePreference(R.string.pref_key_silver_purple_theme)
        radioSilverPurpleTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_NO, force = true)
        }
    }

    private fun bindDarkestTheme() {
        val settings = requireComponents.settings
        radioDarkestTheme = requirePreference(R.string.pref_key_oled_theme)
        radioDarkestTheme.isVisible = settings.enableOledTheme
        radioDarkestTheme.onClickListener {
            setNewTheme(AppCompatDelegate.MODE_NIGHT_YES, force = true)
        }
    }

    private fun bindFollowDeviceTheme() {
        radioFollowDeviceTheme = requirePreference(R.string.pref_key_follow_device_theme)
        if (SDK_INT >= Build.VERSION_CODES.P) {
            radioFollowDeviceTheme.onClickListener {
                setNewTheme(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, force = true)
            }
        }
    }

    private fun bindAccentColor() {
        val preference = requirePreference<ListPreference>(R.string.pref_key_accent_color)
        val settings = requireComponents.settings
        val currentAccent = settings.accentColor
        preference.value = currentAccent.key
        preference.summary = getString(currentAccent.labelRes)
        preference.setOnPreferenceChangeListener { _, newValue ->
            val key = newValue as String
            settings.accentColorKey = key
            preference.value = key
            preference.summary = getString(FenixAccentColor.fromKey(key).labelRes)
            val mode = when {
                settings.shouldFollowDeviceTheme -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                settings.shouldUseAutoBatteryTheme -> AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY
                settings.baseTheme.isDark -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_NO
            }
            val applyTheme = {
                setNewTheme(
                    mode = mode,
                    force = true,
                )
            }
            val currentView = view
            if (currentView != null) {
                currentView.post {
                    if (!isAdded) return@post
                    applyTheme()
                }
            } else {
                applyTheme()
            }
            true
        }
    }

    private fun setNewTheme(
        mode: Int,
        force: Boolean = false,
    ) {
        if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
            org.mozilla.fenix.flex.theme.FlexKustomThemeStore(requireContext()).activeThemeId = null
            syncThemeSelectionWithKustom()
        }
        val currentMode = AppCompatDelegate.getDefaultNightMode()
        if (!force && currentMode == mode) return
        val currentlyDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val targetDark =
            when (mode) {
                AppCompatDelegate.MODE_NIGHT_YES -> true
                AppCompatDelegate.MODE_NIGHT_NO -> false
                else ->
                    (requireContext().applicationContext.resources.configuration.uiMode and
                        Configuration.UI_MODE_NIGHT_MASK) ==
                        Configuration.UI_MODE_NIGHT_YES
            }
        if (currentMode != mode) {
            AppCompatDelegate.setDefaultNightMode(mode)
        }
        if (currentMode == mode || currentlyDark == targetDark) {
            // AppCompatDelegate only recreates the activity when the effective UI_MODE_NIGHT
            // changes; switching between Follow device theme and a same-polarity preset (e.g.
            // Velvet/Dark on a dark-mode device) needs an explicit recreate().
            activity?.recreate()
        }
        with(requireComponents.core) {
            engine.settings.preferredColorScheme = getPreferredColorScheme()
        }
        requireComponents.useCases.sessionUseCases.reload.invoke()
    }

    private fun setupToolbarCategory() {
        val topPreference = requirePreference<RadioButtonPreference>(R.string.pref_key_toolbar_top)
        val bottomPreference = requirePreference<RadioButtonPreference>(R.string.pref_key_toolbar_bottom)
        val settings = requireComponents.settings

        if (settings.isToolbarPositionLocked) {
            topPreference.isVisible = false
            bottomPreference.setCheckedWithoutClickListener(true)
            bottomPreference.isEnabled = false
            bottomPreference.summary = getString(R.string.canover_toolbar_locked_bottom_summary)
            return
        }

        topPreference.isVisible = true
        bottomPreference.isEnabled = true
        bottomPreference.summary = null

        topPreference.onClickListener {

            updateToolbarLayoutIcons()
            updateHomepageSearchPositionVisibility()
        }

        bottomPreference.onClickListener {

            updateToolbarLayoutIcons()
            updateHomepageSearchPositionVisibility()
        }

        val toolbarPosition = settings.toolbarPosition
        topPreference.setCheckedWithoutClickListener(toolbarPosition == ToolbarPosition.TOP)
        bottomPreference.setCheckedWithoutClickListener(toolbarPosition == ToolbarPosition.BOTTOM)

        addToRadioGroup(topPreference, bottomPreference)
    }

    private fun bindHomepageSearchPosition() {
        radioHomepageSearchMiddle = requirePreference(R.string.pref_key_enable_homepage_searchbar2)
        radioHomepageSearchTop = requirePreference(R.string.pref_key_homepage_search_location_top)

        val middleSearchEnabled = requireComponents.settings.enableHomepageSearchBar
        radioHomepageSearchMiddle.setCheckedWithoutClickListener(middleSearchEnabled)
        radioHomepageSearchTop.setCheckedWithoutClickListener(!middleSearchEnabled)

        addToRadioGroup(radioHomepageSearchMiddle, radioHomepageSearchTop)
    }

    private fun updateHomepageSearchPositionVisibility() {
        val settings = requireComponents.settings
        val isVisible = settings.enableHomepageCustomization && settings.toolbarPosition == ToolbarPosition.TOP

        requirePreference<Preference>(R.string.pref_key_homepage_search_location_header).isVisible = isVisible
        radioHomepageSearchMiddle.isVisible = isVisible
        radioHomepageSearchTop.isVisible = isVisible
    }

    private fun setupTabStripDisplayCategory() {
        val tabStripSwitch = requirePreference<SwitchPreferenceCompat>(R.string.pref_key_tab_strip_show)
        val context = requireContext()

        tabStripSwitch.isChecked = Settings(requireContext()).isTabStripEnabled

        tabStripSwitch.setOnPreferenceChangeListener { _, newValue ->
            val enabled = newValue as Boolean
            context.components.settings.isTabStripEnabled = enabled
            setupToolbarLayout()
            setupTabStripLocationCategory()
            setupGesturesCategory(isSwipeToolbarToSwitchTabsVisible = !enabled)
            true
        }
    }

    private fun setupTabStripLocationCategory() {
        val settings = requireComponents.settings
        val isTabStripEnabled = settings.isTabStripEnabled
        val isToolbarLocked = settings.isToolbarPositionLocked

        requirePreference<PreferenceCategory>(R.string.pref_key_tab_strip_location).isVisible = isTabStripEnabled
        if (!isTabStripEnabled) return

        val topPreference = requirePreference<RadioButtonPreference>(R.string.pref_key_tab_bar_top)
        val bottomPreference = requirePreference<RadioButtonPreference>(R.string.pref_key_tab_bar_bottom)

        if (isToolbarLocked) {
            bottomPreference.isVisible = false
            topPreference.isVisible = true
            topPreference.isEnabled = false
            topPreference.summary = getString(R.string.canover_tab_bar_locked_top_summary)
            topPreference.setCheckedWithoutClickListener(true)
            return
        }

        bottomPreference.isVisible = true
        topPreference.isEnabled = true
        topPreference.summary = null

        topPreference.onClickListener {
        }
        bottomPreference.onClickListener {
        }

        val tabStripPosition = settings.tabStripPosition
        topPreference.setCheckedWithoutClickListener(tabStripPosition == ToolbarPosition.TOP)
        bottomPreference.setCheckedWithoutClickListener(tabStripPosition == ToolbarPosition.BOTTOM)

        addToRadioGroup(topPreference, bottomPreference)
    }

    private fun setupToolbarLayout() {
        val isToolbarLocked = requireComponents.settings.isToolbarPositionLocked
        (requirePreference(R.string.pref_key_customization_category_toolbar_layout) as PreferenceCategory).apply {
            isVisible = !isToolbarLocked && isTallWindow() && !isWideWindow()
        }

        updateToolbarLayoutIcons()
    }

    private fun updateToolbarLayoutIcons() {
        (requirePreference(R.string.pref_key_toolbar_expanded) as ToggleRadioButtonPreference).apply {
            if (requireComponents.settings.shouldUseBottomToolbar) {
                updateIcon(R.drawable.ic_toolbar_bottom_expanded, R.drawable.ic_toolbar_bottom_simple)
            } else {
                updateIcon(R.drawable.ic_toolbar_top_expanded, R.drawable.ic_toolbar_top_simple)
            }
        }
    }

    private fun setupGesturesCategory(
        isSwipeToolbarToSwitchTabsVisible: Boolean,
    ) {
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_website_pull_to_refresh).apply {
            isVisible = FeatureFlags.PULL_TO_REFRESH_ENABLED
            isChecked = context.components.settings.isPullToRefreshEnabledInBrowser
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_dynamic_toolbar).apply {
            isChecked = context.components.settings.isDynamicToolbarEnabled
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_swipe_toolbar_switch_tabs).apply {
            isChecked = context.components.settings.isSwipeToolbarToSwitchTabsEnabled
            isVisible = isSwipeToolbarToSwitchTabsVisible
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }
        requirePreference<SwitchPreferenceCompat>(R.string.pref_key_swipe_toolbar_show_tabs).apply {
            isChecked = context.components.settings.isSwipeToolbarToShowTabsEnabled
            onPreferenceChangeListener = SharedPreferenceUpdater()
        }
    }

    private fun setupMenuCategory() {
        val isEnabled = requireComponents.settings.isMenuCustomizationScreenEnabled
        requirePreference<PreferenceCategory>(R.string.pref_key_customization_category_menu).isVisible = isEnabled
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        when (preference.key) {
            resources.getString(R.string.pref_key_website_pull_to_refresh) -> {
            }
            resources.getString(R.string.pref_key_dynamic_toolbar) -> {
            }
            resources.getString(R.string.pref_key_customize_menu) -> {
                nav(
                    id = R.id.customizationFragment,
                    directions = CustomizationFragmentDirections.actionCustomizationFragmentToCustomizeMenuFragment(),
                )
            }
            resources.getString(R.string.pref_key_flex_kustom_themes) -> {
                findNavController().navigate(R.id.flexKustomThemesFragment)
                return true
            }
        }
        return super.onPreferenceTreeClick(preference)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        setupToolbarLayout()
    }

    companion object {
        // Used to send telemetry data about toolbar position changes
        enum class Position {
            TOP,
            BOTTOM,
        }
    }

    private data class DynamicFeaturesStatus(
        val isTranslationsFeatureEnabled: Boolean,
        val isTranslationsFeatureSupported: Boolean,
    )
}
