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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import org.mozilla.fenix.flex.data.FlexPanelType
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.flex.theme.LocalFlexKustomCornerRadius
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier

/**
 * Docked side panel host for Canover Flex (Phases F2 + F4).
 *
 * Hosts:
 * - Workspaces & Tabs panel (create, reorder, switch, delete, open tab in split pane)
 * - Bookmarks library panel (searchable, open in focused pane or split pane)
 * - History library panel (searchable, open in focused pane or split pane)
 * - Panel width resize controls (`−` / `+`)
 */
@Suppress("LongParameterList")
@Composable
fun FlexPanelHost(
    activePanel: FlexPanelType,
    workspaces: List<FlexWorkspace>,
    activeWorkspaceId: String?,
    activeWorkspaceTabs: List<FlexTabUiItem>,
    workspaceIcons: Map<String, String> = emptyMap(),
    bookmarks: List<FlexBookmarkItem> = emptyList(),
    history: List<FlexHistoryItem> = emptyList(),
    panelWidth: Dp = 280.dp,
    onResizePanelWidth: (deltaDp: Int) -> Unit = {},
    onSelectPanel: (FlexPanelType) -> Unit,
    onSelectWorkspace: (String) -> Unit,
    onPickWorkspaceIcon: (workspaceId: String, iconKey: String?) -> Unit = { _, _ -> },
    onCreateWorkspace: () -> Unit,
    onDeleteWorkspace: (String) -> Unit,
    onReorderWorkspace: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenUrlInFocusedPane: (String) -> Unit = {},
    onOpenUrlInNewPane: (String) -> Unit = {},
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardRadius = LocalFlexKustomCornerRadius.current ?: 12.dp
    var iconPickerWorkspaceId by remember { mutableStateOf<String?>(null) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        modifier = modifier
            .width(panelWidth)
            .fillMaxHeight()
            .testTag("flex_panel_host"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .then(LocalFlexKustomTextureModifier.current)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Panel header: tabs + resize + close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    PanelTabChip(
                        label = stringResource(R.string.flex_panel_tabs_tab),
                        selected = activePanel == FlexPanelType.TABS,
                        tag = "flex_panel_tab_tabs",
                        onClick = { onSelectPanel(FlexPanelType.TABS) },
                    )
                    PanelTabChip(
                        label = stringResource(R.string.flex_panel_workspaces_tab),
                        selected = activePanel == FlexPanelType.WORKSPACES,
                        tag = "flex_panel_tab_workspaces",
                        onClick = { onSelectPanel(FlexPanelType.WORKSPACES) },
                    )
                    PanelTabChip(
                        label = stringResource(R.string.flex_panel_bookmarks_tab),
                        selected = activePanel == FlexPanelType.BOOKMARKS,
                        tag = "flex_panel_tab_bookmarks",
                        onClick = { onSelectPanel(FlexPanelType.BOOKMARKS) },
                    )
                    PanelTabChip(
                        label = stringResource(R.string.flex_panel_history_tab),
                        selected = activePanel == FlexPanelType.HISTORY,
                        tag = "flex_panel_tab_history",
                        onClick = { onSelectPanel(FlexPanelType.HISTORY) },
                    )
                }
                TextButton(
                    onClick = { onResizePanelWidth(-32) },
                    modifier = Modifier.testTag("flex_panel_narrow_button"),
                ) { Text("−") }
                TextButton(
                    onClick = { onResizePanelWidth(32) },
                    modifier = Modifier.testTag("flex_panel_widen_button"),
                ) { Text("+") }
                val closeDesc = stringResource(R.string.flex_panel_close)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onClosePanel)
                        .semantics { contentDescription = closeDesc }
                        .testTag("flex_panel_close_button"),
                ) {
                    FlexCloseIcon(tint = MaterialTheme.colorScheme.onSurface)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (activePanel) {
                FlexPanelType.WORKSPACES -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        OutlinedButton(
                            onClick = onCreateWorkspace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("flex_panel_new_workspace"),
                        ) {
                            Text("+ ${stringResource(R.string.flex_home_new_workspace)}")
                        }

                        workspaces.forEachIndexed { index, ws ->
                            val isSelected = ws.id == activeWorkspaceId
                            Surface(
                                shape = RoundedCornerShape(cardRadius),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(cardRadius))
                                    .clickable(role = Role.Button) { onSelectWorkspace(ws.id) }
                                    .testTag("flex_panel_ws_${ws.id}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(role = Role.Button) { iconPickerWorkspaceId = ws.id }
                                            .testTag("flex_ws_icon_pick_${ws.id}"),
                                    ) {
                                        FlexWorkspaceAssignedIcon(
                                            iconKey = workspaceIcons[ws.id],
                                            contentDescription = null,
                                            size = 20.dp,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(accentColorForToken(ws.accent)),
                                    )
                                    Text(
                                        text = ws.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        enabled = index > 0,
                                        onClick = { onReorderWorkspace(index, index - 1) },
                                        modifier = Modifier.testTag("flex_ws_up_${ws.id}"),
                                    ) { Text("↑") }
                                    TextButton(
                                        enabled = index < workspaces.lastIndex,
                                        onClick = { onReorderWorkspace(index, index + 1) },
                                        modifier = Modifier.testTag("flex_ws_down_${ws.id}"),
                                    ) { Text("↓") }
                                    TextButton(onClick = { onDeleteWorkspace(ws.id) }) {
                                        Text("×")
                                    }
                                }
                            }
                        }

                    }
                }

                FlexPanelType.TABS -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .testTag("flex_tabs_panel"),
                    ) {
                        if (activeWorkspaceTabs.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.flex_tab_new),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            activeWorkspaceTabs.forEach { tab ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (tab.isSelected) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                Color.Transparent
                                            },
                                        )
                                        .clickable(role = Role.Button) { onSelectTab(tab.id) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .testTag("flex_panel_tab_${tab.id}"),
                                ) {
                                    FlexTabsIconSmall(
                                        tint = if (tab.isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    Text(
                                        text = tab.title.ifBlank { tab.url.ifBlank { tab.id.take(6) } },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { onOpenUrlInNewPane(tab.url) }) {
                                        Text("⊞")
                                    }
                                    TextButton(onClick = { onCloseTab(tab.id) }) {
                                        Text("×")
                                    }
                                }
                            }
                        }
                    }
                }

                FlexPanelType.BOOKMARKS -> {
                    var filter by remember { mutableStateOf("") }
                    val filtered = remember(bookmarks, filter) {
                        val q = filter.trim().lowercase()
                        if (q.isEmpty()) bookmarks else bookmarks.filter {
                            it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth().testTag("flex_bookmarks_panel"),
                    ) {
                        OutlinedTextField(
                            value = filter,
                            onValueChange = { filter = it },
                            placeholder = { Text("Search bookmarks") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("flex_bookmarks_search"),
                        )
                        if (filtered.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            ) {
                                Text(
                                    text = "No bookmarks",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            ) {
                                filtered.forEach { item ->
                                    LibraryRow(
                                        title = item.title,
                                        subtitle = item.url,
                                        tag = "flex_bookmark_${item.guid}",
                                        onOpen = { onOpenUrlInFocusedPane(item.url) },
                                        onOpenInSplit = { onOpenUrlInNewPane(item.url) },
                                    )
                                }
                            }
                        }
                    }
                }

                FlexPanelType.HISTORY -> {
                    var filter by remember { mutableStateOf("") }
                    val filtered = remember(history, filter) {
                        val q = filter.trim().lowercase()
                        if (q.isEmpty()) history else history.filter {
                            it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth().testTag("flex_history_panel"),
                    ) {
                        OutlinedTextField(
                            value = filter,
                            onValueChange = { filter = it },
                            placeholder = { Text("Search history") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("flex_history_search"),
                        )
                        if (filtered.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            ) {
                                Text(
                                    text = "No history entries",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            ) {
                                filtered.forEachIndexed { idx, item ->
                                    LibraryRow(
                                        title = item.title,
                                        subtitle = item.url,
                                        tag = "flex_history_$idx",
                                        onOpen = { onOpenUrlInFocusedPane(item.url) },
                                        onOpenInSplit = { onOpenUrlInNewPane(item.url) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (iconPickerWorkspaceId != null) {
        val targetId = iconPickerWorkspaceId!!
        val target = workspaces.firstOrNull { it.id == targetId }
        FlexWorkspaceIconPickerDialog(
            workspaceName = target?.name ?: "",
            initialIconKey = workspaceIcons[targetId],
            onConfirm = { key ->
                onPickWorkspaceIcon(targetId, key)
                iconPickerWorkspaceId = null
            },
            onDismiss = { iconPickerWorkspaceId = null },
        )
    }
}

@Composable
private fun LibraryRow(
    title: String,
    subtitle: String,
    tag: String,
    onOpen: () -> Unit,
    onOpenInSplit: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onOpen)
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onOpenInSplit,
                modifier = Modifier.testTag("${tag}_split"),
            ) {
                Text("⊞")
            }
        }
    }
}

@Composable
private fun PanelTabChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

internal fun accentColorForToken(token: String): Color = when (token.lowercase()) {
    "velvet" -> Color(0xFFB71C1C)
    "cobalt" -> Color(0xFF2962FF)
    "mint" -> Color(0xFF00BFA5)
    "amber" -> Color(0xFFFFA000)
    "violet" -> Color(0xFF7C4DFF)
    else -> Color(0xFF5C6BC0)
}

@Composable
private fun FlexTabsIconSmall(tint: Color) {
    androidx.compose.foundation.Canvas(modifier = Modifier.size(16.dp)) {
        val sw = size.minDimension * 0.1f
        drawRoundRect(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.14f, size.height * 0.34f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.68f, size.height * 0.56f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * 0.12f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw),
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.36f, size.height * 0.16f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.86f, size.height * 0.16f),
            strokeWidth = sw,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.86f, size.height * 0.16f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.86f, size.height * 0.66f),
            strokeWidth = sw,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}


@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FlexWorkspaceIconPickerDialog(
    workspaceName: String,
    initialIconKey: String?,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedIcon by remember(initialIconKey) { mutableStateOf(initialIconKey) }
    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = workspaceName.ifBlank { "Workspace" }) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("flex_ws_icon_picker"),
            ) {
                Text(
                    text = "Workspace icon",
                    style = MaterialTheme.typography.titleSmall,
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    maxItemsInEachRow = 6,
                ) {
                    FlexWorkspaceIcons.all.forEach { spec ->
                        val isSelected = selectedIcon == spec.key
                        val chipBg = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = chipBg,
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) { selectedIcon = spec.key }
                                .semantics { contentDescription = spec.label }
                                .testTag("flex_ws_icon_choice_${spec.key}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FlexWorkspaceAssignedIcon(
                                    iconKey = spec.key,
                                    contentDescription = spec.label,
                                    size = 20.dp,
                                    surfaceColor = chipBg,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedIcon) },
                modifier = Modifier.testTag("flex_ws_icon_picker_confirm"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
