/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.customtabs

import android.content.Context
import android.view.View
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.navArgs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mozilla.components.browser.state.selector.findCustomTab
import mozilla.components.browser.state.state.CustomTabSessionState
import mozilla.components.browser.state.state.ExternalAppType
import mozilla.components.browser.state.state.SessionState
import mozilla.components.concept.engine.permission.SitePermissions
import mozilla.components.feature.contextmenu.ContextMenuCandidate
import mozilla.components.feature.customtabs.CustomTabWindowFeature
import mozilla.components.feature.pwa.feature.ManifestUpdateFeature
import mozilla.components.feature.pwa.feature.WebAppActivityFeature
import mozilla.components.feature.pwa.feature.WebAppContentFeature
import mozilla.components.feature.pwa.feature.WebAppHideToolbarFeature
import mozilla.components.feature.pwa.feature.WebAppSiteControlsFeature
import mozilla.components.support.base.feature.ViewBoundFeatureWrapper
import mozilla.components.support.ktx.android.arch.lifecycle.addObservers
import mozilla.components.support.ktx.kotlin.isContentUrl
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.BaseBrowserFragment
import org.mozilla.fenix.browser.ContextMenuSnackbarDelegate
import org.mozilla.fenix.browser.CustomTabColorsBinding
import org.mozilla.fenix.browser.CustomTabContextMenuCandidate
import org.mozilla.fenix.customtabs.ext.updateCustomTabsColors
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.runIfFragmentIsAttached

/** Fragment used for browsing the web within external apps. */
class ExternalAppBrowserFragment : BaseBrowserFragment(), SystemInsetsPaddedFragment {

    private val args by navArgs<ExternalAppBrowserFragmentArgs>()

    override val isSandboxCustomTab: Boolean
        get() = args.isSandboxCustomTab

    private val customTabColorsBinding = ViewBoundFeatureWrapper<CustomTabColorsBinding>()
    private val windowFeature = ViewBoundFeatureWrapper<CustomTabWindowFeature>()
    private var lockedPwaTopBar: androidx.compose.ui.platform.ComposeView? = null
    private val isPwaOrTwaModeState = mutableStateOf(false)

    override val allowDesktopControlsInAnyMode: Boolean
        get() = isPwaOrTwaModeState.value

    override val consumeBackAtRootWithoutClosing: Boolean
        get() = isPwaOrTwaModeState.value

    @Suppress("LongMethod")
    override fun initializeUI(view: View, tab: SessionState) {
        super.initializeUI(view, tab)

        val customTabSessionId = customTabSessionId ?: return
        val activity = requireActivity()
        val components = activity.components

        val manifest =
            args.webAppManifestUrl
                ?.ifEmpty { null }
                ?.let { url ->
                    requireComponents.core.webAppManifestStorage.getManifestCache(url)
                }

        val browserStore = requireComponents.core.store
        if (browserStore.state.findCustomTab(customTabSessionId)?.content?.private == false) {
            val settings = requireComponents.settings
            browserScreenStore.updateCustomTabsColors(
                context = requireContext(),
                customTab = (tab as? CustomTabSessionState),
                deviceUIMode = requireContext().resources.configuration.uiMode,
                shouldFollowDeviceTheme = settings.shouldFollowDeviceTheme,
                shouldUseLightTheme = !settings.baseTheme.isDark,
            )

            customTabColorsBinding.set(
                feature =
                    CustomTabColorsBinding(
                        browserScreenStore = browserScreenStore,
                        window = requireActivity().window,
                    ),
                owner = this,
                view = view,
            )
        }

        windowFeature.set(
            feature = CustomTabWindowFeature(activity, components.core.store, customTabSessionId),
            owner = this,
            view = view,
        )

        val customTabSession = (tab as? CustomTabSessionState)
        val isPwaTabOrTwaTab =
            customTabSession?.config?.externalAppType == ExternalAppType.PROGRESSIVE_WEB_APP ||
                customTabSession?.config?.externalAppType == ExternalAppType.TRUSTED_WEB_ACTIVITY
        isPwaOrTwaModeState.value = isPwaTabOrTwaTab

        // Only set hideToolbarFeature if isPwaTabOrTwaTab
        if (isPwaTabOrTwaTab) {
            hideToolbarFeature.set(
                feature =
                    WebAppHideToolbarFeature(
                        store = requireComponents.core.store,
                        customTabsStore = requireComponents.core.customTabsStore,
                        tabId = customTabSessionId,
                        manifest = manifest,
                        scope = viewLifecycleOwner.lifecycleScope,
                    ) { _ ->
                        // Installed Web Apps are softlocked to the permanently locked FlexWebAppTopBar
                        // (no Exit button, no default Custom Tab toolbar with X close).
                        webAppToolbarShouldBeVisible = false
                        expandBrowserView()
                        applyLockedPwaTopBarMargin()
                    },
                owner = this,
                view = view,
            )
            webAppToolbarShouldBeVisible = false
            expandBrowserView()
            attachLockedPwaTopBar(
                tabId = customTabSessionId,
                homeUrl = manifest?.startUrl ?: tab.content.url,
                fallbackTitle = manifest?.shortName?.ifBlank { manifest.name } ?: manifest?.name ?: tab.content.title,
                initialManifest = manifest,
            )
        }

        if (manifest != null) {
            activity.lifecycle.addObservers(
                WebAppActivityFeature(
                    activity,
                    components.core.icons,
                    manifest,
                ),
                WebAppContentFeature(
                    store = requireComponents.core.store,
                    tabId = customTabSessionId,
                    manifest,
                ),
                ManifestUpdateFeature(
                    activity.applicationContext,
                    requireComponents.core.store,
                    requireComponents.core.webAppShortcutManager,
                    requireComponents.core.webAppManifestStorage,
                    customTabSessionId,
                    manifest,
                ),
            )
            viewLifecycleOwner.lifecycle.addObserver(
                WebAppSiteControlsFeature(
                    activity.applicationContext,
                    requireComponents.core.store,
                    requireComponents.useCases.sessionUseCases.reload,
                    customTabSessionId,
                    manifest,
                    WebAppSiteControlsBuilder(
                        requireComponents.core.store,
                        requireComponents.useCases.sessionUseCases.reload,
                        customTabSessionId,
                        manifest,
                    ),
                    notificationsDelegate = requireComponents.notificationsDelegate,
                )
            )
        } else {
            viewLifecycleOwner.lifecycle.addObserver(
                PoweredByNotification(
                    activity.applicationContext,
                    requireComponents.core.store,
                    customTabSessionId,
                    requireComponents.notificationsDelegate,
                )
            )
        }
    }

    override fun navToQuickSettingsSheet(tab: SessionState, sitePermissions: SitePermissions?) {
        requireComponents.useCases.trackingProtectionUseCases.containsException(tab.id) { contains ->
            lifecycleScope.launch {
                withContext(Dispatchers.Main) {
                    runIfFragmentIsAttached {
                        val directions =
                            ExternalAppBrowserFragmentDirections.actionGlobalTrustPanelFragment(
                                sessionId = tab.id,
                                url = tab.content.url,
                                title = tab.content.title,
                                isLocalPdf = tab.content.url.isContentUrl(),
                                isSecured = tab.content.securityInfo.isSecure,
                                sitePermissions = sitePermissions,
                                certificate = tab.content.securityInfo.certificate,
                                permissionHighlights = tab.content.permissionHighlights,
                                isTrackingProtectionEnabled = tab.trackingProtection.enabled && !contains,
                            )
                        nav(R.id.externalAppBrowserFragment, directions)
                    }
                }
            }
        }
    }

    private fun applyLockedPwaTopBarMargin() {
        val barHeightPx = (45 * resources.displayMetrics.density).toInt()
        (binding.swipeRefresh.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { lp ->
            if (lp.topMargin < barHeightPx) {
                lp.topMargin = barHeightPx
                binding.swipeRefresh.layoutParams = lp
                binding.swipeRefresh.requestLayout()
            }
        }
    }

    private fun attachLockedPwaTopBar(
        tabId: String,
        homeUrl: String,
        fallbackTitle: String,
        initialManifest: mozilla.components.concept.engine.manifest.WebAppManifest?,
    ) {
        val context = context ?: return
        lockedPwaTopBar?.let { binding.browserLayout.removeView(it) }
        applyLockedPwaTopBarMargin()

        val topBar = androidx.compose.ui.platform.ComposeView(context).apply {
            setViewCompositionStrategy(
                androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
            )
            setContent {
                org.mozilla.fenix.theme.FirefoxTheme {
                    val storeState by requireComponents.core.store.stateFlow.collectAsState()
                    val sessionState = storeState.findCustomTab(tabId)
                    var currentManifest by remember { mutableStateOf(initialManifest) }
                    var customAppTitle by remember {
                        mutableStateOf(
                            initialManifest?.shortName?.ifBlank { initialManifest.name }
                                ?: initialManifest?.name
                                ?: fallbackTitle,
                        )
                    }
                    var showRenameDialog by remember { mutableStateOf(false) }

                    val displayTitle = customAppTitle.ifBlank {
                        sessionState?.content?.title?.ifBlank { fallbackTitle } ?: fallbackTitle
                    }
                    val canGoBack = sessionState?.content?.canGoBack == true
                    val canGoForward = sessionState?.content?.canGoForward == true

                    org.mozilla.fenix.flex.ui.FlexWebAppTopBar(
                        title = displayTitle,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        onBack = { requireComponents.useCases.sessionUseCases.goBack(tabId) },
                        onForward = { requireComponents.useCases.sessionUseCases.goForward(tabId) },
                        onHome = {
                            if (homeUrl.isNotBlank()) {
                                requireComponents.useCases.sessionUseCases.loadUrl(homeUrl, tabId)
                            }
                        },
                        onReload = { requireComponents.useCases.sessionUseCases.reload(tabId) },
                        onCtrlControls = {
                            toggleDesktopControlsOverlay()
                        },
                        onRenameTitle = { showRenameDialog = true },
                        onExitWebApp = null,
                    )

                    if (showRenameDialog) {
                        var renameInput by remember(displayTitle) { mutableStateOf(displayTitle) }
                        org.mozilla.fenix.flex.ui.FlexAlertDialog(
                            onDismissRequest = { showRenameDialog = false },
                            title = { androidx.compose.material3.Text("Rename Web App") },
                            text = {
                                androidx.compose.material3.OutlinedTextField(
                                    value = renameInput,
                                    onValueChange = { renameInput = it },
                                    label = { androidx.compose.material3.Text("App name") },
                                    singleLine = true,
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(
                                    enabled = renameInput.isNotBlank(),
                                    onClick = {
                                        val trimmed = renameInput.trim()
                                        customAppTitle = trimmed
                                        showRenameDialog = false
                                        val manifestToUpdate = currentManifest
                                            ?: mozilla.components.concept.engine.manifest.WebAppManifest(
                                                name = trimmed,
                                                shortName = trimmed,
                                                startUrl = homeUrl,
                                                display = mozilla.components.concept.engine.manifest.WebAppManifest.DisplayMode.STANDALONE,
                                            )
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            val updated = runCatching {
                                                requireComponents.core.webAppShortcutManager.renameWebAppShortcut(
                                                    context = requireContext().applicationContext,
                                                    manifest = manifestToUpdate,
                                                    newName = trimmed,
                                                )
                                            }.getOrNull()
                                            if (updated != null) {
                                                currentManifest = updated
                                            }
                                        }
                                    },
                                ) { androidx.compose.material3.Text("Save") }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(
                                    onClick = { showRenameDialog = false },
                                ) { androidx.compose.material3.Text("Cancel") }
                            },
                        )
                    }
                }
            }
        }
        lockedPwaTopBar = topBar
        binding.browserLayout.addView(
            topBar,
            androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                gravity = android.view.Gravity.TOP
            },
        )
        bringDesktopControlsToFront()
    }

    override fun onDestroyView() {
        lockedPwaTopBar?.let { binding.browserLayout.removeView(it) }
        lockedPwaTopBar = null
        super.onDestroyView()
    }

    override fun onBackPressed(): Boolean {
        return super.onBackPressed()
    }

    override fun getContextMenuCandidates(
        context: Context,
        view: View,
    ): List<ContextMenuCandidate> =
        CustomTabContextMenuCandidate.defaultCandidates(
            context,
            context.components.useCases.contextMenuUseCases,
            view,
            ContextMenuSnackbarDelegate(),
        )
}
