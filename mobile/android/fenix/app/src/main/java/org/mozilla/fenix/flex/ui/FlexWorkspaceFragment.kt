/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mozilla.components.browser.state.action.ContentAction
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.selector.findTab
import mozilla.components.browser.state.state.selectedOrDefaultSearchEngine
import mozilla.components.feature.search.ext.buildSearchUrl
import mozilla.components.lib.state.ext.flow
import mozilla.components.support.base.feature.UserInteractionHandler
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.desktopmode.CanoverDesktopControlsBus
import org.mozilla.fenix.browser.desktopmode.CanoverDesktopControlsOverlay
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.data.FlexMenuItemType
import org.mozilla.fenix.flex.data.FlexNewTabStore
import org.mozilla.fenix.flex.data.FlexNewTabWallpaper
import org.mozilla.fenix.flex.data.FlexPanelType
import org.mozilla.fenix.flex.data.FlexPreferences
import org.mozilla.fenix.flex.devtools.FlexDevToolsBridge
import org.mozilla.fenix.flex.devtools.FlexDevToolsDialog
import org.mozilla.fenix.flex.devtools.FlexDevToolsSaveState
import org.mozilla.fenix.flex.devtools.FlexDomNode
import org.mozilla.fenix.flex.devtools.FlexElementDetails
import org.mozilla.fenix.flex.devtools.FlexStorageSnapshot
import org.mozilla.fenix.flex.session.FlexFocusController
import org.mozilla.fenix.flex.session.FlexPaneHostView
import org.mozilla.fenix.flex.session.FlexPaneSlot
import org.mozilla.fenix.flex.session.FlexSplitState
import org.mozilla.fenix.flex.theme.FlexKustomThemeStore
import org.mozilla.fenix.flex.theme.FlexKustomThemesDialog
import org.mozilla.fenix.flex.theme.LocalFlexKustomCornerRadius
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier
import org.mozilla.fenix.flex.userscripts.FlexUserscriptStore
import org.mozilla.fenix.theme.FirefoxTheme
import org.mozilla.fenix.theme.LocalCanoverStardust
import org.mozilla.fenix.theme.LocalCanoverVelvet
import org.mozilla.fenix.theme.StardustVariant
import org.mozilla.fenix.theme.canoverStardustBackground
import org.mozilla.fenix.theme.canoverVelvetBackground

/**
 * Canover Flex desktop workspace shell (`flexWorkspaceFragment`).
 *
 * - Auto-creates a `"Default"` workspace and keeps tabs scoped strictly inside workspaces.
 * - Top tab bar displays ONLY the selected workspace's tabs + `+` new tab (real New Tab page).
 * - Compact floating address bar pill respects Fenix's configured search engine.
 * - Website DevTools with Konsole, real HTTPS/HTTP Security Info popup, Ctrl Desktop Controls,
 *   auto-hide sidebar, Kustom Themes, Userscripts injection, and Desktop Site default ON.
 */
class FlexWorkspaceFragment : Fragment(), UserInteractionHandler {

    private var webAppModeActiveState = mutableStateOf(false)

    override fun onBackPressed(): Boolean {
        if (paneHostView?.onBackPressed() == true) {
            return true
        }
        if (webAppModeActiveState.value) {
            webAppModeActiveState.value = false
            return true
        }
        return false
    }

    private lateinit var flexPrefs: FlexPreferences
    private var focusController: FlexFocusController? = null
    private var paneHostView: FlexPaneHostView? = null
    private val newTabWallpaperState = mutableStateOf(FlexNewTabWallpaper())
    private val pendingShortcutIconPathState = mutableStateOf("")
    private val workspaceIconsState = mutableStateOf<Map<String, String>>(emptyMap())

    private val wallpaperPhotoPicker = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null && isAdded) {
            val saved = FlexNewTabStore(requireContext()).savePhotoFromUri(requireContext(), uri)
            if (saved != null) {
                newTabWallpaperState.value = saved
            }
        }
    }

    private val shortcutIconPicker = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null && isAdded) {
            val savedPath = FlexNewTabStore(requireContext()).saveShortcutIconFromUri(requireContext(), uri)
            if (savedPath != null) {
                pendingShortcutIconPathState.value = savedPath
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Prevent Settings / Hidden Settings ActionBar title from sticking above the Flex tab bar.
        (activity as? AppCompatActivity)?.supportActionBar?.hide()
        if (::flexPrefs.isInitialized) {
            workspaceIconsState.value = flexPrefs.workspaceIcons
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        if (!FlexEdition.isWorkspacesEnabled) {
            return View(requireContext())
        }

        val components = requireComponents
        val repository = components.flexWorkspaceRepository
        val store = components.core.store
        flexPrefs = FlexPreferences(requireContext())
        workspaceIconsState.value = flexPrefs.workspaceIcons
        val kustomThemeStore = FlexKustomThemeStore(requireContext())
        val userscriptStore = FlexUserscriptStore(requireContext())
        val newTabStore = FlexNewTabStore(requireContext())
        newTabWallpaperState.value = newTabStore.getWallpaper()

        val initialWorkspaceId = arguments?.getString(ARG_WORKSPACE_ID) ?: flexPrefs.lastWorkspaceId
        if (initialWorkspaceId != null) {
            flexPrefs.lastWorkspaceId = initialWorkspaceId
        }

        val splitStateHolder = mutableStateOf(FlexSplitState())

        val controller = FlexFocusController(
            onSelectTab = { tabId ->
                components.useCases.tabsUseCases.selectTab(tabId)
            },
            onUnloadEngineSession = { tabId ->
                store.dispatch(EngineAction.UnlinkEngineSessionAction(tabId))
            },
            onStateChanged = { updated ->
                splitStateHolder.value = updated
                paneHostView?.render(updated)
            },
        )
        focusController = controller

        val hostView = FlexPaneHostView(
            context = requireContext(),
            engine = components.core.engine,
            store = store,
            goBackUseCase = components.useCases.sessionUseCases.goBack,
            goForwardUseCase = components.useCases.sessionUseCases.goForward,
            onPaneFocused = { paneId ->
                controller.focusPane(paneId)
            },
            onPaneClosed = { paneId ->
                controller.closePane(paneId)
            },
            onRatioChanged = { newRatio ->
                controller.updateSplitRatio(newRatio)
                val wsId = flexPrefs.lastWorkspaceId
                if (wsId != null) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        repository.updateLayout(wsId, controller.state.preferredLayout, newRatio)
                    }
                }
            },
            onSubmitUrlInPane = { paneId, raw ->
                val url = if (FlexNewTabStore.isDirectAddress(raw)) {
                    FlexNewTabStore.normalizeAddress(raw)
                } else {
                    val engine = store.state.search.selectedOrDefaultSearchEngine
                    engine?.buildSearchUrl(raw) ?: FlexHomeFragment.normalizeUrl(raw)
                }
                val slot = controller.state.panes.firstOrNull { it.paneId == paneId }
                if (slot != null) {
                    store.dispatch(ContentAction.UpdateUrlAction(slot.tabId, url))
                    components.useCases.sessionUseCases.loadUrl(url, slot.tabId)
                    controller.moveTabToPane(slot.tabId, paneId, url = url, title = url)
                }
            },
        )
        paneHostView = hostView

        val restoredSplit = FlexSplitState.readFromBundle(savedInstanceState)
        if (restoredSplit != null) {
            // The view can be restored after "Open in Canover" migrated a custom tab into the
            // store (a private custom tab flips the app mode and recreates the activity). Select
            // the saved pane tab only when the store's selected tab is already one of the saved
            // panes; otherwise keep the migrated tab selected so the adopt effect below shows it.
            val selectedId = store.state.selectedTabId
            val keepStoreTab = selectedId != null &&
                store.state.findTab(selectedId) != null &&
                restoredSplit.panes.none { it.tabId == selectedId }
            controller.restore(restoredSplit, selectFocused = !keepStoreTab)
        } else {
            val initialTab = store.state.selectedTabId?.let { store.state.findTab(it) }
            val initialPanes = if (initialTab != null) {
                listOf(
                    FlexPaneSlot(
                        paneId = 1,
                        tabId = initialTab.id,
                        lastUrl = initialTab.content.url,
                        lastTitle = initialTab.content.title,
                    ),
                )
            } else {
                emptyList()
            }
            controller.initialize(initialPanes)
        }
        controller.onWindowWidthChanged(resources.configuration.screenWidthDp)

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                FirefoxTheme {
                    val kustomRevision = FlexKustomThemeStore.themeRevision.intValue
                    val kustomThemes = remember(kustomRevision) { kustomThemeStore.getAll() }
                    val activeKustomThemeId = remember(kustomRevision) { kustomThemeStore.activeThemeId }
                    val kustomTextureModifier = LocalFlexKustomTextureModifier.current

                    val workspacesOrNull by repository.observeActiveWorkspaces()
                            .collectAsState(initial = null)
                        val workspaces = workspacesOrNull.orEmpty()
                        val splitState = splitStateHolder.value
                        var activeWorkspaceId by remember { mutableStateOf(initialWorkspaceId) }
                        var workspaceSwitching by remember { mutableStateOf(false) }
                        var sidebarSide by remember { mutableStateOf(flexPrefs.sidebarSide) }
                        var autoHideSidebar by remember { mutableStateOf(flexPrefs.autoHideSidebar) }
                        var sidebarItems by remember { mutableStateOf(flexPrefs.sidebarItems) }
                        var menuItems by remember { mutableStateOf(flexPrefs.menuItems) }
                        var newTabShortcuts by remember { mutableStateOf(newTabStore.getShortcuts()) }
                        val newTabWallpaper = newTabWallpaperState.value
                        val workspaceIcons = workspaceIconsState.value
                        var workspacesDropdownOpen by remember { mutableStateOf(false) }
                        var panelVisible by remember { mutableStateOf(flexPrefs.panelVisible) }
                        var panelWidthDp by remember { mutableStateOf(flexPrefs.panelWidthDp) }
                        var activePanel by remember { mutableStateOf(flexPrefs.activePanel) }
                        var addressBarExpanded by remember { mutableStateOf(false) }
                        var showMainMenu by remember { mutableStateOf(false) }
                        var fastActionEnabled by remember { mutableStateOf(flexPrefs.fastActionEnabled) }
                        var fastActionSide by remember { mutableStateOf(flexPrefs.fastActionSide) }
                        var fastActionBolt by remember { mutableStateOf(flexPrefs.fastActionBolt) }
                        var fastActionTap by remember { mutableStateOf(flexPrefs.fastActionTap) }
                        var showCustomizeDialog by remember { mutableStateOf(false) }
                        var showCreateWorkspaceDialog by remember { mutableStateOf(false) }
                        var showCommandPalette by remember { mutableStateOf(false) }
                        var resumeTick by remember { mutableStateOf(0) }
                        var showDevTools by remember { mutableStateOf(false) }
                        var showSecurityDialog by remember { mutableStateOf(false) }
                        var showKustomThemes by remember { mutableStateOf(false) }
                        var showWebAppUrlDialog by remember { mutableStateOf(false) }
                        var showInstallWebAppDialog by remember { mutableStateOf(false) }
                        var showRenameWebAppDialog by remember { mutableStateOf(false) }
                        var webAppHomeUrl by remember { mutableStateOf("") }
                        var customWebAppTitle by remember { mutableStateOf("") }
                        val webAppModeActive = webAppModeActiveState.value
                        var desktopControlsVisible by remember { mutableStateOf(false) }
                        val desktopControlsOverlayId = remember { CanoverDesktopControlsBus.registerOverlay() }

                        DisposableEffect(viewLifecycleOwner, desktopControlsOverlayId) {
                            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                                    CanoverDesktopControlsBus.activateOverlay(desktopControlsOverlayId)
                                }
                            }
                            viewLifecycleOwner.lifecycle.addObserver(observer)
                            onDispose {
                                viewLifecycleOwner.lifecycle.removeObserver(observer)
                            }
                        }

                        LaunchedEffect(desktopControlsOverlayId) {
                            CanoverDesktopControlsBus.toggleEvents.collect {
                                if (CanoverDesktopControlsBus.activeOverlayId == desktopControlsOverlayId) {
                                    desktopControlsVisible = !desktopControlsVisible
                                }
                            }
                        }

                        // Re-adopt the selected tab every time Flex comes to the foreground. A custom
                        // tab migrated by "Open in Canover" is already the selected tab in the store
                        // while Flex is stopped, so its id does not change on resume.
                        DisposableEffect(viewLifecycleOwner) {
                            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                                    resumeTick += 1
                                }
                            }
                            viewLifecycleOwner.lifecycle.addObserver(observer)
                            onDispose {
                                viewLifecycleOwner.lifecycle.removeObserver(observer)
                            }
                        }
                        var bookmarks by remember { mutableStateOf<List<FlexBookmarkItem>>(emptyList()) }
                        var history by remember { mutableStateOf<List<FlexHistoryItem>>(emptyList()) }
                        val consoleHistory = remember { mutableStateListOf<String>() }
                        val devToolsSaveStates = remember { mutableStateListOf<FlexDevToolsSaveState>() }
                        var devToolsSaveStatus by remember { mutableStateOf("") }

                        // tabId -> workspaceId. Room is the source of truth across process death.
                        // Pending writes show up before the database flow emits.
                        val persistedMembership by repository.observeTabMembership()
                            .collectAsState(initial = emptyMap())
                        val pendingMembership = remember { mutableStateMapOf<String, String>() }

                        fun ownerOf(tabId: String, defaultId: String?): String? =
                            pendingMembership[tabId] ?: persistedMembership[tabId] ?: defaultId

                        fun rememberTabInWorkspace(tabId: String, workspaceId: String) {
                            pendingMembership[tabId] = workspaceId
                            viewLifecycleOwner.lifecycleScope.launch {
                                repository.assignTab(workspaceId, tabId)
                            }
                        }

                        fun forgetTab(tabId: String) {
                            pendingMembership.remove(tabId)
                            viewLifecycleOwner.lifecycleScope.launch {
                                repository.releaseTab(tabId)
                            }
                        }

                        // Ensure "Default" workspace exists ONLY after Room has emitted and truly has 0 workspaces
                        LaunchedEffect(workspacesOrNull) {
                            val loaded = workspacesOrNull ?: return@LaunchedEffect
                            if (loaded.isEmpty()) {
                                val defaultWs = repository.ensureDefaultWorkspace(
                                    name = DEFAULT_WORKSPACE_NAME,
                                    sidebarSide = sidebarSide,
                                )
                                activeWorkspaceId = defaultWs.id
                                flexPrefs.lastWorkspaceId = defaultWs.id
                            } else if (activeWorkspaceId == null || loaded.none { it.id == activeWorkspaceId }) {
                                activeWorkspaceId = loaded.first().id
                                flexPrefs.lastWorkspaceId = activeWorkspaceId
                            }
                        }

                        LaunchedEffect(panelVisible, activePanel) {
                            if (panelVisible && activePanel == FlexPanelType.BOOKMARKS) {
                                bookmarks = FlexLibraryLoader.loadBookmarks(components.core.bookmarksStorage)
                            } else if (panelVisible && activePanel == FlexPanelType.HISTORY) {
                                history = FlexLibraryLoader.loadHistory(components.core.historyStorage)
                            }
                        }

                        val browserTabs by store.flow()
                            .map { state ->
                                state.tabs.map { tab ->
                                    FlexTabUiItem(
                                        id = tab.id,
                                        title = tab.content.title,
                                        url = tab.content.url,
                                        isSelected = tab.id == state.selectedTabId,
                                        isPrivate = tab.content.private,
                                    )
                                }
                            }
                            .collectAsState(initial = emptyList())
                        val allNormalTabs = browserTabs.filterNot { it.isPrivate }

                        val currentWsId = activeWorkspaceId ?: workspaces.firstOrNull()?.id
                        // Reading the pending map subscribes this composition to membership edits.
                        val pendingMembershipSnapshot = pendingMembership.toMap()
                        val paneTabIds = splitState.panes.map { it.tabId }.toSet()
                        val workspaceTabs = browserTabs.filter { tab ->
                            when {
                                // Private tabs are never saved in a workspace, but a private tab migrated
                                // from a custom tab ("Open in Canover") must still own a visible tab in
                                // the strip while it is shown in one of the workspace panes.
                                tab.isPrivate -> tab.id in paneTabIds
                                currentWsId == null -> true
                                // Tabs opened while this workspace is selected belong to it.
                                else -> ownerOf(tab.id, currentWsId) == currentWsId
                            }
                        }

                        LaunchedEffect(currentWsId, allNormalTabs, pendingMembershipSnapshot, persistedMembership) {
                            val wsId = currentWsId ?: return@LaunchedEffect
                            allNormalTabs.forEach { tab ->
                                if (ownerOf(tab.id, null) == null) {
                                    rememberTabInWorkspace(tab.id, wsId)
                                }
                            }
                        }

                        LaunchedEffect(splitState, currentWsId, workspaceSwitching) {
                            val wsId = currentWsId ?: return@LaunchedEffect
                            if (workspaceSwitching) return@LaunchedEffect
                            splitState.panes.forEachIndexed { index, pane ->
                                val tab = store.state.findTab(pane.tabId)
                                repository.updatePane(
                                    workspaceId = wsId,
                                    paneIndex = index,
                                    tabId = pane.tabId,
                                    lastUrl = tab?.content?.url ?: pane.lastUrl,
                                    lastTitle = tab?.content?.title ?: pane.lastTitle,
                                    isPrivate = tab?.content?.private != false,
                                )
                            }
                            (splitState.panes.size until org.mozilla.fenix.flex.FlexEdition.MAX_PANES)
                                .forEach { repository.removePane(wsId, it) }
                        }

                        val storeSelectedTabId by store.flow()
                            .map { it.selectedTabId }
                            .collectAsState(initial = store.state.selectedTabId)

                        fun adoptSelectedTab(tabId: String?) {
                            val extId = tabId ?: return
                            val extTab = store.state.findTab(extId) ?: return
                            val wsId = currentWsId
                            val activeWorkspaceIds = workspaces.map { it.id }.toSet()
                            val ownerId = pendingMembership[extId] ?: persistedMembership[extId]
                            if (!extTab.content.private) {
                                if (wsId == null) return
                                when {
                                    ownerId == wsId -> Unit
                                    ownerId == null -> rememberTabInWorkspace(extId, wsId)
                                    // Wait until the workspace list has loaded before judging an owner.
                                    workspacesOrNull == null -> return
                                    // A selected tab that belongs to another live workspace keeps
                                    // its owner; Flex only shows the active workspace.
                                    ownerId in activeWorkspaceIds -> return
                                    // Tabs whose stored workspace no longer exists are adopted by
                                    // the workspace shown in Flex.
                                    else -> rememberTabInWorkspace(extId, wsId)
                                }
                            }
                            val boundPane = controller.state.panes.firstOrNull { it.tabId == extId }
                            if (boundPane != null) {
                                controller.focusPane(boundPane.paneId)
                                return
                            }
                            val focusedPane = controller.state.focusedPane
                            if (focusedPane != null) {
                                controller.moveTabToPane(
                                    tabId = extId,
                                    targetPaneId = focusedPane.paneId,
                                    url = extTab.content.url,
                                    title = extTab.content.title,
                                )
                            } else {
                                controller.openInNewPane(
                                    tabId = extId,
                                    url = extTab.content.url,
                                    title = extTab.content.title,
                                )
                            }
                        }

                        // Sync externally opened/selected tabs (e.g. VIEW intents, custom-tab
                        // migrations from "Open in Canover", or target="_blank" links) into the
                        // active pane and workspace so the tab strip, the pane and the stored
                        // membership always agree. Also runs on every resume of Flex.
                        LaunchedEffect(storeSelectedTabId, resumeTick) {
                            adoptSelectedTab(storeSelectedTabId)
                        }

                        val focusedTabId = splitState.focusedPane?.tabId
                            ?.takeIf { store.state.findTab(it) != null }
                            ?: storeSelectedTabId
                        val selectedTab = focusedTabId?.let { store.state.findTab(it) }
                        val currentUrl = selectedTab?.content?.url.orEmpty()
                        val currentTitle = selectedTab?.content?.title.orEmpty()
                        val currentLoading = selectedTab?.content?.loading == true
                        val canGoBack = selectedTab?.content?.canGoBack == true
                        val canGoForward = selectedTab?.content?.canGoForward == true
                        val userscriptRev = FlexUserscriptStore.scriptRevision.intValue
                        var loadGeneration by remember(selectedTab?.id) { mutableStateOf(0) }
                        var wasLoading by remember(selectedTab?.id) { mutableStateOf(false) }

                        LaunchedEffect(selectedTab?.id, currentLoading) {
                            if (wasLoading && !currentLoading) {
                                loadGeneration += 1
                            }
                            wasLoading = currentLoading
                        }

                        // Auto-run matching enabled Userscripts once the page finishes loading
                        // (or immediately when userscripts are edited/enabled while on a loaded page).
                        LaunchedEffect(selectedTab?.id, currentUrl, currentLoading, loadGeneration, userscriptRev) {
                            val tab = selectedTab ?: return@LaunchedEffect
                            if (currentLoading) return@LaunchedEffect
                            if (currentUrl.isBlank() || currentUrl == "about:blank") return@LaunchedEffect
                            val scripts = userscriptStore.scriptsForUrl(currentUrl)
                            if (scripts.isNotEmpty()) {
                                val jsUrl = FlexUserscriptStore.buildJavascriptUrl(scripts)
                                val engineSession = tab.engineState.engineSession
                                if (engineSession != null) {
                                    engineSession.loadUrl(
                                        url = jsUrl,
                                        flags = mozilla.components.concept.engine.EngineSession.LoadUrlFlags.select(
                                            mozilla.components.concept.engine.EngineSession.LoadUrlFlags.ALLOW_JAVASCRIPT_URL,
                                        ),
                                    )
                                } else {
                                    components.useCases.sessionUseCases.loadUrl(
                                        url = jsUrl,
                                        sessionId = tab.id,
                                        flags = mozilla.components.concept.engine.EngineSession.LoadUrlFlags.select(
                                            mozilla.components.concept.engine.EngineSession.LoadUrlFlags.ALLOW_JAVASCRIPT_URL,
                                        ),
                                    )
                                }
                            }
                        }

                        fun resolveInputWithFenixSearch(raw: String): String {
                            val trimmed = raw.trim()
                            return if (FlexNewTabStore.isDirectAddress(trimmed)) {
                                FlexNewTabStore.normalizeAddress(trimmed)
                            } else {
                                val engine = store.state.search.selectedOrDefaultSearchEngine
                                engine?.buildSearchUrl(trimmed)
                                    ?: FlexHomeFragment.normalizeUrl(trimmed)
                            }
                        }

                        fun createRealNewTab(
                            url: String = "about:blank",
                            openInSplit: Boolean = false,
                            workspaceId: String? = currentWsId,
                        ) {
                            if (openInSplit && controller.state.panes.isEmpty()) {
                                // Ensure Pane 1 exists so tapping Split Pane from 0 tabs actually creates 2 panes!
                                val firstId = components.useCases.tabsUseCases.addTab(
                                    url = "about:blank",
                                    selectTab = false,
                                    startLoading = false,
                                )
                                workspaceId?.let { rememberTabInWorkspace(firstId, it) }
                                controller.openInNewPane(firstId, url = "about:blank", title = "New tab")
                            }
                            val newId = components.useCases.tabsUseCases.addTab(
                                url = url,
                                selectTab = true,
                                startLoading = url != "about:blank",
                            )
                            workspaceId?.let { rememberTabInWorkspace(newId, it) }
                            if (openInSplit) {
                                controller.openInNewPane(newId, url = url, title = if (url == "about:blank") "New tab" else url)
                            } else {
                                val focusedPane = controller.state.focusedPane
                                if (focusedPane != null) {
                                    controller.moveTabToPane(newId, focusedPane.paneId, url = url, title = "New tab")
                                } else {
                                    controller.openInNewPane(newId, url = url, title = "New tab")
                                }
                            }
                        }

                        fun closeFlexTab(tabId: String) {
                            val boundPane = controller.state.panes.firstOrNull { it.tabId == tabId }
                            forgetTab(tabId)
                            components.useCases.tabsUseCases.removeTab(tabId)
                            if (boundPane == null) return
                            val panesNow = controller.state.panes
                            if (panesNow.size > 1) {
                                // Drop the pane whose tab was closed; the remaining panes stay live.
                                controller.closePane(boundPane.paneId)
                                return
                            }
                            val wsId = currentWsId
                            val boundIds = panesNow.map { it.tabId }.toSet() - tabId
                            fun isCandidate(tab: mozilla.components.browser.state.state.TabSessionState): Boolean =
                                tab.id != tabId &&
                                    tab.id !in boundIds &&
                                    !tab.content.private &&
                                    ownerOf(tab.id, wsId) == wsId
                            val nextTab = store.state.selectedTabId
                                ?.let { store.state.findTab(it) }
                                ?.takeIf(::isCandidate)
                                ?: store.state.tabs.firstOrNull(::isCandidate)
                            if (nextTab != null) {
                                controller.moveTabToPane(
                                    tabId = nextTab.id,
                                    targetPaneId = boundPane.paneId,
                                    url = nextTab.content.url,
                                    title = nextTab.content.title,
                                )
                            } else {
                                controller.initialize(emptyList())
                            }
                        }

                        fun openUrlInFocusedPane(raw: String) {
                            val url = resolveInputWithFenixSearch(raw)
                            val tabId = selectedTab?.id
                            if (tabId != null && workspaceTabs.any { it.id == tabId }) {
                                store.dispatch(ContentAction.UpdateUrlAction(tabId, url))
                                components.useCases.sessionUseCases.loadUrl(url, tabId)
                                val focusedPane = controller.state.focusedPane
                                if (focusedPane != null) {
                                    controller.moveTabToPane(tabId, focusedPane.paneId, url = url, title = url)
                                } else {
                                    controller.openInNewPane(tabId, url = url, title = url)
                                }
                            } else {
                                createRealNewTab(url = url, openInSplit = false)
                            }
                        }

                        val sidebarCallbacks = FlexSidebarCallbacks(
                            onReload = {
                                selectedTab?.id?.let { components.useCases.sessionUseCases.reload(it) }
                            },
                            onBack = {
                                selectedTab?.id?.let { components.useCases.sessionUseCases.goBack(it) }
                            },
                            onForward = {
                                selectedTab?.id?.let { components.useCases.sessionUseCases.goForward(it) }
                            },
                            onDevTools = {
                                showDevTools = true
                            },
                            onCtrlControls = {
                                CanoverDesktopControlsBus.requestToggle()
                            },
                            onWebApp = {
                                if (webAppModeActive) {
                                    webAppModeActiveState.value = false
                                } else if (currentUrl.isNotBlank() && currentUrl != "about:blank") {
                                    webAppHomeUrl = currentUrl
                                    webAppModeActiveState.value = true
                                } else {
                                    showWebAppUrlDialog = true
                                }
                            },
                            onHistory = {
                                activePanel = FlexPanelType.HISTORY
                                panelVisible = true
                                flexPrefs.activePanel = activePanel
                                flexPrefs.panelVisible = true
                            },
                            onWorkspaces = {
                                workspacesDropdownOpen = !workspacesDropdownOpen
                            },
                            onBookmarks = {
                                activePanel = FlexPanelType.BOOKMARKS
                                panelVisible = true
                                flexPrefs.activePanel = activePanel
                                flexPrefs.panelVisible = true
                            },
                            onSettings = {
                                findNavController().navigate(R.id.settingsFragment)
                            },
                            onExtensions = {
                                // Use global action to enter nested addonsManagementFragment graph safely
                                findNavController().navigate(R.id.action_global_addonsManagementFragment)
                            },
                            onSecurityInfo = {
                                showSecurityDialog = true
                            },
                            onOpenWebsite = { url ->
                                openUrlInFocusedPane(url)
                            },
                            onOpenExtension = {
                                findNavController().navigate(R.id.action_global_addonsManagementFragment)
                            },
                            onMainMenu = {
                                showMainMenu = true
                            },
                        )

                        FlexWorkspaceScreen(
                            backgroundTextureModifier = kustomTextureModifier,
                            newTabShortcuts = newTabShortcuts,
                            newTabWallpaper = newTabWallpaper,
                            onAddNewTabShortcut = { name, url, icon ->
                                newTabStore.addShortcut(name, url, icon)
                                newTabShortcuts = newTabStore.getShortcuts()
                            },
                            onDeleteNewTabShortcut = { id ->
                                newTabStore.deleteShortcut(id)
                                newTabShortcuts = newTabStore.getShortcuts()
                            },
                            pendingShortcutIconPath = pendingShortcutIconPathState.value,
                            onPickShortcutIcon = {
                                shortcutIconPicker.launch("image/*")
                            },
                            onClearPendingShortcutIcon = {
                                pendingShortcutIconPathState.value = ""
                            },
                            onPickPhotoWallpaper = {
                                wallpaperPhotoPicker.launch("image/*")
                            },
                            onSetWebWallpaper = { url, zoom, offsetX, offsetY, fitMode ->
                                newTabWallpaperState.value = newTabStore.setWebWallpaper(
                                    rawUrl = url,
                                    zoom = zoom,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    fitMode = fitMode,
                                )
                            },
                            onUpdateWallpaperFraming = { zoom, offsetX, offsetY, fitMode ->
                                newTabWallpaperState.value = newTabStore.updateWallpaperFraming(
                                    zoom = zoom,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    fitMode = fitMode,
                                )
                            },
                            onClearWallpaper = {
                                newTabWallpaperState.value = newTabStore.clearWallpaper()
                            },
                            workspacesDropdownOpen = workspacesDropdownOpen,
                            workspaceIcons = workspaceIcons,
                            onPickWorkspaceIcon = { workspaceId, iconKey ->
                                flexPrefs.setWorkspaceIcon(workspaceId, iconKey)
                                workspaceIconsState.value = flexPrefs.workspaceIcons
                            },
                            onDismissWorkspacesDropdown = { workspacesDropdownOpen = false },
                            onOpenChangeWorkspaces = {
                                findNavController().navigate(R.id.flexChangeWorkspacesFragment)
                            },
                            visiblePaneCount = splitState.visiblePanes.size,
                            webAppModeActive = webAppModeActive,
                            fastActionEnabled = fastActionEnabled,
                            fastActionSide = fastActionSide,
                            fastActionBolt = fastActionBolt,
                            fastActionTap = fastActionTap,
                            fastActionSelectedTabId = focusedTabId,
                            onFastActionTabs = {
                                activePanel = FlexPanelType.TABS
                                panelVisible = true
                                flexPrefs.activePanel = activePanel
                                flexPrefs.panelVisible = true
                            },
                            webAppTitle = customWebAppTitle.ifBlank { currentTitle.ifBlank { currentUrl } },
                            onWebAppHome = {
                                val homeTarget = webAppHomeUrl.ifBlank { currentUrl }
                                if (homeTarget.isNotBlank() && homeTarget != "about:blank") {
                                    openUrlInFocusedPane(homeTarget)
                                }
                            },
                            onRenameWebApp = { showRenameWebAppDialog = true },
                            onInstallPwa = {
                                showInstallWebAppDialog = true
                            },
                            onExitWebApp = {
                                customWebAppTitle = ""
                                webAppModeActiveState.value = false
                            },
                            workspaces = workspaces,
                            activeWorkspaceId = currentWsId,
                            tabs = workspaceTabs,
                            currentUrl = currentUrl,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            sidebarSide = sidebarSide,
                            sidebarItems = sidebarItems,
                            autoHideSidebar = autoHideSidebar,
                            railWidth = flexPrefs.railWidthDp.dp,
                            panelVisible = panelVisible,
                            activePanel = activePanel,
                            panelWidth = panelWidthDp.dp,
                            bookmarks = bookmarks,
                            history = history,
                            onResizePanelWidth = { delta ->
                                flexPrefs.panelWidthDp = panelWidthDp + delta
                                panelWidthDp = flexPrefs.panelWidthDp
                            },
                            onReorderWorkspace = { from, to ->
                                if (from in workspaces.indices && to in workspaces.indices) {
                                    val reordered = workspaces.map { it.id }.toMutableList().apply {
                                        val moved = removeAt(from)
                                        add(to, moved)
                                    }
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        repository.reorderWorkspaces(reordered)
                                    }
                                }
                            },
                            onOpenUrlInNewPane = { url ->
                                createRealNewTab(url = url, openInSplit = true)
                            },
                            addressBarExpanded = addressBarExpanded,
                            onToggleAddressBar = { addressBarExpanded = it },
                            onSubmitUrl = ::openUrlInFocusedPane,
                            onSelectTab = { tabId ->
                                val focusedPane = controller.state.focusedPane
                                if (focusedPane != null) {
                                    val tab = store.state.findTab(tabId)
                                    controller.moveTabToPane(
                                        tabId = tabId,
                                        targetPaneId = focusedPane.paneId,
                                        url = tab?.content?.url.orEmpty(),
                                        title = tab?.content?.title.orEmpty(),
                                    )
                                } else {
                                    controller.openInNewPane(tabId)
                                }
                            },
                            onCloseTab = { tabId -> closeFlexTab(tabId) },
                            onNewTab = {
                                createRealNewTab(url = "about:blank", openInSplit = false)
                            },
                            onSelectPanel = { panel ->
                                activePanel = panel
                                flexPrefs.activePanel = panel
                            },
                            onClosePanel = {
                                panelVisible = false
                                flexPrefs.panelVisible = false
                            },
                            onSelectWorkspace = { wsId ->
                                workspaceSwitching = true
                                activeWorkspaceId = wsId
                                flexPrefs.lastWorkspaceId = wsId
                                viewLifecycleOwner.lifecycleScope.launch {
                                    val workspace = repository.getWorkspace(wsId)
                                    if (workspace == null) {
                                        workspaceSwitching = false
                                        return@launch
                                    }
                                    val tabsInWorkspace = allNormalTabs.filter { tab ->
                                        ownerOf(tab.id, null) == wsId
                                    }.associateBy { it.id }
                                    val restored = workspace.panes.sortedBy { it.paneIndex }
                                        .mapNotNull { pane ->
                                            val tab = pane.tabId?.let(tabsInWorkspace::get) ?: return@mapNotNull null
                                            FlexPaneSlot(
                                                paneId = pane.paneIndex + 1,
                                                tabId = tab.id,
                                                lastUrl = tab.url,
                                                lastTitle = tab.title,
                                            )
                                        }
                                    val slots = if (restored.isNotEmpty()) {
                                        val restoredSlots = restored.take(org.mozilla.fenix.flex.FlexEdition.MAX_PANES)
                                        if (workspace.layout == org.mozilla.fenix.flex.data.FlexWorkspaceLayout.SINGLE) {
                                            restoredSlots.take(1)
                                        } else {
                                            restoredSlots
                                        }
                                    } else {
                                        val fallback = store.state.selectedTabId
                                            ?.let { tabsInWorkspace[it] }
                                            ?: tabsInWorkspace.values.firstOrNull()
                                        listOfNotNull(
                                            fallback?.let { tab ->
                                                FlexPaneSlot(
                                                    paneId = 1,
                                                    tabId = tab.id,
                                                    lastUrl = tab.url,
                                                    lastTitle = tab.title,
                                                )
                                            },
                                        )
                                    }
                                    controller.initialize(
                                        slots,
                                        layout = workspace.layout,
                                        splitRatio = workspace.splitRatio,
                                    )
                                    workspaceSwitching = false
                                    if (slots.isEmpty()) {
                                        createRealNewTab(workspaceId = wsId)
                                    }
                                }
                            },
                            onCreateWorkspace = { showCreateWorkspaceDialog = true },
                            onDeleteWorkspace = { wsId ->
                                if (workspaces.size > 1) {
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        repository.deleteWorkspace(wsId, closeTabs = true)
                                        if (activeWorkspaceId == wsId) {
                                            activeWorkspaceId = null
                                            flexPrefs.lastWorkspaceId = null
                                        }
                                    }
                                }
                            },
                            sidebarCallbacks = sidebarCallbacks,
                            browserContent = {
                                AndroidView(
                                    factory = { hostView },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            },
                        )

                        if (showMainMenu) {
                            FlexMainMenuDialog(
                                menuItems = menuItems,
                                canSplitPane = splitState.canAddPane,
                                canSwapPanes = splitState.canSwapPanes,
                                onOpenSettings = { findNavController().navigate(R.id.settingsFragment) },
                                onOpenCustomizeSidebar = { showCustomizeDialog = true },
                                onUpdateMenuItems = { updated ->
                                    menuItems = updated
                                    flexPrefs.menuItems = updated
                                },
                                onInvokeMenuItem = { item ->
                                    when (item.type) {
                                        FlexMenuItemType.CHANGE_WORKSPACES ->
                                            findNavController().navigate(R.id.flexChangeWorkspacesFragment)
                                        FlexMenuItemType.SPLIT_PANE ->
                                            createRealNewTab(url = "about:blank", openInSplit = true)
                                        FlexMenuItemType.SWAP_PANES ->
                                            controller.swapPanes()
                                        FlexMenuItemType.COMMAND_PALETTE ->
                                            showCommandPalette = true
                                        FlexMenuItemType.KUSTOM_THEMES ->
                                            showKustomThemes = true
                                        FlexMenuItemType.USERSCRIPTS ->
                                            findNavController().navigate(R.id.flexUserscriptsFragment)
                                        FlexMenuItemType.NEW_TAB ->
                                            createRealNewTab(url = "about:blank", openInSplit = false)
                                        FlexMenuItemType.CLOSE_TAB -> {
                                            selectedTab?.id?.let { id -> closeFlexTab(id) }
                                        }
                                        FlexMenuItemType.DEVTOOLS ->
                                            showDevTools = true
                                        FlexMenuItemType.CTRL_CONTROLS ->
                                            CanoverDesktopControlsBus.requestToggle()
                                        FlexMenuItemType.BOOKMARKS -> {
                                            activePanel = FlexPanelType.BOOKMARKS
                                            panelVisible = true
                                            flexPrefs.activePanel = activePanel
                                            flexPrefs.panelVisible = true
                                        }
                                        FlexMenuItemType.HISTORY -> {
                                            activePanel = FlexPanelType.HISTORY
                                            panelVisible = true
                                            flexPrefs.activePanel = activePanel
                                            flexPrefs.panelVisible = true
                                        }
                                        FlexMenuItemType.WORKSPACES -> {
                                            activePanel = FlexPanelType.WORKSPACES
                                            panelVisible = true
                                            flexPrefs.activePanel = activePanel
                                            flexPrefs.panelVisible = true
                                        }
                                        FlexMenuItemType.EXTENSIONS ->
                                            findNavController().navigate(R.id.action_global_addonsManagementFragment)
                                        FlexMenuItemType.ADDRESS_BAR ->
                                            addressBarExpanded = true
                                        FlexMenuItemType.NEW_WORKSPACE ->
                                            showCreateWorkspaceDialog = true
                                        FlexMenuItemType.WEBSITE -> {
                                            if (item.target.isNotBlank()) {
                                                openUrlInFocusedPane(item.target)
                                            }
                                        }
                                    }
                                },
                                onDismiss = { showMainMenu = false },
                            )
                        }

                        if (showSecurityDialog) {
                            FlexSecurityInfoDialog(
                                url = currentUrl,
                                isSecureHttps = currentUrl.startsWith("https://", ignoreCase = true),
                                onDismiss = { showSecurityDialog = false },
                            )
                        }

                        if (showDevTools) {
                            var domNodes by remember { mutableStateOf<List<FlexDomNode>>(emptyList()) }
                            var selectedElement by remember { mutableStateOf<FlexElementDetails?>(null) }
                            var isLoadingDom by remember { mutableStateOf(false) }
                            var storageSnapshot by remember { mutableStateOf(FlexStorageSnapshot()) }

                            FlexDevToolsDialog(
                                pageTitle = currentTitle,
                                pageUrl = currentUrl,
                                isDesktopMode = selectedTab?.content?.desktopMode ?: true,
                                consoleHistory = consoleHistory,
                                domNodes = domNodes,
                                selectedElement = selectedElement,
                                isLoadingDom = isLoadingDom,
                                storageSnapshot = storageSnapshot,
                                onRefreshDom = { filter ->
                                    val session = selectedTab?.engineState?.engineSession
                                    if (session == null) {
                                        domNodes = emptyList()
                                        selectedElement = null
                                    } else {
                                        isLoadingDom = true
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            domNodes = FlexDevToolsBridge.inspectDomTree(session, filter)
                                            isLoadingDom = false
                                        }
                                    }
                                },
                                onSelectDomNode = { selector ->
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        selectedElement = FlexDevToolsBridge.inspectElementDetails(session, selector)
                                    }
                                },
                                onApplyOuterHtml = { selector, newHtml ->
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        if (FlexDevToolsBridge.applyOuterHtml(session, selector, newHtml)) {
                                            domNodes = FlexDevToolsBridge.inspectDomTree(session)
                                            selectedElement = FlexDevToolsBridge.inspectElementDetails(session, selector)
                                        }
                                    }
                                },
                                onDeleteDomNode = { selector ->
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        if (FlexDevToolsBridge.deleteElement(session, selector)) {
                                            selectedElement = null
                                            domNodes = FlexDevToolsBridge.inspectDomTree(session)
                                        }
                                    }
                                },
                                onSetInlineStyle = { selector, prop, value ->
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        if (FlexDevToolsBridge.setInlineStyle(session, selector, prop, value)) {
                                            selectedElement = FlexDevToolsBridge.inspectElementDetails(session, selector)
                                        }
                                    }
                                },
                                onScrollIntoView = { selector ->
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        FlexDevToolsBridge.scrollElementIntoView(session, selector)
                                        selectedElement = FlexDevToolsBridge.inspectElementDetails(session, selector)
                                    }
                                },
                                onRefreshStorage = {
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        storageSnapshot = FlexDevToolsBridge.inspectStorage(session)
                                    }
                                },
                                onClearStorage = {
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        FlexDevToolsBridge.evalKonsole(session, "localStorage.clear(); sessionStorage.clear(); 'cleared'")
                                        storageSnapshot = FlexDevToolsBridge.inspectStorage(session)
                                    }
                                },
                                saveStates = devToolsSaveStates,
                                saveStateStatus = devToolsSaveStatus,
                                onSaveState = {
                                    val session = selectedTab?.engineState?.engineSession
                                    if (session == null) {
                                        devToolsSaveStatus = "No active page to save"
                                    } else {
                                        val nextLabel = "State #${devToolsSaveStates.size + 1}"
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            val captured = FlexDevToolsBridge.captureSaveState(session, nextLabel)
                                            if (captured != null) {
                                                devToolsSaveStates.add(captured)
                                                devToolsSaveStatus = "Saved ${captured.label} (${captured.nodeCount} nodes)"
                                            } else {
                                                devToolsSaveStatus = "Could not capture page state"
                                            }
                                        }
                                    }
                                },
                                onRevertState = { stateId ->
                                    val session = selectedTab?.engineState?.engineSession ?: return@FlexDevToolsDialog
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        val ok = FlexDevToolsBridge.revertToSaveState(session, stateId)
                                        if (ok) {
                                            val label = devToolsSaveStates.firstOrNull { it.id == stateId }?.label ?: "state"
                                            devToolsSaveStatus = "Reverted to $label"
                                            selectedElement = null
                                            domNodes = FlexDevToolsBridge.inspectDomTree(session)
                                            storageSnapshot = FlexDevToolsBridge.inspectStorage(session)
                                        } else {
                                            devToolsSaveStatus = "State expired (page reloaded)"
                                        }
                                    }
                                },
                                onRunJavascript = { js ->
                                    consoleHistory.add("> $js")
                                    val session = selectedTab?.engineState?.engineSession
                                    if (session != null) {
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            val result = FlexDevToolsBridge.evalKonsole(session, js)
                                            consoleHistory.add(result)
                                        }
                                    } else {
                                        consoleHistory.add("⚠ No active page loaded")
                                    }
                                },
                                onClearConsole = { consoleHistory.clear() },
                                onDismiss = {
                                    showDevTools = false
                                    val session = selectedTab?.engineState?.engineSession
                                    if (session != null) {
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            FlexDevToolsBridge.clearHighlightOverlay(session)
                                        }
                                    }
                                },
                            )
                        }

                        if (showKustomThemes) {
                            FlexKustomThemesDialog(
                                themes = kustomThemes,
                                activeThemeId = activeKustomThemeId,
                                onSaveAndApply = { created ->
                                    kustomThemeStore.save(created)
                                    kustomThemeStore.activeThemeId = created.id
                                },
                                onSelectTheme = { id ->
                                    kustomThemeStore.activeThemeId = id
                                },
                                onDeleteTheme = { id ->
                                    kustomThemeStore.delete(id)
                                },
                                onDismiss = { showKustomThemes = false },
                            )
                        }

                        if (showCustomizeDialog) {
                            FlexSidebarCustomizeDialog(
                                items = sidebarItems,
                                sidebarSide = sidebarSide,
                                autoHideSidebar = autoHideSidebar,
                                onUpdateItems = { updated ->
                                    sidebarItems = updated
                                    flexPrefs.sidebarItems = updated
                                },
                                onUpdateSide = { side ->
                                    sidebarSide = side
                                    flexPrefs.sidebarSide = side
                                    currentWsId?.let { wsId ->
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            repository.updateSidebarSide(wsId, side)
                                        }
                                    }
                                },
                                onUpdateAutoHide = { enabled ->
                                    autoHideSidebar = enabled
                                    flexPrefs.autoHideSidebar = enabled
                                },
                                fastActionEnabled = fastActionEnabled,
                                onUpdateFastActionEnabled = { enabled ->
                                    fastActionEnabled = enabled
                                    flexPrefs.fastActionEnabled = enabled
                                },
                                fastActionSide = fastActionSide,
                                onUpdateFastActionSide = { side ->
                                    fastActionSide = side
                                    flexPrefs.fastActionSide = side
                                },
                                fastActionBolt = fastActionBolt,
                                onUpdateFastActionBolt = { enabled ->
                                    fastActionBolt = enabled
                                    flexPrefs.fastActionBolt = enabled
                                },
                                fastActionTap = fastActionTap,
                                onUpdateFastActionTap = { tap ->
                                    fastActionTap = tap
                                    flexPrefs.fastActionTap = tap
                                },
                                onDismiss = { showCustomizeDialog = false },
                            )
                        }

                        if (showCreateWorkspaceDialog) {
                            FlexCreateWorkspaceDialog(
                                onConfirm = { name, accent, iconKey ->
                                    showCreateWorkspaceDialog = false
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        val ws = repository.createWorkspace(
                                            name = name,
                                            accent = accent,
                                            sidebarSide = sidebarSide,
                                        )
                                        flexPrefs.setWorkspaceIcon(ws.id, iconKey)
                                        workspaceIconsState.value = flexPrefs.workspaceIcons
                                        activeWorkspaceId = ws.id
                                        flexPrefs.lastWorkspaceId = ws.id
                                        // Seed the new workspace with a blank tab so New Tab and address
                                        // submissions have an unambiguous owner from their first use.
                                        createRealNewTab(workspaceId = ws.id)
                                    }
                                },
                                onDismiss = { showCreateWorkspaceDialog = false },
                            )
                        }

                        if (showWebAppUrlDialog) {
                            var appUrlInput by remember { mutableStateOf("") }
                            var appNameInput by remember { mutableStateOf("") }
                            FlexAlertDialog(
                                onDismissRequest = { showWebAppUrlDialog = false },
                                title = { androidx.compose.material3.Text("Open as Web App") },
                                text = {
                                    androidx.compose.foundation.layout.Column(
                                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                                    ) {
                                        androidx.compose.material3.OutlinedTextField(
                                            value = appNameInput,
                                            onValueChange = { appNameInput = it },
                                            label = { androidx.compose.material3.Text("App name (optional)") },
                                            placeholder = { androidx.compose.material3.Text("e.g. Docs") },
                                            singleLine = true,
                                        )
                                        androidx.compose.material3.OutlinedTextField(
                                            value = appUrlInput,
                                            onValueChange = { appUrlInput = it },
                                            label = { androidx.compose.material3.Text("Website or subdomain URL") },
                                            placeholder = { androidx.compose.material3.Text("https://sub.example.com") },
                                            singleLine = true,
                                        )
                                    }
                                },
                                confirmButton = {
                                    androidx.compose.material3.TextButton(
                                        enabled = appUrlInput.isNotBlank(),
                                        onClick = {
                                            val resolved = if (FlexNewTabStore.isDirectAddress(appUrlInput)) {
                                                FlexNewTabStore.normalizeAddress(appUrlInput)
                                            } else {
                                                resolveInputWithFenixSearch(appUrlInput)
                                            }
                                            openUrlInFocusedPane(resolved)
                                            webAppHomeUrl = resolved
                                            customWebAppTitle = appNameInput.trim()
                                            webAppModeActiveState.value = true
                                            showWebAppUrlDialog = false
                                        },
                                    ) { androidx.compose.material3.Text("Open Web App") }
                                },
                                dismissButton = {
                                    androidx.compose.material3.TextButton(
                                        onClick = { showWebAppUrlDialog = false },
                                    ) { androidx.compose.material3.Text("Cancel") }
                                },
                            )
                        }

                        if (showInstallWebAppDialog) {
                            val defaultUrl = currentUrl.takeIf { it.startsWith("http") } ?: webAppHomeUrl
                            val defaultName = customWebAppTitle.ifBlank {
                                currentTitle.ifBlank { android.net.Uri.parse(defaultUrl).host.orEmpty() }
                            }
                            var installName by remember(defaultName) { mutableStateOf(defaultName) }
                            var installUrl by remember(defaultUrl) { mutableStateOf(defaultUrl) }
                            FlexAlertDialog(
                                onDismissRequest = { showInstallWebAppDialog = false },
                                title = { androidx.compose.material3.Text("Install Web App") },
                                text = {
                                    androidx.compose.foundation.layout.Column(
                                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                                    ) {
                                        androidx.compose.material3.OutlinedTextField(
                                            value = installName,
                                            onValueChange = { installName = it },
                                            label = { androidx.compose.material3.Text("App name") },
                                            placeholder = { androidx.compose.material3.Text("My Web App") },
                                            singleLine = true,
                                        )
                                        androidx.compose.material3.OutlinedTextField(
                                            value = installUrl,
                                            onValueChange = { installUrl = it },
                                            label = { androidx.compose.material3.Text("Start URL (supports subdomains)") },
                                            placeholder = { androidx.compose.material3.Text("https://sub.example.com") },
                                            singleLine = true,
                                        )
                                    }
                                },
                                confirmButton = {
                                    androidx.compose.material3.TextButton(
                                        enabled = installName.isNotBlank() && installUrl.isNotBlank(),
                                        onClick = {
                                            val finalName = installName.trim()
                                            val finalUrl = FlexNewTabStore.normalizeAddress(installUrl.trim())
                                            customWebAppTitle = finalName
                                            showInstallWebAppDialog = false
                                            viewLifecycleOwner.lifecycleScope.launch {
                                                runCatching {
                                                    components.useCases.webAppUseCases.addToHomescreen(
                                                        overrideBasicShortcutName = finalName,
                                                        forceWebApp = true,
                                                        overrideStartUrl = finalUrl,
                                                    )
                                                }.onSuccess {
                                                    Toast.makeText(
                                                        requireContext(),
                                                        "Installing \"$finalName\" to Home Screen…",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            }
                                        },
                                    ) { androidx.compose.material3.Text("Install") }
                                },
                                dismissButton = {
                                    androidx.compose.material3.TextButton(
                                        onClick = { showInstallWebAppDialog = false },
                                    ) { androidx.compose.material3.Text("Cancel") }
                                },
                            )
                        }

                        if (showRenameWebAppDialog) {
                            val currentLabel = customWebAppTitle.ifBlank { currentTitle.ifBlank { currentUrl } }
                            var renameInput by remember(currentLabel) { mutableStateOf(currentLabel) }
                            FlexAlertDialog(
                                onDismissRequest = { showRenameWebAppDialog = false },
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
                                            customWebAppTitle = renameInput.trim()
                                            showRenameWebAppDialog = false
                                        },
                                    ) { androidx.compose.material3.Text("Save") }
                                },
                                dismissButton = {
                                    androidx.compose.material3.TextButton(
                                        onClick = { showRenameWebAppDialog = false },
                                    ) { androidx.compose.material3.Text("Cancel") }
                                },
                            )
                        }

                        if (desktopControlsVisible && CanoverDesktopControlsBus.activeOverlayId == desktopControlsOverlayId) {
                            DisposableEffect(Unit) {
                                val window = requireActivity().window
                                val previousSoftInputMode = window.attributes.softInputMode
                                window.setSoftInputMode(
                                    android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                                        android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING,
                                )
                                val decorView = window.decorView
                                val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.hideSoftInputFromWindow(decorView.windowToken, 0)
                                onDispose {
                                    window.setSoftInputMode(previousSoftInputMode)
                                }
                            }

                            var activeTouchDownTime by remember { mutableStateOf(0L) }

                            fun dispatchFlexCursorMotion(
                                action: Int,
                                x: Float,
                                y: Float,
                                downTime: Long,
                                isRightClick: Boolean = false,
                            ) {
                                val overlayLoc = IntArray(2)
                                this@apply.getLocationInWindow(overlayLoc)
                                val winX = overlayLoc[0] + x
                                val winY = overlayLoc[1] + y

                                val engineView = paneHostView?.focusedEngineView()
                                val engineLoc = IntArray(2)
                                val inEngine = if (engineView != null && engineView.width > 0 && engineView.height > 0) {
                                    engineView.getLocationInWindow(engineLoc)
                                    winX >= engineLoc[0] &&
                                        winX <= engineLoc[0] + engineView.width &&
                                        winY >= engineLoc[1] &&
                                        winY <= engineLoc[1] + engineView.height
                                } else {
                                    false
                                }

                                val now = SystemClock.uptimeMillis()
                                if (inEngine && engineView != null) {
                                    val tx = winX - engineLoc[0]
                                    val ty = winY - engineLoc[1]
                                    val props = arrayOf(
                                        MotionEvent.PointerProperties().apply {
                                            id = 0
                                            toolType = MotionEvent.TOOL_TYPE_MOUSE
                                        },
                                    )
                                    val coords = arrayOf(
                                        MotionEvent.PointerCoords().apply {
                                            this.x = tx
                                            this.y = ty
                                            pressure = if (action == MotionEvent.ACTION_UP) 0f else 1f
                                        },
                                    )
                                    if (isRightClick) {
                                        val downEv = MotionEvent.obtain(
                                            downTime, now, MotionEvent.ACTION_DOWN, 1, props, coords,
                                            0, MotionEvent.BUTTON_SECONDARY, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
                                        )
                                        val upEv = MotionEvent.obtain(
                                            downTime, now + 15L, MotionEvent.ACTION_UP, 1, props, coords,
                                            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
                                        )
                                        engineView.dispatchTouchEvent(downEv)
                                        engineView.dispatchTouchEvent(upEv)
                                        downEv.recycle()
                                        upEv.recycle()
                                        return
                                    }
                                    val buttonState =
                                        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                                            0
                                        } else {
                                            MotionEvent.BUTTON_PRIMARY
                                        }
                                    val event = MotionEvent.obtain(
                                        downTime, now, action, 1, props, coords,
                                        0, buttonState, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
                                    )
                                    engineView.dispatchTouchEvent(event)
                                    event.recycle()
                                } else {
                                    val event = MotionEvent.obtain(downTime, now, action, winX, winY, 0).apply {
                                        source = InputDevice.SOURCE_TOUCHSCREEN
                                    }
                                    requireActivity().window.decorView.dispatchTouchEvent(event)
                                    event.recycle()
                                }
                            }

                            CanoverDesktopControlsOverlay(
                                bottomToolbarPaddingPx = 0,
                                onCursorTap = { x, y, isRightClick ->
                                    val now = SystemClock.uptimeMillis()
                                    if (isRightClick) {
                                        dispatchFlexCursorMotion(MotionEvent.ACTION_DOWN, x, y, now, isRightClick = true)
                                    } else {
                                        dispatchFlexCursorMotion(MotionEvent.ACTION_DOWN, x, y, now)
                                        dispatchFlexCursorMotion(MotionEvent.ACTION_UP, x, y, now)
                                    }
                                },
                                onCursorTouchDown = { x, y ->
                                    activeTouchDownTime = SystemClock.uptimeMillis()
                                    dispatchFlexCursorMotion(MotionEvent.ACTION_DOWN, x, y, activeTouchDownTime)
                                },
                                onCursorTouchMove = { x, y ->
                                    dispatchFlexCursorMotion(MotionEvent.ACTION_MOVE, x, y, activeTouchDownTime)
                                },
                                onCursorTouchUp = { x, y ->
                                    dispatchFlexCursorMotion(MotionEvent.ACTION_UP, x, y, activeTouchDownTime)
                                },
                                onCursorScroll = { x, y, deltaX, deltaY ->
                                    val target = paneHostView?.focusedEngineView() ?: return@CanoverDesktopControlsOverlay
                                    val overlayLoc = IntArray(2)
                                    this@apply.getLocationInWindow(overlayLoc)
                                    val winX = overlayLoc[0] + x
                                    val winY = overlayLoc[1] + y
                                    val engineLoc = IntArray(2)
                                    target.getLocationInWindow(engineLoc)
                                    val inEngine = winX >= engineLoc[0] &&
                                        winX <= engineLoc[0] + target.width &&
                                        winY >= engineLoc[1] &&
                                        winY <= engineLoc[1] + target.height
                                    if (!inEngine) return@CanoverDesktopControlsOverlay
                                    val now = SystemClock.uptimeMillis()
                                    val props = arrayOf(
                                        MotionEvent.PointerProperties().apply {
                                            id = 0
                                            toolType = MotionEvent.TOOL_TYPE_MOUSE
                                        },
                                    )
                                    val coords = arrayOf(
                                        MotionEvent.PointerCoords().apply {
                                            this.x = winX - engineLoc[0]
                                            this.y = winY - engineLoc[1]
                                            setAxisValue(MotionEvent.AXIS_HSCROLL, -deltaX / 24f)
                                            setAxisValue(MotionEvent.AXIS_VSCROLL, deltaY / 24f)
                                        },
                                    )
                                    val scroll = MotionEvent.obtain(
                                        now, now, MotionEvent.ACTION_SCROLL, 1, props, coords,
                                        0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
                                    )
                                    target.dispatchGenericMotionEvent(scroll)
                                    scroll.recycle()
                                },
                                onDispatchKey = { keyCode, metaState ->
                                    val target = paneHostView?.focusedEngineView() ?: requireActivity().window.decorView
                                    val now = SystemClock.uptimeMillis()
                                    if (!target.hasFocus()) {
                                        target.requestFocus()
                                    }
                                    target.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState))
                                    target.dispatchKeyEvent(KeyEvent(now, now + 10L, KeyEvent.ACTION_UP, keyCode, 0, metaState))
                                    val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                    imm?.hideSoftInputFromWindow(target.windowToken, 0)
                                },
                                onClose = { desktopControlsVisible = false },
                            )
                        }

                        if (showCommandPalette) {
                            val paletteCommands = listOf(
                                FlexCommand("new_tab", "New tab", "Ctrl+T", "tab") {
                                    createRealNewTab(url = "about:blank", openInSplit = false)
                                },
                                FlexCommand("split_pane", "Split pane", "Ctrl+\\", "split pane") {
                                    createRealNewTab(url = "about:blank", openInSplit = true)
                                },
                                FlexCommand("swap_panes", "Swap panes", "", "swap reorder") {
                                    controller.swapPanes()
                                },
                                FlexCommand("devtools", "Open Web DevTools (Konsole)", "", "devtools console inspect") {
                                    showDevTools = true
                                },
                                FlexCommand("ctrl_controls", "Toggle Desktop Controls (Ctrl)", "", "keyboard trackpad mouse") {
                                    CanoverDesktopControlsBus.requestToggle()
                                },
                                FlexCommand("bookmarks_panel", "Open Bookmarks panel", "Ctrl+B", "library bookmarks") {
                                    activePanel = FlexPanelType.BOOKMARKS
                                    panelVisible = true
                                    flexPrefs.activePanel = activePanel
                                    flexPrefs.panelVisible = true
                                },
                                FlexCommand("history_panel", "Open History panel", "Ctrl+H", "library history") {
                                    activePanel = FlexPanelType.HISTORY
                                    panelVisible = true
                                    flexPrefs.activePanel = activePanel
                                    flexPrefs.panelVisible = true
                                },
                                FlexCommand("workspaces_panel", "Toggle Workspaces panel", "", "workspaces tabs") {
                                    activePanel = FlexPanelType.WORKSPACES
                                    panelVisible = !panelVisible
                                    flexPrefs.activePanel = activePanel
                                    flexPrefs.panelVisible = panelVisible
                                },
                                FlexCommand("address_bar", "Show address bar", "Ctrl+L", "url search") {
                                    addressBarExpanded = true
                                },
                                FlexCommand("customize_sidebar", "Customize sidebar (Left / Right / Auto-hide)", "", "sidebar rail") {
                                    showCustomizeDialog = true
                                },
                                FlexCommand("kustom_themes", "Kustom themes", "", "theme colors texture") {
                                    showKustomThemes = true
                                },
                                FlexCommand("userscripts", "Userscripts manager", "", "javascript script") {
                                    findNavController().navigate(R.id.flexUserscriptsFragment)
                                },
                                FlexCommand("new_workspace", "Create workspace", "", "workspace") {
                                    showCreateWorkspaceDialog = true
                                },
                            )
                            FlexCommandPalette(
                                commands = paletteCommands,
                                onDismiss = { showCommandPalette = false },
                            )
                        }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        paneHostView?.start()
    }

    override fun onStop() {
        paneHostView?.stop()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        focusController?.state?.let { FlexSplitState.writeToBundle(it, outState) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        focusController?.onWindowWidthChanged(newConfig.screenWidthDp)
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        focusController?.collapseForLowMemory()
    }

    override fun onDestroyView() {
        paneHostView?.releaseAll()
        paneHostView = null
        focusController = null
        super.onDestroyView()
    }

    companion object {
        const val ARG_WORKSPACE_ID = "workspaceId"
        const val DEFAULT_WORKSPACE_NAME = "Default"
    }
}
