/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.onboarding

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.toMutableStateList
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.launch
import mozilla.components.browser.state.action.WebExtensionAction
import mozilla.components.browser.state.state.extension.WebExtensionPromptRequest
import mozilla.components.concept.engine.webextension.InstallationMethod
import mozilla.components.service.nimbus.evalJexlSafe
import mozilla.components.service.nimbus.messaging.use
import mozilla.components.support.base.feature.ViewBoundFeatureWrapper
import mozilla.components.support.base.log.logger.Logger
import mozilla.components.support.utils.Browsers
import org.mozilla.fenix.R
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.appstate.SupportedMenuNotifications
import org.mozilla.fenix.components.metrics.InstallReferrerHandlingService
import org.mozilla.fenix.components.metrics.RtamoAttributionHandler
import org.mozilla.fenix.components.metrics.installSourcePackage
import org.mozilla.fenix.ext.alreadyOnDestination
import org.mozilla.fenix.ext.application
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.hideToolbar
import org.mozilla.fenix.ext.isLargeScreenSize
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.openSetDefaultBrowserOption
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.nimbus.FxNimbus
import org.mozilla.fenix.onboarding.view.ManagePrivacyPreferencesDialogFragment
import org.mozilla.fenix.onboarding.view.OnboardingPageUiData
import org.mozilla.fenix.onboarding.view.OnboardingScreen
import org.mozilla.fenix.onboarding.view.sequencePosition
import org.mozilla.fenix.onboarding.view.telemetrySequenceId
import org.mozilla.fenix.onboarding.view.toPageUiData
import org.mozilla.fenix.settings.SupportUtils
import org.mozilla.fenix.theme.FirefoxTheme

/** Fragment displaying the onboarding flow. */
class OnboardingFragment : Fragment() {
    private val logger = Logger("OnboardingFragment")

    private val addMarketingFeature = ViewBoundFeatureWrapper<OnboardingPageAdditionSupport>()

    private val rtamoAttributionHandler by lazy {
        RtamoAttributionHandler(
            requireContext(),
            requireComponents.settings,
            requireComponents.addonsProvider,
            requireComponents.applicationScope,
        )
    }

    private val termsOfServiceEventHandler by lazy {
        DefaultOnboardingTermsOfServiceEventHandler(
            telemetryRecorder = telemetryRecorder,
            openLink = this::launchSandboxCustomTab,
            showManagePrivacyPreferencesDialog = this::showPrivacyPreferencesDialog,
            settings = requireComponents.settings,
            startGlean = ::startGlean,
        )
    }

    private val allOnboardingPages by lazy {
        pagesToDisplay(showDefaultBrowserPage = displayDefaultBrowserPage(requireContext())).filter { it.type != OnboardingPageUiData.Type.MARKETING_DATA }
    }

    private val marketingPage by lazy {
        allOnboardingPages.find { it.type == OnboardingPageUiData.Type.MARKETING_DATA }
    }

    private val pagesToDisplay by lazy {
        allOnboardingPages
            .filter { page ->
                when (page.type) {
                    OnboardingPageUiData.Type.MARKETING_DATA,
                    OnboardingPageUiData.Type.DEFAULT_BROWSER -> true

                    else -> true
                }
            }
            .distinctBy { it.type }
            .toMutableStateList()
    }

    // Canover: never surface the "set as default browser" onboarding card.
    // On devices like the Huawei MatePad the system path Flex would use to
    // become the default browser is not reliable, so showing the card and
    // prompting creates a popup that cannot be satisfied. Force the card off.
    private fun displayDefaultBrowserPage(context: Context): Boolean = false

    private val telemetryRecorder by lazy {
        OnboardingTelemetryRecorder(
            onboardingReason =
                if (requireComponents.settings.enablePersistentOnboarding) {
                    OnboardingReason.EXISTING_USER
                } else {
                    OnboardingReason.NEW_USER
                },
            installSource =
                installSourcePackage(
                    packageManager = requireContext().application.packageManager,
                    packageName = requireContext().application.packageName,
                ),
        )
    }

    @SuppressLint("SourceLockedOrientationActivity")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (pagesToDisplay.isEmpty()) {
            // do not continue if there's no onboarding pages to display
            onFinish(null)
        }

        if (!isLargeScreenSize()) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        telemetryRecorder.onOnboardingStarted()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ) = content {
        FirefoxTheme {
            ScreenContent()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        hideToolbar()
    }

    @SuppressLint("SourceLockedOrientationActivity")
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!isLargeScreenSize()) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isLargeScreenSize()) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    @Composable
    @Suppress("LongMethod")
    private fun ScreenContent() {
        OnboardingScreen(
            pagesToDisplay = pagesToDisplay,
            initialPageIndex = requireComponents.settings.onboardingCurrentPageIndex,
            onMakeFirefoxDefaultClick = {
                // Card is normally not shown, but keep the callback present for any
                // path that still emits the default browser page.
                promptToSetAsDefaultBrowser()
            },
            onSkipDefaultClick = {
                telemetryRecorder.onSkipSetToDefaultClick(
                    pagesToDisplay.telemetrySequenceId(),
                    pagesToDisplay.sequencePosition(OnboardingPageUiData.Type.DEFAULT_BROWSER),
                )
                // Canover does not surface the default browser card, but keep the
                // cold-start throttle reset so the prompt path stays suppressed.
                requireComponents.settings.coldStartsBetweenSetAsDefaultPrompts = 0
            },
            onFinish = {
                onFinish(it)
            },
            onImpression = {
                telemetryRecorder.onImpression(
                    sequenceId = pagesToDisplay.telemetrySequenceId(),
                    pageType = it.type,
                    sequencePosition = pagesToDisplay.sequencePosition(it.type),
                )
            },
            termsOfServiceEventHandler = termsOfServiceEventHandler,
            onMarketingDataLearnMoreClick = {
                telemetryRecorder.onMarketingDataLearnMoreClick()

                val url =
                    SupportUtils.getSumoURLForTopic(
                        requireContext(),
                        SupportUtils.SumoTopic.MARKETING_DATA,
                    )
                launchSandboxCustomTab(url)
            },
            onMarketingOptInToggle = { optIn ->
                telemetryRecorder.onMarketingDataOptInToggled(optIn)
            },
            onMarketingDataContinueClick = { allowMarketingDataCollection ->
                with(requireComponents.settings) {
                    isMarketingTelemetryEnabled = allowMarketingDataCollection
                    hasMadeMarketingTelemetrySelection = true
                }
                telemetryRecorder.onMarketingDataContinueClicked(allowMarketingDataCollection)
            },
            onMarketingDataSkipClick = {
                telemetryRecorder.onMarketingDataSkipClicked()
            },
            currentIndex = { index ->
                requireComponents.settings.onboardingCurrentPageIndex = index
            },
            onNavigateToNextPage = {
                telemetryRecorder.onNavigatedToNextPage()
            },
        )
    }

    private fun startGlean() = Unit

    private fun onFinish(onboardingPageUiData: OnboardingPageUiData?) {
        // onboarding page UI data can be null if there was no pages to display
        if (onboardingPageUiData != null) {
            val sequenceId = pagesToDisplay.telemetrySequenceId()
            val sequencePosition = pagesToDisplay.sequencePosition(onboardingPageUiData.type)

            telemetryRecorder.onOnboardingComplete(
                sequenceId = sequenceId,
                sequencePosition = sequencePosition,
            )
        }

        val navController = findNavController()
        if (org.mozilla.fenix.flex.FlexEdition.isWorkspacesEnabled &&
            !navController.alreadyOnDestination(R.id.flexWorkspaceFragment)
        ) {
            val navOptions = androidx.navigation.NavOptions.Builder()
                .setPopUpTo(R.id.onboardingFragment, true)
                .setLaunchSingleTop(true)
                .build()
            navController.navigate(R.id.flexWorkspaceFragment, null, navOptions)
        } else {
            navController.nav(
                id = R.id.onboardingFragment,
                directions = OnboardingFragmentDirections.actionHome(),
            )
        }

        // finish() synchronously notifies the onboarding completed listener in HomeActivity, which replays the launch
        // intent and may navigate to the browser. Navigating home first keeps home on the back stack beneath it.
        requireComponents.fenixOnboarding.finish()

        val settings = requireComponents.settings
        settings.recordOnboardingCompleted()
        settings.onboardingCurrentPageIndex = 0

        // Canover: after onboarding completes we suppress any later "set as default browser"
        // prompt on devices where the prompt cannot be honored (e.g. the MatePad path). The
        // shared pref keeps the field for test compatibility; the live value is forced to 0 so
        // the prompt path is never re-enabled.
        settings.resetColdStartsBetweenSetAsDefaultPromptsToSuppressed()

        val downloadUrl = settings.rtamoAddonDownloadUrl
        if (downloadUrl.isNotBlank()) {
            requireComponents.core.store.dispatch(
                WebExtensionAction.UpdatePromptRequestWebExtensionAction(
                    WebExtensionPromptRequest.InstallationRequested(
                        url = downloadUrl,
                        name = settings.rtamoAddonName,
                        iconUrl = settings.rtamoAddonImageUrl,
                        installationMethod = InstallationMethod.RTAMO,
                    )
                )
            )
        }
        settings.rtamoAddonDownloadUrl = ""
        settings.rtamoAddonName = ""
        settings.rtamoAddonImageUrl = ""

        maybeAddMenuNotification()
    }

    private fun isNotDefaultBrowser(context: Context) = !Browsers.isDefaultBrowser(context)

    private fun pagesToDisplay(showDefaultBrowserPage: Boolean): List<OnboardingPageUiData> {
        val jexlConditions = FxNimbus.features.junoOnboarding.value().conditions
        val jexlHelper = requireContext().components.nimbus.createJexlHelper()

        return jexlHelper.use {
            FxNimbus.features.junoOnboarding.value().cards.values.toPageUiData(
                showDefaultBrowserPage,
                jexlConditions,
            ) { condition ->
                // Canover disables the Nimbus SDK, so the JEXL helper always returns false.
                // Fall back to the literal condition values shipped with the app.
                when (condition.trim()) {
                    "true" -> true
                    "false" -> false
                    else -> jexlHelper.evalJexlSafe(condition)
                }
            }
        }
    }

        // Canover does not prompt to set Firefox as the default browser; the card
    // itself is also disabled via displayDefaultBrowserPage(). Keep this stub
    // for callers compiled against it and clear the cold-start throttle.
    private fun promptToSetAsDefaultBrowser() {
        // Canover intentionally never launches the system "set as default browser" prompt.
        // The card is disabled via displayDefaultBrowserPage(), and on MatePad there is no
        // reliable device path to make Flex the default browser, so launching the intent would
        // surface a resolver dialog that cannot be satisfied.
        requireComponents.settings.coldStartsBetweenSetAsDefaultPrompts = 0
    }

    private fun promptToSetAsDefaultBrowserTelemetry(
        sequenceId: String,
        sequencePosition: Int
    ) {
        telemetryRecorder.onSetToDefaultClick(
            sequenceId = sequenceId,
            sequencePosition = sequencePosition.toString(),
        )
    }

    private fun launchSandboxCustomTab(url: String) = SupportUtils.launchSandboxCustomTab(requireContext(), url)

    private fun showPrivacyPreferencesDialog() {
        ManagePrivacyPreferencesDialogFragment().show(parentFragmentManager, ManagePrivacyPreferencesDialogFragment.TAG)
    }

    private fun maybeAddMenuNotification() {
        with(requireContext()) {
            if (shouldAddMenuNotification()) {
                requireComponents.appStore.dispatch(
                    AppAction.MenuNotification.AddMenuNotification(SupportedMenuNotifications.NotDefaultBrowser)
                )
            }
        }
    }

    private fun shouldAddMenuNotification() =
        with(requireComponents) { !settings.isDefaultBrowser && settings.shouldShowMenuBanner }
}
