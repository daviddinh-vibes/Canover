/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.R
import org.mozilla.fenix.flex.theme.LocalFlexKustomCornerRadius
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier
import org.mozilla.fenix.theme.LocalIsShinySilverPurple
import org.mozilla.fenix.theme.SpacePurpleButtonContentColor
import org.mozilla.fenix.theme.canoverSpacePurpleButtonBackground
import org.mozilla.fenix.utils.SystemMotionSettings

/** Lightweight tab presentation model for the Flex desktop top tab strip. */
data class FlexTabUiItem(
    val id: String,
    val title: String,
    val url: String,
    val isSelected: Boolean,
    val isPrivate: Boolean = false,
)

/**
 * Desktop-style top tab strip featuring [FlexCurvedTabShape] semisquircle tabs,
 * per-tab `×` close button, and ONLY the `+` new tab button (split & commands live in the `☰` menu).
 */
@Composable
fun FlexTopTabStrip(
    tabs: List<FlexTabUiItem>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kustomRadius = LocalFlexKustomCornerRadius.current
    val tabShape = remember(kustomRadius) { FlexCurvedTabShape(cornerRadius = kustomRadius ?: 14.dp) }
    val scrollState = rememberScrollState()
    val tabBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val selectedTabId = tabs.firstOrNull { it.isSelected }?.id
    val selectedBounds = selectedTabId?.let { tabBounds[it] }

    // Keep the selected tab (for example a site just migrated from a custom tab) in view
    // when it lands at the end of a long strip.
    LaunchedEffect(
        scrollState.maxValue,
        scrollState.viewportSize,
        tabs.map { it.id },
        selectedTabId,
        selectedBounds,
    ) {
        val id = selectedTabId ?: return@LaunchedEffect
        val bounds = tabBounds[id] ?: return@LaunchedEffect
        val viewport = scrollState.viewportSize
        if (viewport <= 0) return@LaunchedEffect
        if (bounds.first < scrollState.value) {
            scrollState.animateScrollTo(bounds.first.toInt().coerceAtLeast(0))
        } else if (bounds.second > scrollState.value + viewport) {
            scrollState.animateScrollTo((bounds.second.toInt() - viewport).coerceAtLeast(0))
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("flex_top_tab_strip"),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(LocalFlexKustomTextureModifier.current)
                .horizontalScroll(scrollState)
                .padding(start = 8.dp, end = 8.dp, top = 4.dp),
        ) {
            tabs.forEach { tab ->
                val bgColor = if (tab.isSelected) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val borderColor = if (tab.isSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                }
                val closeDesc = stringResource(R.string.flex_tab_close)
                val displayTitle = when {
                    tab.title.isNotBlank() && tab.title != "about:blank" -> tab.title
                    tab.url == "about:blank" || tab.url.isBlank() -> stringResource(R.string.flex_tab_new)
                    else -> tab.url
                }

                Surface(
                    shape = tabShape,
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .height(38.dp)
                        .widthIn(min = 112.dp, max = 200.dp)
                        .onGloballyPositioned { coordinates ->
                            val start = coordinates.positionInParent().x
                            val end = start + coordinates.size.width
                            val next = start to end
                            if (tabBounds[tab.id] != next) tabBounds[tab.id] = next
                        }
                        .clip(tabShape)
                        .clickable(role = Role.Tab) { onSelectTab(tab.id) }
                        .semantics { selected = tab.isSelected }
                        .testTag("flex_tab_${tab.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 14.dp, end = 8.dp),
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onCloseTab(tab.id) }
                                .semantics { contentDescription = closeDesc }
                                .testTag("flex_tab_close_${tab.id}"),
                        ) {
                            FlexCloseIcon(tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            val newTabDesc = stringResource(R.string.flex_tab_new)
            val newTabRadius = kustomRadius ?: 10.dp
            val isSpacePurple = LocalIsShinySilverPurple.current
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .size(32.dp)
                    .clip(RoundedCornerShape(newTabRadius))
                    .then(
                        if (isSpacePurple) {
                            Modifier.canoverSpacePurpleButtonBackground(cornerRadius = newTabRadius)
                        } else {
                            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        },
                    )
                    .clickable(role = Role.Button, onClick = onNewTab)
                    .semantics { contentDescription = newTabDesc }
                    .testTag("flex_tab_new_button"),
            ) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSpacePurple) SpacePurpleButtonContentColor else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/**
 * Compact auto-hiding floating address bar pill tucked under the top tab strip:
 * - Collapsed: strictly a compact `v` chevron button (no URL text).
 * - Expanded: compact rounded-bottom floating pill (`https://example.com`) with no GO button;
 *   submits via keyboard Enter/Go and auto-hides cleanly.
 */
@Composable
fun FlexAutoHideAddressBar(
    currentUrl: String,
    isExpanded: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onSubmitUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    phoneMode: Boolean = false,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { SystemMotionSettings.isReducedMotion(context) }
    var draftUrl by remember { mutableStateOf(if (currentUrl == "about:blank") "" else currentUrl) }

    LaunchedEffect(currentUrl, isExpanded) {
        if (isExpanded) {
            draftUrl = if (currentUrl == "about:blank") "" else currentUrl
        }
    }

    Column(modifier = modifier) {
        if (!isExpanded && !phoneMode) {
            // Strictly compact `v` reveal handle (no URL text)
            val showDesc = stringResource(R.string.flex_address_bar_show)
            val isSpacePurple = LocalIsShinySilverPurple.current
            val handleShape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
            Surface(
                shape = handleShape,
                color = if (isSpacePurple) {
                    androidx.compose.ui.graphics.Color.Transparent
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                },
                border = if (isSpacePurple) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(width = 36.dp, height = 26.dp)
                    .clip(handleShape)
                    .then(
                        if (isSpacePurple) {
                            Modifier.canoverSpacePurpleButtonBackground(cornerRadius = 10.dp)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(role = Role.Button) { onToggleExpanded(true) }
                    .semantics { contentDescription = showDesc }
                    .testTag("flex_address_reveal_handle"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FlexChevronIcon(
                        tint = if (isSpacePurple) SpacePurpleButtonContentColor else MaterialTheme.colorScheme.onSurface,
                        direction = ChevronDirection.DOWN,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(),
            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(),
        ) {
            // Compact floating rounded-bottom pill (NO full-width bar, NO GO button)
            val pillRadius = LocalFlexKustomCornerRadius.current ?: 18.dp
            Surface(
                shape = RoundedCornerShape(bottomStart = pillRadius, bottomEnd = pillRadius),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .widthIn(min = 240.dp, max = if (phoneMode) 9999.dp else 380.dp)
                    .testTag("flex_address_bar_expanded"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (draftUrl.isEmpty()) {
                            Text(
                                text = stringResource(R.string.flex_address_bar_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = draftUrl,
                            onValueChange = { draftUrl = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (draftUrl.isNotBlank()) {
                                        onSubmitUrl(draftUrl.trim())
                                        onToggleExpanded(false)
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("flex_address_input"),
                        )
                    }

                    val hideDesc = stringResource(R.string.flex_address_bar_hide)
                    if (!phoneMode) Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { onToggleExpanded(false) }
                            .semantics { contentDescription = hideDesc }
                            .testTag("flex_address_hide_button"),
                    ) {
                        FlexChevronIcon(
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            direction = ChevronDirection.UP,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

