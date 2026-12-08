/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.about

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.VisibleForTesting
import androidx.appcompat.widget.Toolbar
import androidx.core.content.pm.PackageInfoCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DividerItemDecoration
import mozilla.components.support.utils.ext.packageManagerCompatHelper
import org.mozilla.fenix.BuildConfig
import org.mozilla.fenix.R
import org.mozilla.fenix.databinding.FragmentAboutBinding
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.openToBrowser
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.settings.about.AboutItemType.LICENSING_INFO
import org.mozilla.fenix.settings.about.AboutItemType.PRIVACY_NOTICE
import org.mozilla.fenix.settings.about.AboutItemType.RIGHTS
import org.mozilla.fenix.settings.about.AboutItemType.SUPPORT
import org.mozilla.fenix.settings.about.AboutItemType.WHATS_NEW
import org.mozilla.fenix.utils.Settings
import org.mozilla.fenix.whatsnew.WhatsNew
import org.mozilla.geckoview.BuildConfig as GeckoViewBuildConfig

/** Displays the logo and information about the app, including library versions. */
class AboutFragment(private val toastHandler: ToastHandler = DefaultToastHandler()) :
    Fragment(), AboutPageListener, SystemInsetsPaddedFragment {

    private lateinit var appName: String
    private var aboutPageAdapter: AboutPageAdapter? = null
    private var _binding: FragmentAboutBinding? = null
    private var secretDebugMenuTrigger: SecretDebugMenuTrigger? = null
    private var toolbarTitleView: TextView? = null
    private var toolbarTitleClicks = 0

    private val binding
        get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAboutBinding.inflate(inflater, container, false)
        appName = getString(R.string.app_name)

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (aboutPageAdapter == null) {
            aboutPageAdapter = AboutPageAdapter(this)
        }

        binding.aboutList.run {
            adapter = aboutPageAdapter
            addItemDecoration(
                DividerItemDecoration(
                    context,
                    DividerItemDecoration.VERTICAL,
                )
            )
        }

        setupDebugMenu(binding.wordmark, view.context.components.settings, viewLifecycleOwner.lifecycle)

        populateAboutHeader()
        aboutPageAdapter?.submitList(populateAboutList())
    }

    override fun onResume() {
        super.onResume()
        val aboutTitle = getString(R.string.preferences_about, appName)
        showToolbar(aboutTitle)
        attachToolbarTitleTrigger(
            toolbar = activity?.findViewById<Toolbar>(R.id.navigationToolbar),
            title = aboutTitle,
            settings = requireComponents.settings,
        )
        // Rebuild the list so the Hidden settings entry at the bottom appears or disappears
        // immediately after "Show hidden settings" was toggled inside the Hidden settings screen.
        aboutPageAdapter?.submitList(populateAboutList())
    }

    override fun onPause() {
        clearToolbarTitleTrigger()
        super.onPause()
    }

    override fun onDestroyView() {
        clearToolbarTitleTrigger()
        secretDebugMenuTrigger?.let { trigger ->
            viewLifecycleOwner.lifecycle.removeObserver(trigger)
        }
        secretDebugMenuTrigger = null

        binding.aboutList.adapter = null
        aboutPageAdapter = null
        _binding = null
        super.onDestroyView()
    }

    /**
     * Sets up the secret debug menu trigger.
     *
     * This function configures a hidden settings menu that can be activated by three clicks on the wordmark. It uses a
     * [SecretDebugMenuTrigger] to handle the click detection and menu activation.
     *
     * The [SecretDebugMenuTrigger] also observes the provided [Lifecycle] to properly handle lifecycle events.
     *
     * @param view The [View] that will trigger the debug menu when clicked.
     * @param settings The [Settings] object used to determine if the secret debug menu should be enabled this session.
     *   If `showSecretDebugMenuThisSession` is true, the debug menu trigger will be disabled.
     * @param lifecycle The [Lifecycle] of the component to which this debug menu is attached. This is used to add the
     *   [SecretDebugMenuTrigger] as an observer, allowing it to react to lifecycle events.
     * @see SecretDebugMenuTrigger
     * @see Settings
     * @see Lifecycle
     */
    @VisibleForTesting
    internal fun setupDebugMenu(view: View, settings: Settings, lifecycle: Lifecycle) {
        val trigger =
            SecretDebugMenuTrigger(
                onLogoClicked = { clicksLeft -> onLogoClicked(view.context, clicksLeft) },
                onDebugMenuActivated = { onDebugMenuActivated(view.context, settings) },
            )
        secretDebugMenuTrigger = trigger

        if (!settings.showSecretDebugMenuThisSession) {
            view.setOnClickListener {
                trigger.onClick()
            }
        }

        lifecycle.addObserver(trigger)
    }

    /**
     * Attaches the triple-tap Hidden settings trigger to the matching toolbar title [TextView]
     * so users can unlock/open Hidden settings by triple-tapping the "About Canover" title.
     */
    @VisibleForTesting
    internal fun attachToolbarTitleTrigger(toolbar: ViewGroup?, title: String, settings: Settings) {
        clearToolbarTitleTrigger()
        val titleView = findToolbarTitleView(toolbar, title) ?: return
        toolbarTitleView = titleView
        toolbarTitleClicks = 0
        titleView.setOnClickListener {
            if (!settings.showSecretDebugMenuThisSession) {
                toolbarTitleClicks++
                when (toolbarTitleClicks) {
                    2 -> onLogoClicked(titleView.context, 1)
                    SecretDebugMenuTrigger.SECRET_DEBUG_MENU_CLICKS -> {
                        toolbarTitleClicks = 0
                        onDebugMenuActivated(titleView.context, settings)
                    }
                }
            } else {
                toolbarTitleClicks++
                if (toolbarTitleClicks >= SecretDebugMenuTrigger.SECRET_DEBUG_MENU_CLICKS) {
                    toolbarTitleClicks = 0
                    if (view != null) {
                        findNavController().navigate(R.id.action_aboutFragment_to_secretSettingsPreference)
                    }
                }
            }
        }
    }

    /** Clears any click listener attached to the activity's shared toolbar title view. */
    @VisibleForTesting
    internal fun clearToolbarTitleTrigger() {
        toolbarTitleView?.setOnClickListener(null)
        toolbarTitleView?.isClickable = false
        toolbarTitleView = null
        toolbarTitleClicks = 0
    }

    private fun findToolbarTitleView(toolbar: ViewGroup?, title: String): TextView? {
        if (toolbar == null) return null
        for (index in 0 until toolbar.childCount) {
            when (val child = toolbar.getChildAt(index)) {
                is TextView -> if (child.text?.toString() == title) return child
                is ViewGroup -> findToolbarTitleView(child, title)?.let { return it }
            }
        }
        return null
    }

    /** Handles a click on the application logo, which is used as part of the debug menu activation process. */
    @VisibleForTesting
    internal fun onLogoClicked(context: Context, clicksLeft: Int) {
        toastHandler.showToast(
            context,
            context.getString(R.string.about_debug_menu_toast_progress, clicksLeft),
            Toast.LENGTH_SHORT,
        )
    }

    /** Handles the activation of the hidden settings menu. */
    @VisibleForTesting
    internal fun onDebugMenuActivated(context: Context, settings: Settings) {
        settings.showSecretDebugMenuThisSession = true
        toastHandler.showToast(
            context,
            context.getString(R.string.about_debug_menu_toast_done),
            Toast.LENGTH_LONG,
        )
        // Owner decision (UPDATE-317/318): unlocking Hidden settings also opens the screen
        // directly. The view guard keeps direct unit-test invocation (no view) safe.
        if (view != null) {
            findNavController().navigate(R.id.action_aboutFragment_to_secretSettingsPreference)
        }
    }

    private fun populateAboutHeader() {
        val aboutText =
            try {
                val packageInfo =
                    requireContext()
                        .packageManagerCompatHelper
                        .getPackageInfoCompat(
                            requireContext().packageName,
                            0,
                        )
                val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo).toString()
                val maybeFenixVcsHash = if (BuildConfig.VCS_HASH.isNotBlank()) ", ${BuildConfig.VCS_HASH}" else ""
                val maybeGecko = getString(R.string.gecko_view_abbreviation)
                val geckoVersion = GeckoViewBuildConfig.MOZ_APP_VERSION + "-" + GeckoViewBuildConfig.MOZ_APP_BUILDID
                val appServicesAbbreviation = getString(R.string.app_services_abbreviation)
                val appServicesVersion = mozilla.components.Build.APPLICATION_SERVICES_VERSION
                val operatingSystemAbbrevation = "OS"
                val operatingSystemVersion = "Android ${Build.VERSION.RELEASE}"

                String.format(
                    "%s (Build #%s)%s\n%s: %s\n%s: %s\n%s: %s",
                    packageInfo.versionName,
                    versionCode,
                    maybeFenixVcsHash,
                    maybeGecko,
                    geckoVersion,
                    appServicesAbbreviation,
                    appServicesVersion,
                    operatingSystemAbbrevation,
                    operatingSystemVersion,
                )
            } catch (e: PackageManager.NameNotFoundException) {
                ""
            }

        val content = getString(R.string.about_content, appName)
        val buildDate = BuildConfig.BUILD_DATE

        binding.aboutText.text = aboutText
        binding.aboutContent.text = content
        binding.buildDate.text = buildDate
    }

    private fun populateAboutList(): List<AboutPageItem> {
        val baseList =
            listOf(
                AboutPageItem(
                    AboutItem.Crashes,
                    getString(R.string.about_crashes),
                ),
                AboutPageItem(
                    AboutItem.ExternalLink(LICENSING_INFO, ABOUT_LICENSE_URL),
                    getString(R.string.about_licensing_information),
                ),
                AboutPageItem(
                    AboutItem.Libraries,
                    getString(R.string.about_other_open_source_libraries),
                ),
            )

        // Owner decision (UPDATE-317/318 + 2026-11-17): the Hidden settings entry sits at the
        // bottom of About by default ("Show hidden settings" defaults on); the toggle can hide it,
        // and it always shows for this session once unlocked.
        val settings = requireComponents.settings
        return if (settings.isDebugMenuPersistentlyRevealed || settings.showSecretDebugMenuThisSession) {
            baseList + AboutPageItem(
                AboutItem.HiddenSettings,
                getString(R.string.about_hidden_settings),
            )
        } else {
            baseList
        }
    }

    private fun openLinkInNormalTab(url: String) {
        findNavController().openToBrowser()
        requireComponents.useCases.fenixBrowserUseCases.loadUrlOrSearch(
            searchTermOrURL = url,
            newTab = true,
        )
    }

    private fun openLibrariesPage() {
        val navController = findNavController()
        navController.navigate(R.id.action_aboutFragment_to_aboutLibrariesFragment)
    }

    override fun onAboutItemClicked(item: AboutItem) {
        when (item) {
            is AboutItem.ExternalLink -> {
                when (item.type) {
                    WHATS_NEW -> {
                        WhatsNew.userViewedWhatsNew(requireContext())
                    }
                    SUPPORT,
                    PRIVACY_NOTICE,
                    LICENSING_INFO,
                    RIGHTS -> {} // no telemetry needed
                }

                openLinkInNormalTab(item.url)
            }
            is AboutItem.Libraries -> {
                openLibrariesPage()
            }
            is AboutItem.Crashes -> {
                val navController = findNavController()
                navController.navigate(R.id.action_aboutFragment_to_crashListFragment)
            }
            is AboutItem.HiddenSettings -> {
                findNavController().navigate(R.id.action_aboutFragment_to_secretSettingsPreference)
            }
        }
    }

    companion object {
        private const val ABOUT_LICENSE_URL = "about:license"
    }

    /** Helper functions for handling Toast messages. */
    interface ToastHandler {
        /**
         * Displays a Toast message to the user.
         *
         * @param context The application context.
         * @param message The message to be displayed in the Toast.
         * @param duration The duration of the Toast. Can be either [Toast.LENGTH_SHORT] or [Toast.LENGTH_LONG].
         * @see Toast
         */
        fun showToast(context: Context, message: String, duration: Int)
    }

    /** Default implementation of the [ToastHandler] interface. */
    class DefaultToastHandler : ToastHandler {
        private var currentToast: Toast? = null

        /**
         * Displays a Toast message to the user, while ensuring that only one Toast is shown at a time.
         *
         * @param context The application context used to create the Toast.
         * @param message The message to be displayed in the Toast.
         * @param duration The duration for which the Toast should be displayed.
         */
        override fun showToast(context: Context, message: String, duration: Int) {
            // Because the user will mostly likely tap the logo in rapid succession,
            // we ensure only 1 toast is shown at any given time.
            cancelCurrentToast()
            val toast = Toast.makeText(context, message, duration)
            currentToast = toast
            toast.show()
        }

        /** Cancels the currently shown Toast, if any. */
        fun cancelCurrentToast() {
            currentToast?.cancel()
            currentToast = null
        }
    }
}
