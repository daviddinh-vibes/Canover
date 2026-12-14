/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.R
import org.mozilla.fenix.flex.data.FlexFastActionSide
import org.mozilla.fenix.flex.data.FlexFastActionTap
import org.mozilla.fenix.flex.data.FlexWorkspace

/** Actions the Fast action button can request from the home screen. */
enum class FlexFastActionButtonAction {
    NEW_TAB,
    OPEN_TABS,
    OPEN_SETTINGS,
    RELOAD,
    OPEN_MORE,
}

/**
 * Canover Flex workspace dashboard (`flexHomeFragment`):
 * search entry, recent workspaces grid, create workspace dialog, and empty state.
 */
@Composable
fun FlexHomeScreen(
    workspaces: List<FlexWorkspace>,
    onSearchOrNavigate: (String) -> Unit,
    onOpenWorkspace: (String) -> Unit,
    onCreateWorkspace: (name: String, accent: String, iconKey: String?) -> Unit,
    modifier: Modifier = Modifier,
    fastActionEnabled: Boolean = true,
    fastActionSide: FlexFastActionSide = FlexFastActionSide.MIDDLE,
    fastActionBolt: Boolean = false,
    fastActionTap: FlexFastActionTap = FlexFastActionTap.RECENT,
    onFastAction: (FlexFastActionButtonAction) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = modifier
                .fillMaxSize()
                .testTag("flex_home_screen"),
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
            ) { paddingValues ->
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.flex_home_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("flex_home_new_workspace_button"),
                    ) {
                        Text(stringResource(R.string.flex_home_new_workspace))
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.flex_home_search_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (query.isNotBlank()) {
                                onSearchOrNavigate(query.trim())
                            }
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_home_search_input"),
                )

                if (workspaces.isEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("flex_home_empty_state"),
                    ) {
                        Text(
                            text = stringResource(R.string.flex_home_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = stringResource(R.string.flex_home_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.flex_home_recent_workspaces),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 200.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        items(workspaces, key = { it.id }) { workspace ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(role = Role.Button) { onOpenWorkspace(workspace.id) }
                                    .testTag("flex_home_ws_${workspace.id}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(16.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(accentColorForToken(workspace.accent)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = workspace.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${workspace.panes.size} pane(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }

            FlexFastActionButton(
                enabled = fastActionEnabled,
                side = fastActionSide,
                bolt = fastActionBolt,
                tapMode = fastActionTap,
                tabs = emptyList(),
                selectedTabId = null,
                onSwitchTab = { onFastAction(FlexFastActionButtonAction.NEW_TAB) },
                onOpenTabs = { onFastAction(FlexFastActionButtonAction.OPEN_TABS) },
                onOpenSettings = { onFastAction(FlexFastActionButtonAction.OPEN_SETTINGS) },
                onReload = { onFastAction(FlexFastActionButtonAction.RELOAD) },
                onOpenMore = { onFastAction(FlexFastActionButtonAction.OPEN_MORE) },
            )
    }

    if (showCreateDialog) {
        FlexCreateWorkspaceDialog(
            onConfirm = { name, accent, iconKey ->
                showCreateDialog = false
                onCreateWorkspace(name, accent, iconKey)
            },
            onDismiss = { showCreateDialog = false },
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FlexCreateWorkspaceDialog(
    onConfirm: (name: String, accent: String, iconKey: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var accent by remember { mutableStateOf("velvet") }
    var selectedIcon by remember { mutableStateOf<String?>(null) }
    val accents = listOf("velvet", "cobalt", "mint", "amber", "violet")

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.flex_workspace_create_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()).testTag("flex_create_ws_dialog"),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.flex_workspace_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("flex_create_ws_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accents.forEach { token ->
                        Box(
                            modifier = Modifier
                                .size(if (accent == token) 32.dp else 26.dp)
                                .clip(CircleShape)
                                .background(accentColorForToken(token))
                                .clickable { accent = token },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.flex_home_workspace_icon_label),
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
                            border = BorderStroke(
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
                                .testTag("flex_create_ws_icon_${spec.key}"),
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
                onClick = { onConfirm(name.trim().ifEmpty { "Workspace" }, accent, selectedIcon) },
                modifier = Modifier.testTag("flex_create_ws_confirm"),
            ) {
                Text(stringResource(R.string.flex_workspace_create_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.flex_workspace_cancel))
            }
        },
    )
}
