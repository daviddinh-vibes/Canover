/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu.compose

import androidx.annotation.IdRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.DialogFragment
import androidx.navigation.fragment.findNavController
import mozilla.components.concept.engine.utils.ABOUT_HOME_URL
import mozilla.components.compose.menu.CanoverMenuPalette
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.NavGraphDirections
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.menu.MenuAccessPoint
import org.mozilla.fenix.designsystem.CanoverMenuChromeStyle
import org.mozilla.fenix.designsystem.canoverMenuChromeStyle
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.runIfFragmentIsAttached
import org.mozilla.fenix.theme.FirefoxTheme
import org.mozilla.fenix.theme.canoverVelvetBackground

/** Controls whether Canover's compact Opera-GX / Arc-inspired menu theme is active. */
internal val LocalCanoverMenuStyle = staticCompositionLocalOf { false }

internal val CanoverMenuTileShape = RoundedCornerShape(24.dp)
internal val CanoverMenuGroupShape = RoundedCornerShape(24.dp)

@Composable
internal fun canoverMenuLabelTextColor(
    state: MenuItemState,
    isCanoverStyle: Boolean = LocalCanoverMenuStyle.current,
): Color =
    when (state) {
        MenuItemState.ACTIVE ->
            if (isCanoverStyle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
        MenuItemState.WARNING -> MaterialTheme.colorScheme.error
        MenuItemState.DISABLED -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
        else -> MaterialTheme.colorScheme.onSurface
    }

@Composable
internal fun canoverMenuIconTint(
    state: MenuItemState,
    isCanoverStyle: Boolean = LocalCanoverMenuStyle.current,
): Color =
    when (state) {
        MenuItemState.ACTIVE ->
            if (isCanoverStyle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
        MenuItemState.WARNING -> MaterialTheme.colorScheme.error
        MenuItemState.CRITICAL -> Color.Unspecified
        MenuItemState.DISABLED -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

/** Maps Canover menu chrome tokens into the `mozilla.components.compose.menu` palette. */
@Composable
internal fun CanoverMenuChromeStyle.toComponentPalette(): CanoverMenuPalette =
    CanoverMenuPalette(
        sheetColor = sheetContainerColor,
        groupColor = groupContainerColor,
        tileColor = quickTileContainerColor,
        borderColor = borderColor,
    )

/**
 * Shared top command strip shown inside Canover's menu sheet: quick search trigger + New Tab.
 */
@Composable
internal fun CanoverQuickCommandBar(
    currentUrl: String?,
    onQuickSearchClick: () -> Unit,
    onNewTabClick: () -> Unit,
    showSiteInfo: Boolean = false,
    isSiteSecure: Boolean = true,
    onSiteInfoClick: () -> Unit = {},
    showAiPageAssistant: Boolean = false,
    onAiPageAssistantClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val canoverStyle = MaterialTheme.colorScheme.canoverMenuChromeStyle()
    val defaultSearchLabel = stringResource(R.string.canover_menu_quick_search)
    val searchLabel =
        currentUrl
            ?.takeIf { it.isNotBlank() && it != ABOUT_HOME_URL }
            ?.let { URLStringUtils.toDisplayUrl(it).toString() }
            ?: defaultSearchLabel
    val newTabDescription = stringResource(R.string.canover_menu_new_tab)
    val siteInfoDescription = stringResource(R.string.canover_menu_site_info)
    val aiPageAssistantDescription = stringResource(R.string.canover_ai_menu_entry)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onQuickSearchClick,
            modifier =
                Modifier.weight(1f)
                    .height(54.dp)
                    .clip(CanoverMenuTileShape),
            shape = CanoverMenuTileShape,
            color = canoverStyle.quickTileContainerColor,
            border = BorderStroke(1.dp, canoverStyle.borderColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .canoverVelvetBackground(intensity = 0.70f)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(id = iconsR.drawable.mozac_ic_search_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = searchLabel,
                    modifier = Modifier.weight(1f),
                    style = FirefoxTheme.typography.body2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showSiteInfo) {
                    androidx.compose.material3.IconButton(
                        onClick = onSiteInfoClick,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isSiteSecure) iconsR.drawable.mozac_ic_lock_24 else iconsR.drawable.mozac_ic_globe_24,
                            ),
                            contentDescription = siteInfoDescription,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        CanoverQuickSquareAction(
            iconRes = iconsR.drawable.mozac_ic_plus_24,
            contentDescription = newTabDescription,
            style = canoverStyle,
            onClick = onNewTabClick,
        )

        if (showAiPageAssistant) {
            CanoverQuickSquareAction(
                iconRes = iconsR.drawable.mozac_ic_sparkle_24,
                contentDescription = aiPageAssistantDescription,
                style = canoverStyle,
                onClick = onAiPageAssistantClick,
            )
        }
    }
}

@Composable
private fun CanoverQuickSquareAction(
    iconRes: Int,
    contentDescription: String,
    style: CanoverMenuChromeStyle,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(54.dp).clip(CanoverMenuTileShape),
        shape = CanoverMenuTileShape,
        color = style.quickTileContainerColor,
        border = BorderStroke(1.dp, style.borderColor),
    ) {
        Row(
            modifier = Modifier.canoverVelvetBackground(intensity = 0.70f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Opens the address bar search overlay from a menu bottom sheet. */
internal fun DialogFragment.openCanoverMenuSearch(
    @IdRes currentDestinationId: Int,
    accessPoint: MenuAccessPoint,
    sessionId: String?,
) = runIfFragmentIsAttached {
    if (accessPoint == MenuAccessPoint.Home) {
        dismissAllowingStateLoss()
        requireComponents.appStore.dispatch(AppAction.SearchAction.SearchStarted())
    } else {
        val navController = findNavController()
        dismissAllowingStateLoss()
        navController.nav(
            currentDestinationId,
            NavGraphDirections.actionGlobalHome(
                focusOnAddressBar = true,
                sessionToStartSearchFor = sessionId,
            ),
        )
    }
}

/** Opens a new normal or private tab on the Canover homepage from a menu bottom sheet. */
internal fun DialogFragment.openCanoverMenuNewTab(
    @IdRes currentDestinationId: Int,
    privateTab: Boolean,
) = runIfFragmentIsAttached {
    val navController = findNavController()
    dismissAllowingStateLoss()
    (activity as? HomeActivity)?.browsingModeManager?.mode =
        if (privateTab) BrowsingMode.Private else BrowsingMode.Normal
    requireComponents.useCases.fenixBrowserUseCases.addNewHomepageTab(private = privateTab)
    navController.nav(
        currentDestinationId,
        NavGraphDirections.actionGlobalHome(focusOnAddressBar = false),
    )
}

private const val DISABLED_ALPHA = 0.38f
