/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mozilla.fenix.R
import org.mozilla.fenix.flex.data.FlexNewTabShortcut
import org.mozilla.fenix.flex.data.FlexNewTabStore
import org.mozilla.fenix.flex.data.FlexNewTabWallpaper
import org.mozilla.fenix.flex.data.FlexPanelType
import org.mozilla.fenix.flex.data.FlexSidebarItem
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.data.FlexWallpaperFitMode
import org.mozilla.fenix.flex.data.FlexWallpaperType
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.theme.LocalFlexKustomCornerRadius
import org.mozilla.fenix.utils.isPhoneFormFactor

/**
 * Full desktop-oriented multi-pane workspace shell for Canover Flex.
 *
 * Layout respects [sidebarSide] (`LEFT` default / `RIGHT`) and optional [autoHideSidebar]:
 * - Top tab bar shows ONLY the selected workspace's tabs + `+` new tab button.
 * - Compact `v` handle reveals the compact floating address bar pill.
 * - Real New Tab start page renders when `tabs.isEmpty()` or `currentUrl == "about:blank"`.
 */
@Suppress("LongParameterList")
@Composable
fun FlexWorkspaceScreen(
    workspaces: List<FlexWorkspace>,
    activeWorkspaceId: String?,
    tabs: List<FlexTabUiItem>,
    currentUrl: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    sidebarSide: FlexSidebarSide,
    sidebarItems: List<FlexSidebarItem>,
    autoHideSidebar: Boolean = false,
    railWidth: Dp = 60.dp,
    panelVisible: Boolean,
    activePanel: FlexPanelType,
    panelWidth: Dp = 280.dp,
    addressBarExpanded: Boolean,
    onToggleAddressBar: (Boolean) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    bookmarks: List<FlexBookmarkItem> = emptyList(),
    history: List<FlexHistoryItem> = emptyList(),
    onResizePanelWidth: (deltaDp: Int) -> Unit = {},
    onReorderWorkspace: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onOpenUrlInNewPane: (String) -> Unit = {},
    onSelectPanel: (FlexPanelType) -> Unit,
    onClosePanel: () -> Unit,
    onSelectWorkspace: (String) -> Unit,
    onPickWorkspaceIcon: (workspaceId: String, iconKey: String?) -> Unit = { _, _ -> },
    onCreateWorkspace: () -> Unit,
    onDeleteWorkspace: (String) -> Unit,
    sidebarCallbacks: FlexSidebarCallbacks,
    browserContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    backgroundTextureModifier: Modifier = Modifier,
    newTabShortcuts: List<FlexNewTabShortcut> = emptyList(),
    newTabWallpaper: FlexNewTabWallpaper = FlexNewTabWallpaper(),
    onAddNewTabShortcut: (name: String, url: String, icon: String) -> Unit = { _, _, _ -> },
    onDeleteNewTabShortcut: (String) -> Unit = {},
    pendingShortcutIconPath: String = "",
    onPickShortcutIcon: () -> Unit = {},
    onClearPendingShortcutIcon: () -> Unit = {},
    onPickPhotoWallpaper: () -> Unit = {},
    onSetWebWallpaper: (url: String, zoom: Float, offsetX: Float, offsetY: Float, fitMode: FlexWallpaperFitMode) -> Unit = { _, _, _, _, _ -> },
    onUpdateWallpaperFraming: (zoom: Float, offsetX: Float, offsetY: Float, fitMode: FlexWallpaperFitMode) -> Unit = { _, _, _, _ -> },
    onClearWallpaper: () -> Unit = {},
    workspacesDropdownOpen: Boolean = false,
    workspaceIcons: Map<String, String> = emptyMap(),
    onDismissWorkspacesDropdown: () -> Unit = {},
    onOpenChangeWorkspaces: () -> Unit = {},
    visiblePaneCount: Int = 1,
    webAppModeActive: Boolean = false,
    fastActionEnabled: Boolean = true,
    fastActionSide: org.mozilla.fenix.flex.data.FlexFastActionSide = org.mozilla.fenix.flex.data.FlexFastActionSide.MIDDLE,
    fastActionBolt: Boolean = false,
    fastActionTap: org.mozilla.fenix.flex.data.FlexFastActionTap = org.mozilla.fenix.flex.data.FlexFastActionTap.RECENT,
    onFastActionTabs: () -> Unit = {},
    fastActionSelectedTabId: String? = null,
    webAppTitle: String = "",
    onWebAppHome: () -> Unit = {},
    onRenameWebApp: (() -> Unit)? = null,
    onInstallPwa: (() -> Unit)? = null,
    onExitWebApp: () -> Unit = {},
) {
    val isSecureHttps = currentUrl.startsWith("https://", ignoreCase = true)
    var sidebarRevealed by remember(autoHideSidebar) { mutableStateOf(!autoHideSidebar) }
    val showSidebar = !autoHideSidebar || sidebarRevealed

    val wrappedCallbacks = remember(sidebarCallbacks, autoHideSidebar) {
        if (!autoHideSidebar) {
            sidebarCallbacks
        } else {
            sidebarCallbacks.copy(
                onReload = { sidebarCallbacks.onReload(); sidebarRevealed = false },
                onBack = { sidebarCallbacks.onBack(); sidebarRevealed = false },
                onForward = { sidebarCallbacks.onForward(); sidebarRevealed = false },
                onDevTools = { sidebarCallbacks.onDevTools(); sidebarRevealed = false },
                onCtrlControls = { sidebarCallbacks.onCtrlControls(); sidebarRevealed = false },
                onWebApp = { sidebarCallbacks.onWebApp(); sidebarRevealed = false },
                onHistory = { sidebarCallbacks.onHistory(); sidebarRevealed = false },
                onWorkspaces = { sidebarCallbacks.onWorkspaces(); sidebarRevealed = false },
                onBookmarks = { sidebarCallbacks.onBookmarks(); sidebarRevealed = false },
                onSettings = { sidebarCallbacks.onSettings(); sidebarRevealed = false },
                onExtensions = { sidebarCallbacks.onExtensions(); sidebarRevealed = false },
                onSecurityInfo = { sidebarCallbacks.onSecurityInfo(); sidebarRevealed = false },
                onOpenWebsite = { sidebarCallbacks.onOpenWebsite(it); sidebarRevealed = false },
                onOpenExtension = { sidebarCallbacks.onOpenExtension(it); sidebarRevealed = false },
                onMainMenu = { sidebarCallbacks.onMainMenu(); sidebarRevealed = false },
            )
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("flex_workspace_screen"),
    ) {
        // Phone form factor: stable device-class check (smallest width), so
        // rotating or resizing a window does not flip layouts.
        val phoneContext = LocalContext.current
        val isPhone = remember(phoneContext) { phoneContext.isPhoneFormFactor() }
        Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(backgroundTextureModifier),
        ) {
            if (!webAppModeActive && !isPhone && sidebarSide == FlexSidebarSide.LEFT) {
                if (showSidebar) {
                    FlexSidebarRail(
                        items = sidebarItems,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        isSecureHttps = isSecureHttps,
                        railWidth = railWidth,
                        callbacks = wrappedCallbacks,
                        activeWorkspaceIconKey = activeWorkspaceId?.let { workspaceIcons[it] },
                    )
                } else {
                    SidebarRevealEdge(
                        direction = ChevronDirection.RIGHT,
                        onReveal = { sidebarRevealed = true },
                    )
                }
                if (panelVisible) {
                    FlexPanelHost(
                        activePanel = activePanel,
                        workspaces = workspaces,
                        activeWorkspaceId = activeWorkspaceId,
                        activeWorkspaceTabs = tabs,
                        workspaceIcons = workspaceIcons,
                        bookmarks = bookmarks,
                        history = history,
                        panelWidth = panelWidth,
                        onResizePanelWidth = onResizePanelWidth,
                        onSelectPanel = onSelectPanel,
                        onSelectWorkspace = onSelectWorkspace,
                        onPickWorkspaceIcon = onPickWorkspaceIcon,
                        onCreateWorkspace = onCreateWorkspace,
                        onDeleteWorkspace = onDeleteWorkspace,
                        onReorderWorkspace = onReorderWorkspace,
                        onSelectTab = onSelectTab,
                        onCloseTab = onCloseTab,
                        onOpenUrlInFocusedPane = onSubmitUrl,
                        onOpenUrlInNewPane = onOpenUrlInNewPane,
                        onClosePanel = onClosePanel,
                    )
                }
            }

            // Main desktop browsing column: curved top tabs + compact floating address bar + live canvas
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    // Edge-to-edge: keep the top tab strip below the status bar so it stays tappable.
                    .statusBarsPadding()
                    .testTag("flex_workspace_canvas_column"),
            ) {
                if (webAppModeActive) {
                    FlexWebAppTopBar(
                        title = webAppTitle.ifBlank { currentUrl },
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        onBack = sidebarCallbacks.onBack,
                        onForward = sidebarCallbacks.onForward,
                        onHome = onWebAppHome,
                        onReload = sidebarCallbacks.onReload,
                        onCtrlControls = sidebarCallbacks.onCtrlControls,
                        onRenameTitle = onRenameWebApp,
                        onInstallPwa = onInstallPwa,
                        onExitWebApp = onExitWebApp,
                    )
                } else {
                    FlexTopTabStrip(
                        tabs = tabs,
                        onSelectTab = onSelectTab,
                        onCloseTab = onCloseTab,
                        onNewTab = onNewTab,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(bottom = if (!webAppModeActive && isPhone) 64.dp else 0.dp),
                ) {
                    // Keep browserContent mounted underneath so GeckoView / SessionFeature stays attached
                    // and loads immediately when navigating from the New Tab start page or toggling Web App mode.
                    browserContent()

                    // Never cover an active multi-pane split or Web App mode with the full-screen New Tab page;
                    // blank split panes render their own inline search/address bar inside FlexPaneHostView.
                    val isNewTabSurface = !webAppModeActive && visiblePaneCount <= 1 &&
                        (tabs.isEmpty() || currentUrl.isBlank() || currentUrl == "about:blank")
                    if (isNewTabSurface) {
                        FlexNewTabStartPage(
                            onSubmitQuery = onSubmitUrl,
                            shortcuts = newTabShortcuts,
                            wallpaper = newTabWallpaper,
                            onAddShortcut = onAddNewTabShortcut,
                            onDeleteShortcut = onDeleteNewTabShortcut,
                            pendingShortcutIconPath = pendingShortcutIconPath,
                            onPickShortcutIcon = onPickShortcutIcon,
                            onClearPendingShortcutIcon = onClearPendingShortcutIcon,
                            onPickPhotoWallpaper = onPickPhotoWallpaper,
                            onSetWebWallpaper = onSetWebWallpaper,
                            onUpdateWallpaperFraming = onUpdateWallpaperFraming,
                            onClearWallpaper = onClearWallpaper,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                        )
                    }

                    // Compact `v` handle / floating rounded-bottom address pill (hidden in Web App mode)
                    if (!webAppModeActive) {
                        FlexAutoHideAddressBar(
                            currentUrl = currentUrl,
                            isExpanded = addressBarExpanded || isPhone,
                            phoneMode = isPhone,
                            onToggleExpanded = onToggleAddressBar,
                            onSubmitUrl = onSubmitUrl,
                            modifier = Modifier.align(Alignment.TopStart),
                        )
                    }

                    if (!webAppModeActive && !isPhone) {
                        FlexFastActionButton(
                            enabled = fastActionEnabled,
                            side = fastActionSide,
                            bolt = fastActionBolt,
                            tapMode = fastActionTap,
                            tabs = tabs,
                            selectedTabId = fastActionSelectedTabId ?: tabs.firstOrNull { it.isSelected }?.id,
                            onSwitchTab = onSelectTab,
                            onNewTab = onNewTab,
                            onOpenTabs = onFastActionTabs,
                            onOpenSettings = sidebarCallbacks.onSettings,
                            onReload = sidebarCallbacks.onReload,
                            onOpenMore = sidebarCallbacks.onMainMenu,
                        )
                    }
                }
            }

            if (!webAppModeActive && !isPhone && sidebarSide == FlexSidebarSide.RIGHT) {
                if (panelVisible) {
                    FlexPanelHost(
                        activePanel = activePanel,
                        workspaces = workspaces,
                        activeWorkspaceId = activeWorkspaceId,
                        activeWorkspaceTabs = tabs,
                        workspaceIcons = workspaceIcons,
                        bookmarks = bookmarks,
                        history = history,
                        panelWidth = panelWidth,
                        onResizePanelWidth = onResizePanelWidth,
                        onSelectPanel = onSelectPanel,
                        onSelectWorkspace = onSelectWorkspace,
                        onPickWorkspaceIcon = onPickWorkspaceIcon,
                        onCreateWorkspace = onCreateWorkspace,
                        onDeleteWorkspace = onDeleteWorkspace,
                        onReorderWorkspace = onReorderWorkspace,
                        onSelectTab = onSelectTab,
                        onCloseTab = onCloseTab,
                        onOpenUrlInFocusedPane = onSubmitUrl,
                        onOpenUrlInNewPane = onOpenUrlInNewPane,
                        onClosePanel = onClosePanel,
                    )
                }
                if (showSidebar) {
                    FlexSidebarRail(
                        items = sidebarItems,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        isSecureHttps = isSecureHttps,
                        railWidth = railWidth,
                        callbacks = wrappedCallbacks,
                        activeWorkspaceIconKey = activeWorkspaceId?.let { workspaceIcons[it] },
                    )
                } else {
                    SidebarRevealEdge(
                        direction = ChevronDirection.LEFT,
                        onReveal = { sidebarRevealed = true },
                    )
                }
            }
        }

        if (!webAppModeActive && isPhone) {
            data class PhoneBarAction(
                val tag: String,
                val labelRes: Int,
                val enabled: Boolean = true,
                val icon: @Composable (Color) -> Unit,
                val onClick: () -> Unit,
            )
            val phoneActions = listOf(
                PhoneBarAction("flex_phone_bar_back", R.string.flex_sidebar_back, canGoBack, { tint -> FlexChevronIcon(tint = tint, direction = ChevronDirection.LEFT, modifier = Modifier.size(18.dp)) }) { wrappedCallbacks.onBack() },
                PhoneBarAction("flex_phone_bar_forward", R.string.flex_sidebar_forward, canGoForward, { tint -> FlexChevronIcon(tint = tint, direction = ChevronDirection.RIGHT, modifier = Modifier.size(18.dp)) }) { wrappedCallbacks.onForward() },
                PhoneBarAction("flex_phone_bar_reload", R.string.flex_phone_bar_reload, true, { tint -> FlexReloadIcon(tint = tint, modifier = Modifier.size(18.dp)) }) { wrappedCallbacks.onReload() },
                PhoneBarAction("flex_phone_bar_bookmarks", R.string.flex_sidebar_bookmarks, true, { tint -> FlexBookmarksIcon(tint = tint, modifier = Modifier.size(18.dp)) }) { wrappedCallbacks.onBookmarks() },
                PhoneBarAction("flex_phone_bar_tabs", R.string.flex_fast_action_tabs, true, { tint -> FlexPhoneTabsIcon(tint = tint, modifier = Modifier.size(18.dp)) }) { onFastActionTabs() },
                PhoneBarAction("flex_phone_bar_workspaces", R.string.flex_sidebar_workspaces, true, { tint ->
                    FlexWorkspaceAssignedIcon(
                        iconKey = activeWorkspaceId?.let { workspaceIcons[it] },
                        contentDescription = null,
                        size = 18.dp,
                        surfaceColor = MaterialTheme.colorScheme.surfaceContainer,
                        fallbackTint = tint,
                    )
                }) { wrappedCallbacks.onWorkspaces() },
                PhoneBarAction("flex_phone_bar_settings", R.string.flex_sidebar_settings, true, { tint -> FlexSettingsGearIcon(tint = tint, modifier = Modifier.size(18.dp)) }) { wrappedCallbacks.onSettings() },
                PhoneBarAction("flex_phone_bar_menu", R.string.flex_phone_bar_menu, true, { tint -> FlexHamburgerMenuIcon(tint = tint, modifier = Modifier.size(18.dp)) }) { wrappedCallbacks.onMainMenu() },
            )
            Column(
                modifier = Modifier.fillMaxSize().testTag("flex_phone_layout"),
            ) {
                Spacer(Modifier.weight(1f))
                // Phone-optimised bar: navigation + key Flex actions.
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_phone_bottom_bar"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 2.dp, vertical = 6.dp),
                    ) {
                        phoneActions.forEach { action ->
                            val label = stringResource(action.labelRes)
                            val tint = if (action.enabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        enabled = action.enabled,
                                        role = Role.Button,
                                        onClick = action.onClick,
                                    )
                                    .semantics { contentDescription = label }
                                    .testTag(action.tag)
                                    .padding(horizontal = 1.dp, vertical = 4.dp),
                            ) {
                                action.icon(tint)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp,
                                        letterSpacing = (-0.3).sp,
                                    ),
                                    color = tint,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
            if (panelVisible) {
                // Phone panel: overlay capped so the page stays usable; close returns to the page.
                FlexPanelHost(
                    activePanel = activePanel,
                    workspaces = workspaces,
                    activeWorkspaceId = activeWorkspaceId,
                    activeWorkspaceTabs = tabs,
                    workspaceIcons = workspaceIcons,
                    bookmarks = bookmarks,
                    history = history,
                    panelWidth = ((LocalConfiguration.current.screenWidthDp * 0.85f).toInt().coerceIn(240, 360)).dp,
                    onResizePanelWidth = onResizePanelWidth,
                    onSelectPanel = onSelectPanel,
                    onSelectWorkspace = onSelectWorkspace,
                    onPickWorkspaceIcon = onPickWorkspaceIcon,
                    onCreateWorkspace = onCreateWorkspace,
                    onDeleteWorkspace = onDeleteWorkspace,
                    onReorderWorkspace = onReorderWorkspace,
                    onSelectTab = onSelectTab,
                    onCloseTab = onCloseTab,
                    onOpenUrlInFocusedPane = onSubmitUrl,
                    onOpenUrlInNewPane = onOpenUrlInNewPane,
                    onClosePanel = onClosePanel,
                    modifier = Modifier
                        .statusBarsPadding()
                        .align(Alignment.TopStart),
                )
            }
        }

        if (!webAppModeActive && workspacesDropdownOpen) {
            FlexWorkspacesDropdown(
                workspaces = workspaces,
                activeWorkspaceId = activeWorkspaceId,
                workspaceIcons = workspaceIcons,
                railWidth = railWidth,
                onSelectWorkspace = onSelectWorkspace,
                onOpenChangeWorkspaces = onOpenChangeWorkspaces,
                onDismiss = onDismissWorkspacesDropdown,
                modifier = Modifier.align(
                    if (sidebarSide == FlexSidebarSide.LEFT) Alignment.TopStart else Alignment.TopEnd,
                ),
            )
        }
        }
    }
}

@Composable
private fun SidebarRevealEdge(
    direction: ChevronDirection,
    onReveal: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(18.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f))
            .clickable(role = Role.Button, onClick = onReveal)
            .semantics { contentDescription = "Show sidebar" }
            .testTag("flex_sidebar_reveal_edge"),
    ) {
        FlexChevronIcon(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            direction = direction,
        )
    }
}

/**
 * Genuine Canover Flex New Tab start page with search, customizable shortcuts
 * (supporting public URLs and local addresses like `localhost:3000` / `192.168.1.50:8855`),
 * and optional wallpaper from device Photos or a web URL.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlexNewTabStartPage(
    onSubmitQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
    shortcuts: List<FlexNewTabShortcut> = emptyList(),
    wallpaper: FlexNewTabWallpaper = FlexNewTabWallpaper(),
    onAddShortcut: (name: String, url: String, icon: String) -> Unit = { _, _, _ -> },
    onDeleteShortcut: (String) -> Unit = {},
    pendingShortcutIconPath: String = "",
    onPickShortcutIcon: () -> Unit = {},
    onClearPendingShortcutIcon: () -> Unit = {},
    onPickPhotoWallpaper: () -> Unit = {},
    onSetWebWallpaper: (url: String, zoom: Float, offsetX: Float, offsetY: Float, fitMode: FlexWallpaperFitMode) -> Unit = { _, _, _, _, _ -> },
    onUpdateWallpaperFraming: (zoom: Float, offsetX: Float, offsetY: Float, fitMode: FlexWallpaperFitMode) -> Unit = { _, _, _, _ -> },
    onClearWallpaper: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    val searchCornerRadius = LocalFlexKustomCornerRadius.current ?: 24.dp
    val tileCornerRadius = LocalFlexKustomCornerRadius.current ?: 16.dp
    val safeWallpaper = remember(wallpaper) { wallpaper.sanitized() }

    var wallpaperBitmap by remember(safeWallpaper.type, safeWallpaper.value, safeWallpaper.updatedAtMs) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var wallpaperLoadError by remember(safeWallpaper.type, safeWallpaper.value, safeWallpaper.updatedAtMs) {
        mutableStateOf(false)
    }
    LaunchedEffect(safeWallpaper.type, safeWallpaper.value, safeWallpaper.updatedAtMs) {
        wallpaperLoadError = false
        val loaded = when {
            !safeWallpaper.isSet -> null
            safeWallpaper.type == FlexWallpaperType.LOCAL_FILE -> withContext(Dispatchers.IO) {
                FlexNewTabStore.loadLocalWallpaperBitmap(safeWallpaper.value)?.asImageBitmap()
            }
            safeWallpaper.type == FlexWallpaperType.WEB_URL -> withContext(Dispatchers.IO) {
                FlexNewTabStore.loadWebWallpaperBitmap(safeWallpaper.value)?.asImageBitmap()
            }
            else -> null
        }
        wallpaperBitmap = loaded
        wallpaperLoadError = safeWallpaper.type == FlexWallpaperType.WEB_URL &&
            safeWallpaper.value.isNotBlank() &&
            loaded == null
    }

    val hasWallpaperImage = wallpaperBitmap != null
    val titleColor = if (hasWallpaperImage) Color.White else MaterialTheme.colorScheme.onBackground
    val subtitleColor = if (hasWallpaperImage) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { containerSize = it }
            .testTag("flex_new_tab_page"),
    ) {
        wallpaperBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = "New tab wallpaper",
                contentScale = if (safeWallpaper.fitMode == FlexWallpaperFitMode.FIT) {
                    ContentScale.Fit
                } else {
                    ContentScale.Crop
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = safeWallpaper.zoom
                        scaleY = safeWallpaper.zoom
                        translationX = safeWallpaper.offsetX * containerSize.width
                        translationY = safeWallpaper.offsetY * containerSize.height
                    }
                    .testTag("flex_newtab_wallpaper_image"),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.30f)),
            )
        }

        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
        ) {
            Text(
                text = stringResource(R.string.flex_home_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
            )
            Text(
                text = stringResource(R.string.flex_empty_pane_body),
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
            )
            Surface(
                shape = RoundedCornerShape(searchCornerRadius),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (hasWallpaperImage) 0.90f else 1f),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.flex_home_search_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(searchCornerRadius),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (query.isNotBlank()) {
                                onSubmitQuery(query.trim())
                                query = ""
                            }
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_new_tab_search_input"),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Customizable shortcuts grid + "+ Add" tile
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .testTag("flex_newtab_shortcuts_grid"),
            ) {
                shortcuts.forEach { shortcut ->
                    FlexShortcutTile(
                        shortcut = shortcut,
                        cornerRadius = tileCornerRadius,
                        onOpen = { onSubmitQuery(shortcut.url) },
                        onDelete = { onDeleteShortcut(shortcut.id) },
                    )
                }

                // "+ Add shortcut" tile
                Surface(
                    shape = RoundedCornerShape(tileCornerRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (hasWallpaperImage) 0.85f else 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(88.dp)
                        .clip(RoundedCornerShape(tileCornerRadius))
                        .clickable(role = Role.Button) { showAddShortcutDialog = true }
                        .testTag("flex_newtab_add_shortcut"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Bottom-right Wallpaper picker trigger
        Surface(
            shape = RoundedCornerShape(tileCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .clip(RoundedCornerShape(tileCornerRadius))
                .clickable(role = Role.Button) { showWallpaperDialog = true }
                .testTag("flex_newtab_wallpaper_button"),
        ) {
            Text(
                text = if (wallpaperLoadError) "Wallpaper (load failed)" else "Wallpaper",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    if (showAddShortcutDialog) {
        FlexAddShortcutDialog(
            uploadedIconPath = pendingShortcutIconPath,
            onUploadIcon = onPickShortcutIcon,
            onClearUploadedIcon = onClearPendingShortcutIcon,
            onConfirm = { name, url, iconPath ->
                onAddShortcut(name, url, iconPath)
                onClearPendingShortcutIcon()
                showAddShortcutDialog = false
            },
            onDismiss = {
                onClearPendingShortcutIcon()
                showAddShortcutDialog = false
            },
        )
    }

    if (showWallpaperDialog) {
        FlexWallpaperDialog(
            currentWallpaper = safeWallpaper,
            onPickPhoto = {
                // Keep dialog open so the user can immediately zoom/position/crop their uploaded photo
                onPickPhotoWallpaper()
            },
            onApplyWebUrl = { url, zoom, offsetX, offsetY, fitMode ->
                onSetWebWallpaper(url, zoom, offsetX, offsetY, fitMode)
                showWallpaperDialog = false
            },
            onSaveFraming = { zoom, offsetX, offsetY, fitMode ->
                onUpdateWallpaperFraming(zoom, offsetX, offsetY, fitMode)
                showWallpaperDialog = false
            },
            onClear = {
                onClearWallpaper()
                showWallpaperDialog = false
            },
            onDismiss = { showWallpaperDialog = false },
        )
    }
}

@Composable
private fun FlexShortcutTile(
    shortcut: FlexNewTabShortcut,
    cornerRadius: Dp,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val isLocalFile = shortcut.icon.startsWith("/")
    val isIconUrl = shortcut.icon.startsWith("http://", ignoreCase = true) ||
        shortcut.icon.startsWith("https://", ignoreCase = true)
    var iconBitmap by remember(shortcut.icon, shortcut.url) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(shortcut.icon, shortcut.url) {
        iconBitmap = withContext(Dispatchers.IO) {
            when {
                isLocalFile -> runCatching {
                    BitmapFactory.decodeFile(shortcut.icon)?.asImageBitmap()
                }.getOrNull()
                isIconUrl -> runCatching {
                    URL(shortcut.icon).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                }.getOrNull()
                shortcut.icon.isBlank() -> FlexNewTabStore.loadFaviconBitmap(shortcut.url)?.asImageBitmap()
                else -> null
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(role = Role.Button, onClick = onOpen)
            .testTag("flex_shortcut_${shortcut.id}"),
    ) {
        Box {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    val bmp = iconBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = shortcut.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val badgeText = when {
                            shortcut.icon.isNotBlank() && !isIconUrl && !isLocalFile -> shortcut.icon.take(2)
                            else -> shortcut.name.take(2).uppercase().ifBlank { "S" }
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = shortcut.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    .clickable(role = Role.Button, onClick = onDelete)
                    .semantics { contentDescription = "Remove ${shortcut.name}" }
                    .testTag("flex_shortcut_delete_${shortcut.id}"),
            ) {
                Text(
                    text = "×",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FlexAddShortcutDialog(
    uploadedIconPath: String,
    onUploadIcon: () -> Unit,
    onClearUploadedIcon: () -> Unit,
    onConfirm: (name: String, url: String, iconPath: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var previewBitmap by remember(uploadedIconPath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uploadedIconPath) {
        previewBitmap = if (uploadedIconPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(uploadedIconPath)?.asImageBitmap() }.getOrNull()
            }
        } else {
            null
        }
    }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add shortcut") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("flex_add_shortcut_dialog"),
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Site address") },
                    placeholder = { Text("https://example.com or 192.168.1.50:8855") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_shortcut_url_input"),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Local Server") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_shortcut_name_input"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = "Uploaded shortcut icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .testTag("flex_shortcut_icon_preview"),
                        )
                    }
                    OutlinedButton(
                        onClick = onUploadIcon,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("flex_shortcut_upload_icon"),
                    ) {
                        Text(if (uploadedIconPath.isNotBlank()) "Change icon" else "Upload icon (optional)")
                    }
                    if (uploadedIconPath.isNotBlank()) {
                        TextButton(
                            onClick = onClearUploadedIcon,
                            modifier = Modifier.testTag("flex_shortcut_clear_icon"),
                        ) { Text("Clear") }
                    }
                }
                Text(
                    text = "Leave empty to fetch the site's favicon automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = url.isNotBlank(),
                onClick = { onConfirm(name, url, uploadedIconPath) },
                modifier = Modifier.testTag("flex_shortcut_confirm"),
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun FlexWallpaperDialog(
    currentWallpaper: FlexNewTabWallpaper,
    onPickPhoto: () -> Unit,
    onApplyWebUrl: (url: String, zoom: Float, offsetX: Float, offsetY: Float, fitMode: FlexWallpaperFitMode) -> Unit,
    onSaveFraming: (zoom: Float, offsetX: Float, offsetY: Float, fitMode: FlexWallpaperFitMode) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var webUrl by remember(currentWallpaper.type, currentWallpaper.value) {
        mutableStateOf(
            if (currentWallpaper.type == FlexWallpaperType.WEB_URL) currentWallpaper.value else "",
        )
    }
    var previewWebUrl by remember(currentWallpaper.type, currentWallpaper.value) {
        mutableStateOf(
            if (currentWallpaper.type == FlexWallpaperType.WEB_URL) currentWallpaper.value else "",
        )
    }
    var zoom by remember(currentWallpaper.type, currentWallpaper.value, currentWallpaper.updatedAtMs) {
        mutableStateOf(currentWallpaper.zoom)
    }
    var offsetX by remember(currentWallpaper.type, currentWallpaper.value, currentWallpaper.updatedAtMs) {
        mutableStateOf(currentWallpaper.offsetX)
    }
    var offsetY by remember(currentWallpaper.type, currentWallpaper.value, currentWallpaper.updatedAtMs) {
        mutableStateOf(currentWallpaper.offsetY)
    }
    var fitMode by remember(currentWallpaper.type, currentWallpaper.value, currentWallpaper.updatedAtMs) {
        mutableStateOf(currentWallpaper.fitMode)
    }

    val showingWebPreview = previewWebUrl.isNotBlank()
    val showingLocalPreview = !showingWebPreview && currentWallpaper.type == FlexWallpaperType.LOCAL_FILE && currentWallpaper.isSet
    var previewBitmap by remember(previewWebUrl, currentWallpaper.type, currentWallpaper.value, currentWallpaper.updatedAtMs) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var previewLoading by remember { mutableStateOf(false) }
    var previewFailed by remember { mutableStateOf(false) }

    LaunchedEffect(previewWebUrl, currentWallpaper.type, currentWallpaper.value, currentWallpaper.updatedAtMs) {
        previewFailed = false
        if (showingWebPreview) {
            previewLoading = true
            val bmp = withContext(Dispatchers.IO) {
                FlexNewTabStore.loadWebWallpaperBitmap(previewWebUrl)?.asImageBitmap()
            }
            previewBitmap = bmp
            previewLoading = false
            previewFailed = bmp == null
        } else if (showingLocalPreview) {
            previewLoading = true
            val bmp = withContext(Dispatchers.IO) {
                FlexNewTabStore.loadLocalWallpaperBitmap(currentWallpaper.value)?.asImageBitmap()
            }
            previewBitmap = bmp
            previewLoading = false
            previewFailed = bmp == null
        } else {
            previewBitmap = null
            previewLoading = false
        }
    }

    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Tab wallpaper") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("flex_wallpaper_dialog"),
            ) {
                OutlinedButton(
                    onClick = {
                        previewWebUrl = ""
                        onPickPhoto()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_wallpaper_pick_photo"),
                ) {
                    Text("Choose from Photos")
                }
                OutlinedTextField(
                    value = webUrl,
                    onValueChange = { webUrl = it },
                    label = { Text("Wallpaper web address (URL)") },
                    placeholder = { Text("https://images.example.com/bg.jpg") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_wallpaper_url_input"),
                )
                OutlinedButton(
                    enabled = webUrl.isNotBlank(),
                    onClick = {
                        previewWebUrl = webUrl.trim()
                        zoom = 1f
                        offsetX = 0f
                        offsetY = 0f
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_wallpaper_preview_url"),
                ) {
                    Text("Load web wallpaper preview")
                }

                if (previewLoading) {
                    Text(
                        text = "Loading wallpaper preview…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (previewFailed) {
                    Text(
                        text = "Could not load image from that URL. Try a direct image link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (previewBitmap != null || showingLocalPreview || showingWebPreview) {
                    Text(
                        text = "Pinch or use slider to zoom, drag to position & crop",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clipToBounds()
                            .background(Color.Black.copy(alpha = 0.85f))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .onSizeChanged { previewBoxSize = it }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoomChange, _ ->
                                    zoom = (zoom * zoomChange).coerceIn(
                                        FlexNewTabWallpaper.MIN_WALLPAPER_ZOOM,
                                        FlexNewTabWallpaper.MAX_WALLPAPER_ZOOM,
                                    )
                                    if (previewBoxSize.width > 0 && previewBoxSize.height > 0) {
                                        offsetX = (offsetX + pan.x / previewBoxSize.width.toFloat())
                                            .coerceIn(-1f, 1f)
                                        offsetY = (offsetY + pan.y / previewBoxSize.height.toFloat())
                                            .coerceIn(-1f, 1f)
                                    }
                                }
                            }
                            .testTag("flex_wallpaper_crop_preview"),
                    ) {
                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = "Wallpaper crop preview",
                                contentScale = if (fitMode == FlexWallpaperFitMode.FIT) {
                                    ContentScale.Fit
                                } else {
                                    ContentScale.Crop
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = zoom
                                        scaleY = zoom
                                        translationX = offsetX * previewBoxSize.width
                                        translationY = offsetY * previewBoxSize.height
                                    },
                            )
                        }
                    }

                    Text(
                        text = String.format(Locale.US, "Zoom: %.2fx", zoom),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = zoom,
                        onValueChange = {
                            zoom = it.coerceIn(
                                FlexNewTabWallpaper.MIN_WALLPAPER_ZOOM,
                                FlexNewTabWallpaper.MAX_WALLPAPER_ZOOM,
                            )
                        },
                        valueRange = FlexNewTabWallpaper.MIN_WALLPAPER_ZOOM..FlexNewTabWallpaper.MAX_WALLPAPER_ZOOM,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("flex_wallpaper_zoom_slider"),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = {
                                fitMode = if (fitMode == FlexWallpaperFitMode.CROP) {
                                    FlexWallpaperFitMode.FIT
                                } else {
                                    FlexWallpaperFitMode.CROP
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("flex_wallpaper_fit_toggle"),
                        ) {
                            Text(if (fitMode == FlexWallpaperFitMode.CROP) "Mode: Fill & Crop" else "Mode: Fit")
                        }
                        OutlinedButton(
                            onClick = {
                                zoom = 1f
                                offsetX = 0f
                                offsetY = 0f
                                fitMode = FlexWallpaperFitMode.CROP
                            },
                            modifier = Modifier.testTag("flex_wallpaper_reset_framing"),
                        ) {
                            Text("Reset")
                        }
                    }
                }

                if (webUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            onApplyWebUrl(webUrl.trim(), zoom, offsetX, offsetY, fitMode)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("flex_wallpaper_apply_url"),
                    ) {
                        Text("Use web wallpaper")
                    }
                } else if (currentWallpaper.type == FlexWallpaperType.LOCAL_FILE && currentWallpaper.isSet) {
                    OutlinedButton(
                        onClick = {
                            onSaveFraming(zoom, offsetX, offsetY, fitMode)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("flex_wallpaper_save_framing"),
                    ) {
                        Text("Save wallpaper & crop")
                    }
                }

                if (currentWallpaper.isSet) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("flex_wallpaper_clear"),
                    ) {
                        Text("Remove wallpaper", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun FlexEmptyPaneState(modifier: Modifier = Modifier) {
    FlexNewTabStartPage(onSubmitQuery = {}, modifier = modifier)
}


@Composable
internal fun FlexPhoneTabsIcon(tint: Color, modifier: Modifier = Modifier.size(18.dp)) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.1f
        val front = androidx.compose.ui.geometry.Rect(
            left = size.width * 0.16f,
            top = size.height * 0.34f,
            right = size.width * 0.68f,
            bottom = size.height * 0.84f,
        )
        val back = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.34f, size.height * 0.20f)
            lineTo(size.width * 0.80f, size.height * 0.20f)
            lineTo(size.width * 0.80f, size.height * 0.66f)
        }
        drawRoundRect(
            color = tint,
            topLeft = front.topLeft,
            size = front.size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * 0.1f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw, join = androidx.compose.ui.graphics.StrokeJoin.Round),
        )
        drawPath(back, tint, style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
