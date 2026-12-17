/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.R
import org.mozilla.fenix.flex.data.FlexMenuConfig
import org.mozilla.fenix.flex.data.FlexMenuItem
import org.mozilla.fenix.flex.data.FlexMenuItemType
import org.mozilla.fenix.flex.data.FlexSidebarConfig
import org.mozilla.fenix.flex.data.FlexSidebarItem
import org.mozilla.fenix.flex.data.FlexSidebarItemType
import org.mozilla.fenix.flex.data.FlexSidebarSide
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.theme.LocalFlexKustomCornerRadius
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier
import org.mozilla.fenix.theme.LocalIsShinySilverPurple
import org.mozilla.fenix.theme.SpacePurpleButtonContentColor
import org.mozilla.fenix.theme.SpacePurpleButtonErrorColor
import org.mozilla.fenix.theme.canoverSpacePurpleButtonBackground

/** Callbacks for actions triggered from [FlexSidebarRail]. */
data class FlexSidebarCallbacks(
    val onReload: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onForward: () -> Unit = {},
    val onDevTools: () -> Unit = {},
    val onCtrlControls: () -> Unit = {},
    val onWebApp: () -> Unit = {},
    val onHistory: () -> Unit = {},
    val onWorkspaces: () -> Unit = {},
    val onBookmarks: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onExtensions: () -> Unit = {},
    val onSecurityInfo: () -> Unit = {},
    val onOpenWebsite: (String) -> Unit = {},
    val onOpenExtension: (String) -> Unit = {},
    val onMainMenu: () -> Unit = {},
)

/**
 * Vertical desktop-oriented sidebar rail for Canover Flex.
 *
 * - Placement is configurable Left (default) or Right, with optional auto-hide.
 * - All top items are reorderable, removable, and extensible with pinned websites/extensions.
 * - The bottom hamburger menu (`☰`) is ALWAYS pinned at the bottom and cannot be removed or moved.
 */
@Composable
fun FlexSidebarRail(
    items: List<FlexSidebarItem>,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isSecureHttps: Boolean,
    railWidth: Dp = 60.dp,
    callbacks: FlexSidebarCallbacks,
    modifier: Modifier = Modifier,
    activeWorkspaceIconKey: String? = null,
) {
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val isSpacePurple = LocalIsShinySilverPurple.current
    val contentColor = if (isSpacePurple) SpacePurpleButtonContentColor else MaterialTheme.colorScheme.onSurface
    val disabledColor = contentColor.copy(alpha = 0.42f)

    Surface(
        color = surfaceColor,
        tonalElevation = 2.dp,
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .testTag("flex_sidebar_rail"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxHeight()
                .then(LocalFlexKustomTextureModifier.current)
                .padding(vertical = 8.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
            ) {
                items.forEach { item ->
                    when (item.type) {
                        FlexSidebarItemType.RELOAD -> {
                            RailIconButton(
                                contentDesc = stringResource(R.string.flex_sidebar_reload),
                                tag = "flex_rail_reload",
                                onClick = callbacks.onReload,
                            ) {
                                FlexReloadIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.BACK_FORWARD -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("flex_rail_back_forward"),
                            ) {
                                val backDesc = stringResource(R.string.flex_sidebar_back)
                                val fwdDesc = stringResource(R.string.flex_sidebar_forward)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 4.dp, bottomEnd = 4.dp))
                                        .then(
                                            if (isSpacePurple) {
                                                Modifier.canoverSpacePurpleButtonBackground(cornerRadius = 10.dp)
                                            } else {
                                                Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            },
                                        )
                                        .clickable(enabled = canGoBack, role = Role.Button, onClick = callbacks.onBack)
                                        .semantics { contentDescription = backDesc }
                                        .testTag("flex_rail_back"),
                                ) {
                                    FlexChevronIcon(
                                        tint = if (canGoBack) contentColor else disabledColor,
                                        direction = ChevronDirection.LEFT,
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp))
                                        .then(
                                            if (isSpacePurple) {
                                                Modifier.canoverSpacePurpleButtonBackground(cornerRadius = 10.dp)
                                            } else {
                                                Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            },
                                        )
                                        .clickable(enabled = canGoForward, role = Role.Button, onClick = callbacks.onForward)
                                        .semantics { contentDescription = fwdDesc }
                                        .testTag("flex_rail_forward"),
                                ) {
                                    FlexChevronIcon(
                                        tint = if (canGoForward) contentColor else disabledColor,
                                        direction = ChevronDirection.RIGHT,
                                    )
                                }
                            }
                        }

                        FlexSidebarItemType.DEVTOOLS -> {
                            RailIconButton(
                                contentDesc = stringResource(R.string.flex_sidebar_devtools),
                                tag = "flex_rail_devtools",
                                onClick = callbacks.onDevTools,
                            ) {
                                FlexWrenchIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.CTRL -> {
                            RailIconButton(
                                contentDesc = "Desktop controls (Ctrl)",
                                tag = "flex_rail_ctrl",
                                onClick = callbacks.onCtrlControls,
                            ) {
                                FlexCtrlControlsIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.WEB_APP -> {
                            RailIconButton(
                                contentDesc = "Web App mode",
                                tag = "flex_rail_web_app",
                                onClick = callbacks.onWebApp,
                            ) {
                                FlexWebAppIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.HISTORY -> {
                            RailIconButton(
                                contentDesc = stringResource(R.string.flex_sidebar_history),
                                tag = "flex_rail_history",
                                onClick = callbacks.onHistory,
                            ) {
                                FlexHistoryIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.WORKSPACES -> {
                            RailIconButton(
                                contentDesc = stringResource(R.string.flex_sidebar_workspaces),
                                tag = "flex_rail_workspaces",
                                onClick = callbacks.onWorkspaces,
                            ) {
                                FlexWorkspaceAssignedIcon(
                                    iconKey = activeWorkspaceIconKey,
                                    contentDescription = stringResource(R.string.flex_sidebar_workspaces),
                                    size = 20.dp,
                                    surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    fallbackTint = contentColor,
                                )
                            }
                        }

                        FlexSidebarItemType.BOOKMARKS -> {
                            RailIconButton(
                                contentDesc = stringResource(R.string.flex_sidebar_bookmarks),
                                tag = "flex_rail_bookmarks",
                                onClick = callbacks.onBookmarks,
                            ) {
                                FlexBookmarksIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.SETTINGS -> {
                            RailIconButton(
                                contentDesc = stringResource(R.string.flex_sidebar_settings),
                                tag = "flex_rail_settings",
                                onClick = callbacks.onSettings,
                            ) {
                                FlexSettingsGearIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.EXTENSIONS -> {
                            RailIconButton(
                                contentDesc = stringResource(R.string.flex_sidebar_extensions),
                                tag = "flex_rail_extensions",
                                onClick = callbacks.onExtensions,
                            ) {
                                FlexExtensionsPuzzleIcon(tint = contentColor)
                            }
                        }

                        FlexSidebarItemType.SECURITY_LOCK -> {
                            val secDesc = if (isSecureHttps) {
                                stringResource(R.string.flex_sidebar_security_https)
                            } else {
                                stringResource(R.string.flex_sidebar_security_http)
                            }
                            RailIconButton(
                                contentDesc = secDesc,
                                tag = "flex_rail_security_lock",
                                onClick = callbacks.onSecurityInfo,
                            ) {
                                FlexSecurityLockIcon(
                                    tint = if (isSecureHttps) {
                                        contentColor
                                    } else if (isSpacePurple) {
                                        SpacePurpleButtonErrorColor
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    isSecureHttps = isSecureHttps,
                                )
                            }
                        }

                        FlexSidebarItemType.WEBSITE -> {
                            val badge = item.label.take(2).uppercase().ifEmpty { "W" }
                            RailIconButton(
                                contentDesc = item.label.ifEmpty { item.target },
                                tag = "flex_rail_website_${item.id}",
                                onClick = { callbacks.onOpenWebsite(item.target) },
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    maxLines = 1,
                                )
                            }
                        }

                        FlexSidebarItemType.EXTENSION -> {
                            val badge = item.label.take(2).uppercase().ifEmpty { "EX" }
                            RailIconButton(
                                contentDesc = item.label.ifEmpty { item.target },
                                tag = "flex_rail_extension_${item.id}",
                                onClick = { callbacks.onOpenExtension(item.target) },
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSpacePurple) contentColor else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // Immutable bottom hamburger menu — cannot be removed or reordered.
            RailIconButton(
                contentDesc = stringResource(R.string.flex_sidebar_menu),
                tag = "flex_rail_immutable_menu",
                onClick = callbacks.onMainMenu,
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge, color = contentColor, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Workspaces dropdown matching the exact width (`railWidth`), full vertical length (`fillMaxHeight`),
 * and location (Left/Right edge) of the Flex sidebar rail, displaying each workspace's small assigned icon.
 */
@Composable
fun FlexWorkspacesDropdown(
    workspaces: List<FlexWorkspace>,
    activeWorkspaceId: String?,
    workspaceIcons: Map<String, String>,
    railWidth: Dp = 60.dp,
    onSelectWorkspace: (String) -> Unit,
    onOpenChangeWorkspaces: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer
    val contentColor = MaterialTheme.colorScheme.onSurface
    val buttonRadius = LocalFlexKustomCornerRadius.current ?: 12.dp

    Surface(
        color = surfaceColor,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .testTag("flex_workspaces_dropdown"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxHeight()
                .then(LocalFlexKustomTextureModifier.current)
                .padding(vertical = 8.dp),
        ) {
            // Collapse chevron at top
            RailIconButton(
                contentDesc = "Close workspaces dropdown",
                tag = "flex_ws_dropdown_close",
                onClick = onDismiss,
            ) {
                FlexChevronIcon(
                    tint = contentColor,
                    direction = ChevronDirection.UP,
                    modifier = Modifier.size(16.dp),
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
            ) {
                workspaces.forEach { ws ->
                    val isSelected = ws.id == activeWorkspaceId
                    val tileBg = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(buttonRadius))
                            .background(tileBg)
                            .clickable(role = Role.Button) {
                                onSelectWorkspace(ws.id)
                                onDismiss()
                            }
                            .semantics { contentDescription = ws.name }
                            .testTag("flex_ws_dropdown_item_${ws.id}"),
                    ) {
                        FlexWorkspaceAssignedIcon(
                            iconKey = workspaceIcons[ws.id],
                            contentDescription = ws.name,
                            size = 18.dp,
                            surfaceColor = tileBg,
                            fallbackTint = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                contentColor
                            },
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            RailIconButton(
                contentDesc = "Change workspaces",
                tag = "flex_ws_dropdown_manage",
                onClick = {
                    onDismiss()
                    onOpenChangeWorkspaces()
                },
            ) {
                FlexSettingsGearIcon(tint = contentColor, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RailIconButton(
    contentDesc: String,
    tag: String,
    onClick: () -> Unit,
    containerColor: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    val buttonRadius = LocalFlexKustomCornerRadius.current ?: 14.dp
    val isSpacePurple = LocalIsShinySilverPurple.current
    val resolvedBg = if (containerColor == Color.Unspecified) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
    } else {
        containerColor
    }
    val useSpacePurpleGloss = isSpacePurple && containerColor == Color.Unspecified
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(buttonRadius))
            .then(
                if (useSpacePurpleGloss) {
                    Modifier.canoverSpacePurpleButtonBackground(cornerRadius = buttonRadius)
                } else {
                    Modifier.background(resolvedBg)
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .testTag(tag),
    ) {
        content()
    }
}

/**
 * Main menu sheet opened from the immutable bottom `☰` / `|||` button (matching Page 2 design):
 * Top 4-icon row:
 * - Settings cog (open Settings)
 * - Customise sidebar (open sidebar customizer)
 * - `+` (add a new button to this menu)
 * - Trash (toggle remove mode to remove buttons from this menu)
 * Followed by the user's customizable menu buttons.
 */
@Composable
fun FlexMainMenuDialog(
    menuItems: List<FlexMenuItem>,
    canSplitPane: Boolean,
    canSwapPanes: Boolean,
    onOpenSettings: () -> Unit,
    onOpenCustomizeSidebar: () -> Unit,
    onUpdateMenuItems: (List<FlexMenuItem>) -> Unit,
    onInvokeMenuItem: (FlexMenuItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val isSpacePurple = LocalIsShinySilverPurple.current
    val contentColor = if (isSpacePurple) SpacePurpleButtonContentColor else MaterialTheme.colorScheme.onSurface
    var removeMode by remember { mutableStateOf(false) }
    var showAddButtonDialog by remember { mutableStateOf(false) }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("flex_main_menu_top_row"),
            ) {
                RailIconButton("Settings", "flex_menu_settings", { onDismiss(); onOpenSettings() }) {
                    FlexSettingsGearIcon(tint = contentColor)
                }
                RailIconButton("Customise sidebar", "flex_menu_customize", { onDismiss(); onOpenCustomizeSidebar() }) {
                    FlexCustomizeSidebarIcon(tint = contentColor)
                }
                RailIconButton(
                    contentDesc = "Add button to menu",
                    tag = "flex_menu_add_button",
                    onClick = {
                        removeMode = false
                        showAddButtonDialog = true
                    },
                ) {
                    Text("+", style = MaterialTheme.typography.headlineSmall, color = contentColor)
                }
                RailIconButton(
                    contentDesc = "Remove button from menu",
                    tag = "flex_menu_trash",
                    onClick = { removeMode = !removeMode },
                    containerColor = if (removeMode) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        Color.Unspecified
                    },
                ) {
                    FlexTrashIcon(
                        tint = if (removeMode) MaterialTheme.colorScheme.onErrorContainer else contentColor,
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                if (removeMode) {
                    Text(
                        text = "Tap a button to remove it",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .testTag("flex_menu_remove_mode_hint"),
                    )
                }

                val visibleItems = menuItems.filter { item ->
                    if (removeMode) {
                        true
                    } else {
                        when (item.type) {
                            FlexMenuItemType.SPLIT_PANE -> canSplitPane
                            FlexMenuItemType.SWAP_PANES -> canSwapPanes
                            else -> true
                        }
                    }
                }

                if (visibleItems.isEmpty()) {
                    Text(
                        text = "No buttons in menu. Tap + to add one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .testTag("flex_menu_empty_state"),
                    )
                } else {
                    visibleItems.forEach { item ->
                        val label = item.label.ifBlank { FlexMenuConfig.defaultLabel(item.type) }
                        if (removeMode) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateMenuItems(FlexMenuConfig.removeItem(menuItems, item.id))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("flex_menu_remove_${item.id}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "×",
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onInvokeMenuItem(item)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("flex_menu_item_${item.id}"),
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = if (removeMode || menuItems.isEmpty()) {
            {
                TextButton(
                    onClick = {
                        onUpdateMenuItems(FlexMenuConfig.defaultItems)
                        removeMode = false
                    },
                    modifier = Modifier.testTag("flex_menu_reset_defaults"),
                ) {
                    Text("Reset defaults")
                }
            }
        } else {
            null
        },
        confirmButton = {
            if (removeMode) {
                TextButton(
                    onClick = { removeMode = false },
                    modifier = Modifier.testTag("flex_menu_done_removing"),
                ) { Text("Done") }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )

    if (showAddButtonDialog) {
        FlexAddMenuButtonDialog(
            existingItems = menuItems,
            onAddItem = { newItem ->
                onUpdateMenuItems(FlexMenuConfig.addItem(menuItems, newItem))
            },
            onDismiss = { showAddButtonDialog = false },
        )
    }
}

@Composable
private fun FlexAddMenuButtonDialog(
    existingItems: List<FlexMenuItem>,
    onAddItem: (FlexMenuItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var siteName by remember { mutableStateOf("") }
    var siteUrl by remember { mutableStateOf("") }
    val availableBuiltIns = FlexMenuConfig.allBuiltInTypes.filter { type ->
        existingItems.none { it.type == type }
    }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add button to menu") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("flex_add_menu_button_dialog"),
            ) {
                if (availableBuiltIns.isNotEmpty()) {
                    Text(
                        text = "Built-in actions",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    availableBuiltIns.forEach { type ->
                        OutlinedButton(
                            onClick = {
                                onAddItem(FlexMenuConfig.builtInItem(type))
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("flex_menu_add_builtin_${type.name.lowercase()}"),
                        ) {
                            Text("+ ${FlexMenuConfig.defaultLabel(type)}")
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }

                Text(
                    text = "Custom website button",
                    style = MaterialTheme.typography.titleSmall,
                )
                OutlinedTextField(
                    value = siteName,
                    onValueChange = { siteName = it },
                    label = { Text("Button name") },
                    placeholder = { Text("e.g. Wikipedia") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_menu_add_site_name"),
                )
                OutlinedTextField(
                    value = siteUrl,
                    onValueChange = { siteUrl = it },
                    label = { Text("Website address (URL)") },
                    placeholder = { Text("https://wikipedia.org") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_menu_add_site_url"),
                )
                OutlinedButton(
                    enabled = siteUrl.isNotBlank(),
                    onClick = {
                        onAddItem(FlexMenuConfig.websiteItem(siteName, siteUrl))
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_menu_add_site_confirm"),
                ) {
                    Text("+ Add website button")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Dialog allowing users to reorder, add, or remove sidebar items, pin websites via a dedicated
 * Name + Address dialog, toggle auto-hiding sidebar, or switch between Left (default) and Right.
 */
@Composable
fun FlexSidebarCustomizeDialog(
    items: List<FlexSidebarItem>,
    sidebarSide: FlexSidebarSide,
    autoHideSidebar: Boolean = false,
    onUpdateItems: (List<FlexSidebarItem>) -> Unit,
    onUpdateSide: (FlexSidebarSide) -> Unit,
    onUpdateAutoHide: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    fastActionEnabled: Boolean = true,
    onUpdateFastActionEnabled: (Boolean) -> Unit = {},
    fastActionSide: org.mozilla.fenix.flex.data.FlexFastActionSide = org.mozilla.fenix.flex.data.FlexFastActionSide.MIDDLE,
    onUpdateFastActionSide: (org.mozilla.fenix.flex.data.FlexFastActionSide) -> Unit = {},
    fastActionBolt: Boolean = false,
    onUpdateFastActionBolt: (Boolean) -> Unit = {},
    fastActionTap: org.mozilla.fenix.flex.data.FlexFastActionTap = org.mozilla.fenix.flex.data.FlexFastActionTap.RECENT,
    onUpdateFastActionTap: (org.mozilla.fenix.flex.data.FlexFastActionTap) -> Unit = {},
) {
    var showAddWebsiteDialog by remember { mutableStateOf(false) }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.flex_sidebar_customize)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                // Sidebar side switcher (Left / Right)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onUpdateSide(FlexSidebarSide.LEFT) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.flex_sidebar_position_left) +
                                if (sidebarSide == FlexSidebarSide.LEFT) " ✓" else "",
                        )
                    }
                    OutlinedButton(
                        onClick = { onUpdateSide(FlexSidebarSide.RIGHT) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.flex_sidebar_position_right) +
                                if (sidebarSide == FlexSidebarSide.RIGHT) " ✓" else "",
                        )
                    }
                }

                // Fast action button settings
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.flex_fast_action_title),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.flex_fast_action_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = fastActionEnabled,
                        onCheckedChange = onUpdateFastActionEnabled,
                        modifier = Modifier.testTag("flex_fast_action_switch"),
                    )
                }

                if (fastActionEnabled) {
                    Text(
                        text = stringResource(R.string.flex_fast_action_side),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = stringResource(R.string.flex_fast_action_side_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateFastActionSide(org.mozilla.fenix.flex.data.FlexFastActionSide.MIDDLE) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.flex_fast_action_middle) +
                                    if (fastActionSide == org.mozilla.fenix.flex.data.FlexFastActionSide.MIDDLE) " ✓" else "",
                            )
                        }
                        OutlinedButton(
                            onClick = { onUpdateFastActionSide(org.mozilla.fenix.flex.data.FlexFastActionSide.LEFT) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.flex_fast_action_left) +
                                    if (fastActionSide == org.mozilla.fenix.flex.data.FlexFastActionSide.LEFT) " ✓" else "",
                            )
                        }
                        OutlinedButton(
                            onClick = { onUpdateFastActionSide(org.mozilla.fenix.flex.data.FlexFastActionSide.RIGHT) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.flex_fast_action_right) +
                                    if (fastActionSide == org.mozilla.fenix.flex.data.FlexFastActionSide.RIGHT) " ✓" else "",
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.flex_fast_action_bolt),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = stringResource(R.string.flex_fast_action_bolt_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = fastActionBolt,
                            onCheckedChange = onUpdateFastActionBolt,
                            modifier = Modifier.testTag("flex_fast_action_bolt_switch"),
                        )
                    }

                    Text(
                        text = stringResource(R.string.flex_fast_action_tap),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = stringResource(R.string.flex_fast_action_tap_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateFastActionTap(org.mozilla.fenix.flex.data.FlexFastActionTap.RECENT) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.flex_fast_action_recent) +
                                    if (fastActionTap == org.mozilla.fenix.flex.data.FlexFastActionTap.RECENT) " ✓" else "",
                            )
                        }
                        OutlinedButton(
                            onClick = { onUpdateFastActionTap(org.mozilla.fenix.flex.data.FlexFastActionTap.NEXT) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.flex_fast_action_next) +
                                    if (fastActionTap == org.mozilla.fenix.flex.data.FlexFastActionTap.NEXT) " ✓" else "",
                            )
                        }
                    }
                }

                // Auto-hide sidebar toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Auto-hide sidebar",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = autoHideSidebar,
                        onCheckedChange = onUpdateAutoHide,
                        modifier = Modifier.testTag("flex_sidebar_autohide_switch"),
                    )
                }

                // Current items with Up / Down / Remove controls
                items.forEachIndexed { index, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = item.label.ifEmpty { item.type.name.lowercase().replace('_', ' ') },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = index > 0,
                            onClick = { onUpdateItems(FlexSidebarConfig.reorder(items, index, index - 1)) },
                        ) { Text("↑") }
                        TextButton(
                            enabled = index < items.lastIndex,
                            onClick = { onUpdateItems(FlexSidebarConfig.reorder(items, index, index + 1)) },
                        ) { Text("↓") }
                        TextButton(
                            onClick = { onUpdateItems(FlexSidebarConfig.removeItem(items, item.id)) },
                        ) { Text("×") }
                    }
                }

                // Missing built-ins quick add
                val missingBuiltIns = FlexSidebarConfig.allBuiltInTypes.filter { type ->
                    items.none { it.type == type }
                }
                if (missingBuiltIns.isNotEmpty()) {
                    missingBuiltIns.forEach { type ->
                        TextButton(
                            onClick = {
                                onUpdateItems(FlexSidebarConfig.addItem(items, FlexSidebarConfig.builtInItem(type)))
                            },
                        ) {
                            Text("+ ${type.name.lowercase().replace('_', ' ')}")
                        }
                    }
                }

                // Clear dedicated button that opens the Name + Address dialog
                OutlinedButton(
                    onClick = { showAddWebsiteDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_sidebar_add_website_button"),
                ) {
                    Text("+ ${stringResource(R.string.flex_sidebar_add_website)}")
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.flex_sidebar_customize_menu_locked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = { onUpdateItems(FlexSidebarConfig.defaultItems) }) {
                Text(stringResource(R.string.flex_sidebar_reset_defaults))
            }
        },
    )

    if (showAddWebsiteDialog) {
        var name by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        FlexAlertDialog(
            onDismissRequest = { showAddWebsiteDialog = false },
            title = { Text(stringResource(R.string.flex_sidebar_add_website)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Website name") },
                        placeholder = { Text("e.g. Wikipedia") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Website address (URL)") },
                        placeholder = { Text("https://wikipedia.org") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = address.isNotBlank(),
                    onClick = {
                        onUpdateItems(
                            FlexSidebarConfig.addItem(
                                items,
                                FlexSidebarConfig.websiteItem(name, address),
                            ),
                        )
                        showAddWebsiteDialog = false
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddWebsiteDialog = false }) { Text("Cancel") }
            },
        )
    }
}
