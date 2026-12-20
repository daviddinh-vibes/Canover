/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.flex.data.FlexMenuConfig
import org.mozilla.fenix.flex.data.FlexMenuItemType
import org.mozilla.fenix.flex.data.FlexNewTabShortcut
import org.mozilla.fenix.flex.data.FlexNewTabStore
import org.mozilla.fenix.flex.data.FlexNewTabWallpaper
import org.mozilla.fenix.flex.data.FlexPanelType
import org.mozilla.fenix.flex.data.FlexSidebarConfig
import org.mozilla.fenix.flex.data.FlexSidebarItemType
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.data.FlexWallpaperType
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout
import org.mozilla.fenix.flex.devtools.FlexDevToolsBridge
import org.mozilla.fenix.flex.devtools.FlexDevToolsDialog
import org.mozilla.fenix.flex.devtools.FlexDevToolsSaveState
import org.mozilla.fenix.flex.devtools.FlexElementDetails
import org.mozilla.fenix.flex.devtools.FlexStorageSnapshot
import org.mozilla.fenix.flex.theme.FlexKustomTheme
import org.mozilla.fenix.flex.theme.FlexKustomThemesDialog
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class FlexWorkspaceScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "sw800dp")
    fun `auto-hide address bar starts hidden, expands on chevron tap, and auto-hides on Go`() {
        var expanded by mutableStateOf(false)
        var submittedUrl = ""

        composeRule.setContent {
            MaterialTheme {
                FlexWorkspaceScreen(
                    workspaces = emptyList(),
                    activeWorkspaceId = null,
                    tabs = listOf(FlexTabUiItem("t1", "Example", "https://example.com", isSelected = true)),
                    currentUrl = "https://example.com",
                    canGoBack = true,
                    canGoForward = false,
                    sidebarSide = FlexSidebarSide.LEFT,
                    sidebarItems = FlexSidebarConfig.defaultItems,
                    panelVisible = false,
                    activePanel = FlexPanelType.WORKSPACES,
                    addressBarExpanded = expanded,
                    onToggleAddressBar = { expanded = it },
                    onSubmitUrl = { submittedUrl = it },
                    onSelectTab = {},
                    onCloseTab = {},
                    onNewTab = {},
                    onSelectPanel = {},
                    onClosePanel = {},
                    onSelectWorkspace = {},
                    onCreateWorkspace = {},
                    onDeleteWorkspace = {},
                    sidebarCallbacks = FlexSidebarCallbacks(),
                    browserContent = { Text("Live Canvas") },
                )
            }
        }

        // Hidden by default: reveal handle visible, expanded bar absent
        composeRule.onNodeWithTag("flex_address_reveal_handle").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_address_bar_expanded").assertDoesNotExist()

        // Tap `v` reveal handle -> compact floating pill expands (no GO button)
        composeRule.onNodeWithTag("flex_address_reveal_handle").performClick()
        composeRule.onNodeWithTag("flex_address_bar_expanded").assertIsDisplayed()

        // Submit via keyboard IME Go action -> submits URL and auto-hides
        composeRule.onNodeWithTag("flex_address_input").performImeAction()
        assertEquals("https://example.com", submittedUrl)
        composeRule.onNodeWithTag("flex_address_reveal_handle").assertIsDisplayed()
    }

    @Test
    fun `immutable bottom menu stays present even when all customizable rail items are removed`() {
        var menuClicked = false
        composeRule.setContent {
            MaterialTheme {
                FlexSidebarRail(
                    items = emptyList(),
                    canGoBack = false,
                    canGoForward = false,
                    isSecureHttps = false,
                    callbacks = FlexSidebarCallbacks(onMainMenu = { menuClicked = true }),
                )
            }
        }

        composeRule.onNodeWithTag("flex_rail_immutable_menu").assertIsDisplayed().performClick()
        assertTrue(menuClicked)
    }

    @Test
    fun `security lock announces HTTP insecure state`() {
        composeRule.setContent {
            MaterialTheme {
                FlexSidebarRail(
                    items = listOf(FlexSidebarConfig.builtInItem(FlexSidebarItemType.SECURITY_LOCK)),
                    canGoBack = false,
                    canGoForward = false,
                    isSecureHttps = false,
                    callbacks = FlexSidebarCallbacks(),
                )
            }
        }
        composeRule.onNodeWithContentDescription("Connection not secure (HTTP)").assertIsDisplayed()
    }

    @Test
    fun `home screen renders empty state and creates workspace via dialog`() {
        var createdName = ""
        composeRule.setContent {
            MaterialTheme {
                FlexHomeScreen(
                    workspaces = emptyList(),
                    onSearchOrNavigate = {},
                    onOpenWorkspace = {},
                    onCreateWorkspace = { name, _, _ -> createdName = name },
                )
            }
        }
        composeRule.onNodeWithTag("flex_home_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_home_new_workspace_button").performClick()
        composeRule.onNodeWithTag("flex_create_ws_name_input").performTextInput("Research")
        composeRule.onNodeWithTag("flex_create_ws_confirm").performClick()
        assertEquals("Research", createdName)
    }

    @Test
    fun `main menu plus adds built-in and custom buttons and trash removes buttons`() {
        var menuItems by mutableStateOf(FlexMenuConfig.defaultItems)

        composeRule.setContent {
            MaterialTheme {
                FlexMainMenuDialog(
                    menuItems = menuItems,
                    canSplitPane = true,
                    canSwapPanes = false,
                    onOpenSettings = {},
                    onOpenCustomizeSidebar = {},
                    onUpdateMenuItems = { menuItems = it },
                    onInvokeMenuItem = {},
                    onDismiss = {},
                )
            }
        }

        // Tap `+` to add a built-in button (Bookmarks)
        composeRule.onNodeWithTag("flex_menu_add_button").performClick()
        composeRule.onNodeWithTag("flex_add_menu_button_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_menu_add_builtin_bookmarks").performScrollTo().performClick()
        assertTrue(menuItems.any { it.type == FlexMenuItemType.BOOKMARKS })

        // Tap `+` again to add a custom website button
        composeRule.onNodeWithTag("flex_menu_add_button").performClick()
        composeRule.onNodeWithTag("flex_menu_add_site_name").performScrollTo().performTextInput("Docs")
        composeRule.onNodeWithTag("flex_menu_add_site_url").performScrollTo().performTextInput("developer.mozilla.org")
        composeRule.onNodeWithTag("flex_menu_add_site_confirm").performScrollTo().performClick()
        assertTrue(menuItems.any { it.type == FlexMenuItemType.WEBSITE && it.label == "Docs" && it.target == "https://developer.mozilla.org" })

        // Tap Trash to enter remove mode and remove the Bookmarks button
        composeRule.onNodeWithTag("flex_menu_trash").performClick()
        composeRule.onNodeWithTag("flex_menu_remove_mode_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_menu_remove_menu:bookmarks").performScrollTo().performClick()
        assertFalse(menuItems.any { it.type == FlexMenuItemType.BOOKMARKS })

        // Encode/decode round-trip preserves custom menu buttons
        val decoded = FlexMenuConfig.decode(FlexMenuConfig.encode(menuItems))
        assertEquals(menuItems, decoded)
    }

    @Test
    fun `new tab page adds local shortcut, opens it, deletes it, and sets web wallpaper`() {
        var shortcuts by mutableStateOf<List<FlexNewTabShortcut>>(emptyList())
        var wallpaper by mutableStateOf(FlexNewTabWallpaper())
        var openedUrl = ""

        composeRule.setContent {
            MaterialTheme {
                FlexNewTabStartPage(
                    onSubmitQuery = { openedUrl = it },
                    shortcuts = shortcuts,
                    wallpaper = wallpaper,
                    onAddShortcut = { name, url, icon ->
                        shortcuts = shortcuts + FlexNewTabShortcut(
                            id = "sc-1",
                            name = name,
                            url = FlexNewTabStore.normalizeAddress(url),
                            icon = icon,
                        )
                    },
                    onDeleteShortcut = { id ->
                        shortcuts = shortcuts.filterNot { it.id == id }
                    },
                    onSetWebWallpaper = { url, zoom, offsetX, offsetY, fitMode ->
                        wallpaper = FlexNewTabWallpaper(
                            type = FlexWallpaperType.WEB_URL,
                            value = FlexNewTabStore.normalizeAddress(url),
                            zoom = zoom,
                            offsetX = offsetX,
                            offsetY = offsetY,
                            fitMode = fitMode,
                        )
                    },
                    onClearWallpaper = {
                        wallpaper = FlexNewTabWallpaper()
                    },
                )
            }
        }

        // Add shortcut with local IP + port and verify Upload icon button exists
        var uploadClicked = false
        composeRule.onNodeWithTag("flex_newtab_add_shortcut").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_shortcut_url_input").performTextInput("192.168.1.50:8855")
        composeRule.onNodeWithTag("flex_shortcut_name_input").performTextInput("NAS")
        composeRule.onNodeWithTag("flex_shortcut_upload_icon").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_shortcut_confirm").performClick()

        assertEquals(1, shortcuts.size)
        assertEquals("http://192.168.1.50:8855", shortcuts.first().url)

        // Tap shortcut to open
        composeRule.onNodeWithTag("flex_shortcut_sc-1").performScrollTo().performClick()
        assertEquals("http://192.168.1.50:8855", openedUrl)

        // Delete shortcut
        composeRule.onNodeWithTag("flex_shortcut_delete_sc-1").performScrollTo().performClick()
        assertTrue(shortcuts.isEmpty())

        // Open Wallpaper dialog and apply web URL wallpaper
        composeRule.onNodeWithTag("flex_newtab_wallpaper_button").performClick()
        composeRule.onNodeWithTag("flex_wallpaper_url_input").performTextInput("https://example.com/bg.jpg")
        composeRule.onNodeWithTag("flex_wallpaper_apply_url").performClick()
        assertEquals(FlexWallpaperType.WEB_URL, wallpaper.type)
        assertEquals("https://example.com/bg.jpg", wallpaper.value)
    }

    @Test
    fun `kustom themes dialog stores, switches, edits in place without clobbering, and defaults to no velvet`() {
        var themes by mutableStateOf<List<FlexKustomTheme>>(emptyList())
        var activeId by mutableStateOf<String?>(null)

        composeRule.setContent {
            MaterialTheme {
                FlexKustomThemesDialog(
                    themes = themes,
                    activeThemeId = activeId,
                    onSaveAndApply = { saved ->
                        themes = if (themes.any { it.id == saved.id }) {
                            themes.map { if (it.id == saved.id) saved else it }
                        } else {
                            themes + saved
                        }
                        activeId = saved.id
                    },
                    onSelectTheme = { activeId = it },
                    onDeleteTheme = { id ->
                        themes = themes.filterNot { it.id == id }
                        if (activeId == id) activeId = null
                    },
                    onDismiss = {},
                )
            }
        }

        // 1. Create Theme A with custom primary hex and verify default texture is "none" (no velvet leak)
        composeRule.onNodeWithTag("flex_kustom_name_input").performScrollTo().performTextInput("Ocean")
        composeRule.onNodeWithTag("flex_kustom_primary_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("flex_kustom_primary_input").performScrollTo().performTextInput("#00AAFF")
        composeRule.onNodeWithTag("flex_kustom_save_button").performScrollTo().performClick()
        assertEquals(1, themes.size)
        val idA = themes[0].id
        assertEquals("Ocean", themes[0].name)
        assertEquals("#00AAFF", themes[0].primaryHex)
        assertEquals("none", themes[0].cssTexture())

        // 2. Tap "+ New Kustom theme" and create Theme B with a different hex
        composeRule.onNodeWithTag("flex_kustom_new_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_kustom_name_input").performScrollTo().performTextInput("Sunset")
        composeRule.onNodeWithTag("flex_kustom_primary_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("flex_kustom_primary_input").performScrollTo().performTextInput("#FF4400")
        composeRule.onNodeWithTag("flex_kustom_save_button").performScrollTo().performClick()
        assertEquals(2, themes.size)
        val idB = themes[1].id

        // 3. Switch to Theme A -> editor loads Theme A's exact name and hex
        composeRule.onNodeWithTag("flex_kustom_select_$idA").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_kustom_name_input").assertTextContains("Ocean")
        composeRule.onNodeWithTag("flex_kustom_primary_input").assertTextContains("#00AAFF")

        // 4. Switch to Theme B, rename it to "Sunset Pro", and save -> Theme A stays "Ocean", Theme B becomes "Sunset Pro"
        composeRule.onNodeWithTag("flex_kustom_select_$idB").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_kustom_primary_input").assertTextContains("#FF4400")
        composeRule.onNodeWithTag("flex_kustom_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("flex_kustom_name_input").performScrollTo().performTextInput("Sunset Pro")
        composeRule.onNodeWithTag("flex_kustom_save_button").performScrollTo().performClick()

        assertEquals(2, themes.size)
        assertEquals("Ocean", themes.first { it.id == idA }.name)
        assertEquals("#00AAFF", themes.first { it.id == idA }.primaryHex)
        assertEquals("Sunset Pro", themes.first { it.id == idB }.name)
        assertEquals("#FF4400", themes.first { it.id == idB }.primaryHex)

        // 5. Delete Theme B
        composeRule.onNodeWithTag("flex_kustom_delete_$idB").performScrollTo().performClick()
        assertEquals(1, themes.size)
        assertEquals(null, activeId)
    }

    @Test
    fun `workspaces dropdown and change workspaces screen support all 18 icons, add, edit, and delete`() {
        assertEquals(18, FlexWorkspaceIcons.all.size)
        FlexWorkspaceIcons.all.forEach { spec ->
            assertTrue(spec.lightStrokeRes != 0)
            assertTrue(spec.darkStrokeRes != 0)
            assertTrue(spec.lightStrokeRes != spec.darkStrokeRes)
        }

        val defaultWs = FlexWorkspace(
            id = "ws-default",
            tabGroupId = "tg-1",
            name = "Default",
            accent = "velvet",
            layout = FlexWorkspaceLayout.SINGLE,
            splitRatio = 0.5f,
            sidebarSide = FlexSidebarSide.LEFT,
            sortOrder = 0,
            createdAt = 1L,
            lastModified = 1L,
            isArchived = false,
        )
        var workspaces by mutableStateOf(listOf(defaultWs))
        var icons by mutableStateOf<Map<String, String>>(mapOf("ws-default" to "personal"))
        var selectedWsId by mutableStateOf("ws-default")
        var dropdownOpen by mutableStateOf(true)

        composeRule.setContent {
            MaterialTheme {
                FlexChangeWorkspacesScreen(
                    workspaces = workspaces,
                    workspaceIcons = icons,
                    onAddWorkspace = { name, iconKey ->
                        val created = defaultWs.copy(id = "ws-work", tabGroupId = "tg-2", name = name, sortOrder = 1)
                        workspaces = workspaces + created
                        if (iconKey != null) icons = icons + (created.id to iconKey)
                    },
                    onEditWorkspace = { id, newName, newIconKey ->
                        workspaces = workspaces.map { if (it.id == id) it.copy(name = newName) else it }
                        if (newIconKey != null) icons = icons + (id to newIconKey)
                    },
                    onDeleteWorkspace = { id ->
                        workspaces = workspaces.filterNot { it.id == id }
                        icons = icons - id
                    },
                )
                if (dropdownOpen) {
                    FlexWorkspacesDropdown(
                        workspaces = workspaces,
                        activeWorkspaceId = selectedWsId,
                        workspaceIcons = icons,
                        onSelectWorkspace = { selectedWsId = it },
                        onOpenChangeWorkspaces = {},
                        onDismiss = { dropdownOpen = false },
                    )
                }
            }
        }

        // Dropdown renders and switches workspace on tap
        composeRule.onNodeWithTag("flex_workspaces_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_ws_dropdown_item_ws-default").performClick()
        assertFalse(dropdownOpen)

        // Add workspace with "work" icon
        composeRule.onNodeWithTag("flex_change_ws_add").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_ws_editor_name").performScrollTo().performTextInput("Work")
        composeRule.onNodeWithTag("flex_ws_icon_pick_work").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_ws_editor_confirm").performClick()
        assertEquals(2, workspaces.size)
        assertEquals("work", icons["ws-work"])

        // Edit workspace icon to "moon"
        composeRule.onNodeWithTag("flex_change_ws_edit_ws-work").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_ws_icon_pick_moon").performScrollTo().performClick()
        composeRule.onNodeWithTag("flex_ws_editor_confirm").performClick()
        assertEquals("moon", icons["ws-work"])

        // Delete workspace
        composeRule.onNodeWithTag("flex_change_ws_delete_ws-work").performScrollTo().performClick()
        assertEquals(1, workspaces.size)
        assertFalse(icons.containsKey("ws-work"))
    }

    @Test
    fun `split view with a blank new tab pane does not cover browserContent with full-screen new tab page`() {
        composeRule.setContent {
            MaterialTheme {
                FlexWorkspaceScreen(
                    workspaces = emptyList(),
                    activeWorkspaceId = null,
                    tabs = listOf(
                        FlexTabUiItem("t1", "Example", "https://example.com", isSelected = false),
                        FlexTabUiItem("t2", "New tab", "about:blank", isSelected = true),
                    ),
                    currentUrl = "about:blank",
                    canGoBack = false,
                    canGoForward = false,
                    sidebarSide = FlexSidebarSide.LEFT,
                    sidebarItems = FlexSidebarConfig.defaultItems,
                    panelVisible = false,
                    activePanel = FlexPanelType.WORKSPACES,
                    addressBarExpanded = false,
                    onToggleAddressBar = {},
                    onSubmitUrl = {},
                    onSelectTab = {},
                    onCloseTab = {},
                    onNewTab = {},
                    onSelectPanel = {},
                    onClosePanel = {},
                    onSelectWorkspace = {},
                    onCreateWorkspace = {},
                    onDeleteWorkspace = {},
                    sidebarCallbacks = FlexSidebarCallbacks(),
                    visiblePaneCount = 2,
                    browserContent = { Text("Split Pane Host") },
                )
            }
        }

        // Full-screen New Tab page must NOT cover the 2-pane split view
        composeRule.onNodeWithTag("flex_new_tab_page").assertDoesNotExist()
    }

    @Test
    fun `devtools elements tab renders live DOM tree, selects node, edits outerHTML, and deletes node`() {
        val parsed = FlexDevToolsBridge.parseDomNodes(
            """[
                {"d":0,"t":"html","id":"","cl":"","a":"","x":"","s":"html:nth-of-type(1)","cc":2},
                {"d":1,"t":"body","id":"app","cl":"dark","a":"","x":"Hello","s":"#app","cc":1}
            ]""",
        )
        assertEquals(2, parsed.size)
        assertEquals("#app", parsed[1].selector)

        var selected by mutableStateOf<FlexElementDetails?>(null)
        var appliedHtml = ""
        var deletedSelector = ""
        var saveStates by mutableStateOf<List<FlexDevToolsSaveState>>(emptyList())
        var revertedId = ""

        composeRule.setContent {
            MaterialTheme {
                FlexDevToolsDialog(
                    pageTitle = "Test Page",
                    pageUrl = "https://example.com",
                    isDesktopMode = true,
                    consoleHistory = emptyList(),
                    domNodes = parsed,
                    selectedElement = selected,
                    storageSnapshot = FlexStorageSnapshot(localStorage = listOf("theme" to "dark")),
                    saveStates = saveStates,
                    onSaveState = {
                        saveStates = saveStates + FlexDevToolsSaveState("st-1", "State #1", 42)
                    },
                    onRevertState = { revertedId = it },
                    onSelectDomNode = { sel ->
                        selected = FlexElementDetails(
                            selector = sel,
                            outerHtml = "<body id=\"app\">Hello</body>",
                            boxSummary = "1280×800 @ (0, 0)",
                            computedStyles = mapOf("display" to "block", "color" to "rgb(255, 255, 255)"),
                        )
                    },
                    onApplyOuterHtml = { _, html -> appliedHtml = html },
                    onDeleteDomNode = { deletedSelector = it },
                    onRunJavascript = {},
                    onClearConsole = {},
                    onDismiss = {},
                )
            }
        }

        // Save state and Revert controls work
        composeRule.onNodeWithTag("flex_devtools_save_state").performClick()
        assertEquals(1, saveStates.size)
        composeRule.onNodeWithTag("flex_devtools_revert_state").performClick()
        assertEquals("st-1", revertedId)

        // Elements tab opens by default with the live collapsible DOM tree
        composeRule.onNodeWithTag("flex_devtools_dom_tree").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_dom_node_1").performScrollTo().performClick()
        assertEquals("#app", selected?.selector)
        composeRule.onNodeWithTag("flex_devtools_element_details").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_devtools_subtab_computed").performClick()
        composeRule.onNodeWithTag("flex_devtools_subtab_html").performClick()
        composeRule.onNodeWithTag("flex_devtools_apply_html").performScrollTo().performClick()
        assertEquals("<body id=\"app\">Hello</body>", appliedHtml)
        composeRule.onNodeWithTag("flex_devtools_delete_node").performScrollTo().performClick()
        assertEquals("#app", deletedSelector)
    }
}
