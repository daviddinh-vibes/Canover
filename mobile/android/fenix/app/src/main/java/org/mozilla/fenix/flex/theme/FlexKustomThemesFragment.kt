/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.theme

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * Full-screen Kustom themes manager reachable from `Settings > Customize > Kustom themes`.
 */
class FlexKustomThemesFragment : Fragment() {

    override fun onResume() {
        super.onResume()
        showToolbar(getString(R.string.preferences_flex_kustom_themes))
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val store = FlexKustomThemeStore(requireContext())
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                FirefoxTheme {
                    val rev = FlexKustomThemeStore.themeRevision.intValue
                    val themes = remember(rev) { store.getAll() }
                    val activeId = remember(rev) { store.activeThemeId }

                    FlexKustomThemesScreen(
                        themes = themes,
                        activeThemeId = activeId,
                        onSaveAndApply = { saved ->
                            store.save(saved)
                            store.activeThemeId = saved.id
                        },
                        onSelectTheme = { id ->
                            store.activeThemeId = id
                        },
                        onDeleteTheme = { id ->
                            store.delete(id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun FlexKustomThemesScreen(
    themes: List<FlexKustomTheme>,
    activeThemeId: String?,
    onSaveAndApply: (FlexKustomTheme) -> Unit,
    onSelectTheme: (String?) -> Unit,
    onDeleteTheme: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("flex_kustom_themes_screen"),
    ) {
        FlexKustomThemesEditorContent(
            themes = themes,
            activeThemeId = activeThemeId,
            onSaveAndApply = onSaveAndApply,
            onSelectTheme = onSelectTheme,
            onDeleteTheme = onDeleteTheme,
            modifier = Modifier
                .fillMaxSize()
                .then(LocalFlexKustomTextureModifier.current)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        )
    }
}
