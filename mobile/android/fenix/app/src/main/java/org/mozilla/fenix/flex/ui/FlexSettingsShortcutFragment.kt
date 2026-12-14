/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import androidx.navigation.fragment.findNavController
import mozilla.components.support.base.feature.UserInteractionHandler
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.flex.data.FlexNewTabStore
import org.mozilla.fenix.theme.FirefoxTheme

/** Flex-only settings screen that shows the Canover Flex icon shortcut option. */
class FlexSettingsShortcutFragment : Fragment(), UserInteractionHandler {

    private val newTabStore: FlexNewTabStore by lazy {
        FlexNewTabStore(requireContext())
    }

    override fun onBackPressed(): Boolean {
        findNavController().navigateUp()
        return true
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return content {
            FirefoxTheme {
                FlexSettingsShortcutScreen(
                    newTabShortcuts = newTabStore.getShortcuts(),
                    onAddFlexIconShortcut = {
                        newTabStore.addShortcut(
                            name = getString(R.string.flex_home_title),
                            rawUrl = getString(R.string.flex_home_search_hint),
                            icon = "",
                        )
                        requireActivity().recreate()
                    },
                    onBack = { findNavController().navigateUp() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        showToolbar("Canover Flex shortcuts")
    }

    companion object {
        private const val TAG = "FlexSettingsShortcutFragment"
    }
}
