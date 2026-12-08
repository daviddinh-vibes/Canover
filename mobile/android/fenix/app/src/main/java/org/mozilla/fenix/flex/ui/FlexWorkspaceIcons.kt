/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.R

/**
 * Metadata for one of the 18 Canover Flex workspace icons (from `workspaceicons/`),
 * carrying both the light-stroke (`#FFFFFF`, for dark surfaces) and manual dark-stroke
 * (`#1C1B1F`, for light surfaces) vector drawable resources.
 */
data class FlexWorkspaceIconSpec(
    val key: String,
    val label: String,
    @DrawableRes val lightStrokeRes: Int,
    @DrawableRes val darkStrokeRes: Int,
)

/**
 * Registry of all 18 workspace icons (with both light-stroke and manual dark-stroke variants).
 */
object FlexWorkspaceIcons {
    val all: List<FlexWorkspaceIconSpec> = listOf(
        FlexWorkspaceIconSpec("personal", "Personal", R.drawable.ic_flex_ws_personal, R.drawable.ic_flex_ws_personal_dark),
        FlexWorkspaceIconSpec("work", "Work", R.drawable.ic_flex_ws_work, R.drawable.ic_flex_ws_work_dark),
        FlexWorkspaceIconSpec("book", "Book", R.drawable.ic_flex_ws_book, R.drawable.ic_flex_ws_book_dark),
        FlexWorkspaceIconSpec("bag", "Bag", R.drawable.ic_flex_ws_bag, R.drawable.ic_flex_ws_bag_dark),
        FlexWorkspaceIconSpec("media", "Media", R.drawable.ic_flex_ws_media, R.drawable.ic_flex_ws_media_dark),
        FlexWorkspaceIconSpec("social", "Social", R.drawable.ic_flex_ws_social, R.drawable.ic_flex_ws_social_dark),
        FlexWorkspaceIconSpec("traveling", "Traveling", R.drawable.ic_flex_ws_traveling, R.drawable.ic_flex_ws_traveling_dark),
        FlexWorkspaceIconSpec("wallet", "Wallet", R.drawable.ic_flex_ws_wallet, R.drawable.ic_flex_ws_wallet_dark),
        FlexWorkspaceIconSpec("rchve", "Archive", R.drawable.ic_flex_ws_rchve, R.drawable.ic_flex_ws_rchve_dark),
        FlexWorkspaceIconSpec("crown", "Crown", R.drawable.ic_flex_ws_crown, R.drawable.ic_flex_ws_crown_dark),
        FlexWorkspaceIconSpec("crown2", "Crown 2", R.drawable.ic_flex_ws_crown2, R.drawable.ic_flex_ws_crown2_dark),
        FlexWorkspaceIconSpec("moon", "Moon", R.drawable.ic_flex_ws_moon, R.drawable.ic_flex_ws_moon_dark),
        FlexWorkspaceIconSpec("sun", "Sun", R.drawable.ic_flex_ws_sun, R.drawable.ic_flex_ws_sun_dark),
        FlexWorkspaceIconSpec("sunset", "Sunset", R.drawable.ic_flex_ws_sunset, R.drawable.ic_flex_ws_sunset_dark),
        FlexWorkspaceIconSpec("sparkle", "Sparkle", R.drawable.ic_flex_ws_sparkle, R.drawable.ic_flex_ws_sparkle_dark),
        FlexWorkspaceIconSpec("sparkle2", "Sparkle 2", R.drawable.ic_flex_ws_sparkle2, R.drawable.ic_flex_ws_sparkle2_dark),
        FlexWorkspaceIconSpec("sparkle3", "Sparkle 3", R.drawable.ic_flex_ws_sparkle3, R.drawable.ic_flex_ws_sparkle3_dark),
        FlexWorkspaceIconSpec("sparkle4", "Sparkle 4", R.drawable.ic_flex_ws_sparkle4, R.drawable.ic_flex_ws_sparkle4_dark),
    )

    private val byKey: Map<String, FlexWorkspaceIconSpec> = all.associateBy { it.key }

    fun find(key: String?): FlexWorkspaceIconSpec? = key?.let { byKey[it] }

    @DrawableRes
    fun drawableFor(key: String?, isDarkSurface: Boolean): Int? {
        val spec = find(key) ?: return null
        return if (isDarkSurface) spec.lightStrokeRes else spec.darkStrokeRes
    }
}

/**
 * Renders the assigned workspace icon using the light-stroke (`#FFFFFF`) asset on dark surfaces
 * and the manual dark-stroke (`#1C1B1F`) asset on light surfaces, falling back to
 * [FlexWorkspacesGridIcon] when no icon is assigned.
 */
@Composable
fun FlexWorkspaceAssignedIcon(
    iconKey: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    surfaceColor: Color = MaterialTheme.colorScheme.surface,
    fallbackTint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val isDarkSurface = surfaceColor.luminance() < 0.45f
    val drawableRes = FlexWorkspaceIcons.drawableFor(iconKey, isDarkSurface = isDarkSurface)
    if (drawableRes != null) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = contentDescription,
            modifier = modifier.size(size),
        )
    } else {
        FlexWorkspacesGridIcon(
            tint = fallbackTint,
            modifier = modifier.size(size),
        )
    }
}
