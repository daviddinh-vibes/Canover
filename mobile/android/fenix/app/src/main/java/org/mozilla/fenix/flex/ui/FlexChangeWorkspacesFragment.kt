/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.flex.data.FlexPreferences
import org.mozilla.fenix.flex.data.FlexWorkspace
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * Full-screen workspace manager accessible from `Settings > Change workspaces` and `||| > Change workspaces`.
 * Allows adding, editing (renaming + assigning an icon from `workspaceicons/`), and deleting workspaces.
 */
class FlexChangeWorkspacesFragment : Fragment() {

    override fun onResume() {
        super.onResume()
        showToolbar(getString(R.string.preferences_flex_change_workspaces))
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val repository = requireComponents.flexWorkspaceRepository
        val flexPrefs = FlexPreferences(requireContext())

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                FirefoxTheme {
                    val workspaces by repository.observeActiveWorkspaces()
                        .collectAsState(initial = emptyList())
                    var workspaceIcons by remember { mutableStateOf(flexPrefs.workspaceIcons) }

                    FlexChangeWorkspacesScreen(
                        workspaces = workspaces,
                        workspaceIcons = workspaceIcons,
                        onAddWorkspace = { name, iconKey ->
                            viewLifecycleOwner.lifecycleScope.launch {
                                val created = repository.createWorkspace(
                                    name = name,
                                    sidebarSide = flexPrefs.sidebarSide,
                                )
                                flexPrefs.setWorkspaceIcon(created.id, iconKey)
                                workspaceIcons = flexPrefs.workspaceIcons
                            }
                        },
                        onEditWorkspace = { workspaceId, newName, newIconKey ->
                            viewLifecycleOwner.lifecycleScope.launch {
                                repository.renameWorkspace(workspaceId, newName)
                                flexPrefs.setWorkspaceIcon(workspaceId, newIconKey)
                                workspaceIcons = flexPrefs.workspaceIcons
                            }
                        },
                        onDeleteWorkspace = { workspaceId ->
                            if (workspaces.size > 1) {
                                viewLifecycleOwner.lifecycleScope.launch {
                                    repository.deleteWorkspace(workspaceId, closeTabs = true)
                                    flexPrefs.setWorkspaceIcon(workspaceId, null)
                                    workspaceIcons = flexPrefs.workspaceIcons
                                    if (flexPrefs.lastWorkspaceId == workspaceId) {
                                        flexPrefs.lastWorkspaceId = null
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun FlexChangeWorkspacesScreen(
    workspaces: List<FlexWorkspace>,
    workspaceIcons: Map<String, String>,
    onAddWorkspace: (name: String, iconKey: String?) -> Unit,
    onEditWorkspace: (workspaceId: String, newName: String, newIconKey: String?) -> Unit,
    onDeleteWorkspace: (workspaceId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<FlexWorkspace?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("flex_change_workspaces_screen"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("flex_change_ws_add"),
            ) {
                Text("+ Add workspace")
            }

            workspaces.forEach { ws ->
                val iconKey = workspaceIcons[ws.id]
                val cardSurface = MaterialTheme.colorScheme.surfaceContainerHigh
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_change_ws_row_${ws.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        ) {
                            FlexWorkspaceAssignedIcon(
                                iconKey = iconKey,
                                contentDescription = ws.name,
                                size = 22.dp,
                                surfaceColor = cardSurface,
                                fallbackTint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = ws.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { editingWorkspace = ws },
                            modifier = Modifier.testTag("flex_change_ws_edit_${ws.id}"),
                        ) {
                            Text("Edit")
                        }
                        TextButton(
                            enabled = workspaces.size > 1,
                            onClick = { onDeleteWorkspace(ws.id) },
                            modifier = Modifier.testTag("flex_change_ws_delete_${ws.id}"),
                        ) {
                            Text(
                                text = "Delete",
                                color = if (workspaces.size > 1) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        FlexWorkspaceEditorDialog(
            title = "Add workspace",
            initialName = "",
            initialIconKey = null,
            confirmLabel = "Add",
            onConfirm = { name, iconKey ->
                onAddWorkspace(name, iconKey)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    editingWorkspace?.let { target ->
        FlexWorkspaceEditorDialog(
            title = "Edit workspace",
            initialName = target.name,
            initialIconKey = workspaceIcons[target.id],
            confirmLabel = "Save",
            onConfirm = { newName, newIconKey ->
                onEditWorkspace(target.id, newName, newIconKey)
                editingWorkspace = null
            },
            onDismiss = { editingWorkspace = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlexWorkspaceEditorDialog(
    title: String,
    initialName: String,
    initialIconKey: String?,
    confirmLabel: String,
    onConfirm: (name: String, iconKey: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedIcon by remember { mutableStateOf(initialIconKey) }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("flex_ws_editor_dialog"),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Workspace name") },
                    placeholder = { Text("e.g. Work") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flex_ws_editor_name"),
                )

                Text(
                    text = "Workspace icon",
                    style = MaterialTheme.typography.titleSmall,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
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
                                .testTag("flex_ws_icon_pick_${spec.key}"),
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
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim(), selectedIcon) },
                modifier = Modifier.testTag("flex_ws_editor_confirm"),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
