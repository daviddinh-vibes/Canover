/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.launch
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.flex.FlexEdition
import org.mozilla.fenix.flex.data.FlexPreferences
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * Canover Flex workspace dashboard destination (`flexHomeFragment`).
 * Only reachable when [FlexEdition.isWorkspacesEnabled] is true.
 */
class FlexHomeFragment : Fragment() {

    private lateinit var flexPrefs: FlexPreferences
    private var autoOpenedLastWorkspace = false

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
        flexPrefs = FlexPreferences(requireContext())

        if (!autoOpenedLastWorkspace && flexPrefs.openLastWorkspaceOnLaunch) {
            val lastId = flexPrefs.lastWorkspaceId
            if (!lastId.isNullOrBlank()) {
                autoOpenedLastWorkspace = true
                viewLifecycleOwner.lifecycleScope.launch {
                    if (repository.getWorkspace(lastId) != null && isAdded) {
                        openWorkspace(lastId)
                    }
                }
            }
        }

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                FirefoxTheme {
                    val workspaces by repository.observeActiveWorkspaces()
                        .collectAsState(initial = emptyList())

                    FlexHomeScreen(
                        workspaces = workspaces,
                        fastActionEnabled = flexPrefs.fastActionEnabled,
                        fastActionSide = flexPrefs.fastActionSide,
                        fastActionBolt = flexPrefs.fastActionBolt,
                        fastActionTap = flexPrefs.fastActionTap,
                        onFastAction = { action ->
                            when (action) {
                                FlexFastActionButtonAction.NEW_TAB -> {
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        components.useCases.tabsUseCases.addTab(
                                            url = "about:blank",
                                            selectTab = true,
                                            startLoading = false,
                                        )
                                        val lastId = flexPrefs.lastWorkspaceId
                                        if (!lastId.isNullOrBlank() && repository.getWorkspace(lastId) != null) {
                                            openWorkspace(lastId)
                                        }
                                    }
                                }
                                FlexFastActionButtonAction.OPEN_SETTINGS ->
                                    findNavController().navigate(R.id.settingsFragment)
                                FlexFastActionButtonAction.OPEN_TABS,
                                FlexFastActionButtonAction.OPEN_MORE,
                                FlexFastActionButtonAction.RELOAD -> {
                                    val lastId = flexPrefs.lastWorkspaceId
                                    if (!lastId.isNullOrBlank()) {
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            if (repository.getWorkspace(lastId) != null) openWorkspace(lastId)
                                        }
                                    }
                                }
                            }
                        },
                        onSearchOrNavigate = { raw ->
                            val url = normalizeUrl(raw)
                            viewLifecycleOwner.lifecycleScope.launch {
                                val tabId = components.useCases.tabsUseCases.addTab(
                                    url = url,
                                    selectTab = true,
                                    startLoading = true,
                                )
                                // When the FAB is tapped (raw is empty), skip workspace creation
                                // and just open the new tab directly.
                                if (raw.isNotBlank()) {
                                    val ws = repository.createWorkspace(
                                        name = url.removePrefix("https://").removePrefix("http://").substringBefore('/'),
                                        initialTabIds = listOf(tabId),
                                        initialPaneUrls = listOf(url to null),
                                        sidebarSide = flexPrefs.sidebarSide,
                                    )
                                    openWorkspace(ws.id)
                                }
                            }
                        },
                        onOpenWorkspace = ::openWorkspace,
                        onCreateWorkspace = { name, accent, iconKey ->
                            viewLifecycleOwner.lifecycleScope.launch {
                                val ws = repository.createWorkspace(
                                    name = name,
                                    accent = accent,
                                    sidebarSide = flexPrefs.sidebarSide,
                                )
                                flexPrefs.setWorkspaceIcon(ws.id, iconKey)
                                openWorkspace(ws.id)
                            }
                        },
                    )
                }
            }
        }
    }

    private fun openWorkspace(workspaceId: String) {
        flexPrefs.lastWorkspaceId = workspaceId
        val args = Bundle().apply {
            putString(FlexWorkspaceFragment.ARG_WORKSPACE_ID, workspaceId)
        }
        findNavController().navigate(R.id.flexWorkspaceFragment, args)
    }

    companion object {
        internal fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim()
            return when {
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
                else -> "https://duckduckgo.com/?q=${android.net.Uri.encode(trimmed)}"
            }
        }
    }
}
