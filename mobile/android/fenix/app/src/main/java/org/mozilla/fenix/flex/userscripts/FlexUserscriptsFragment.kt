/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.userscripts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import org.mozilla.fenix.flex.ui.FlexAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import java.util.UUID
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * Userscripts manager screen reachable from `Extra settings > Userscripts` and Flex `☰` menu.
 */
class FlexUserscriptsFragment : Fragment() {

    override fun onResume() {
        super.onResume()
        showToolbar("Userscripts")
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val store = FlexUserscriptStore(requireContext())
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                FirefoxTheme {
                    FlexUserscriptsScreen(store = store)
                }
            }
        }
    }
}

@Composable
fun FlexUserscriptsScreen(store: FlexUserscriptStore) {
    var scripts by remember { mutableStateOf(store.getAll()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingScript by remember { mutableStateOf<FlexUserscript?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .then(LocalFlexKustomTextureModifier.current)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Manage JavaScript userscripts that run on matching pages.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { showAddDialog = true }) {
                    Text("+ New")
                }
            }

            if (scripts.isEmpty()) {
                Text(
                    text = "No userscripts yet. Tap + New to add one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                scripts.forEach { script ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(script.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Matches: ${script.matchPattern}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = script.enabled,
                                    onCheckedChange = { enabled ->
                                        store.setEnabled(script.id, enabled)
                                        scripts = store.getAll()
                                    },
                                )
                                TextButton(
                                    onClick = { editingScript = script },
                                ) { Text("Edit") }
                                TextButton(
                                    onClick = {
                                        store.delete(script.id)
                                        scripts = store.getAll()
                                    },
                                ) { Text("Delete") }
                            }
                            Text(
                                text = script.code.take(120),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingScript != null) {
        val target = editingScript
        var name by remember(target?.id) { mutableStateOf(target?.name ?: "") }
        var pattern by remember(target?.id) { mutableStateOf(target?.matchPattern ?: "*://*/*") }
        var code by remember(target?.id) { mutableStateOf(target?.code ?: "") }
        FlexAlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingScript = null
            },
            title = { Text(if (target == null) "New userscript" else "Edit userscript") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = { Text("URL match pattern") },
                        placeholder = { Text("*://*/* or example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("JavaScript code") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && code.isNotBlank(),
                    onClick = {
                        store.save(
                            FlexUserscript(
                                id = target?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                matchPattern = pattern.trim().ifEmpty { "*://*/*" },
                                code = code.trim(),
                                enabled = target?.enabled ?: true,
                            ),
                        )
                        scripts = store.getAll()
                        showAddDialog = false
                        editingScript = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        editingScript = null
                    },
                ) { Text("Cancel") }
            },
        )
    }
}
