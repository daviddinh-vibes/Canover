/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import mozilla.components.compose.base.progressbar.AnimatedProgressBar
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.base.theme.acornPrivateColorScheme
import mozilla.components.compose.base.theme.privateColorPalette
import mozilla.components.compose.browser.toolbar.ActionContainer
import mozilla.components.compose.browser.toolbar.R
import mozilla.components.compose.browser.toolbar.concept.Action
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_HORIZONTAL_DIVIDER
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_PROGRESSBAR
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_URL_BOX
import mozilla.components.compose.browser.toolbar.concept.PageOrigin
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.ProgressBarConfig
import mozilla.components.compose.browser.toolbar.store.ToolbarGravity
import mozilla.components.compose.browser.toolbar.store.ToolbarGravity.Bottom
import mozilla.components.compose.browser.toolbar.store.ToolbarGravity.Top
import mozilla.components.compose.browser.toolbar.utils.DisplayToolbarDataProvider
import mozilla.components.compose.browser.toolbar.utils.DisplayToolbarPreviewModel
import mozilla.components.ui.icons.R as iconsR

private const val NO_TOOLBAR_PADDING_DP = 0
private const val TOOLBAR_PADDING_DP = 8
private const val LARGE_TOOLBAR_PADDING_DP = 24
private const val FLOATING_CAPSULE_HORIZONTAL_PADDING_DP = 14
private const val FLOATING_CAPSULE_VERTICAL_PADDING_DP = 6
private const val FLOATING_CAPSULE_MAX_WIDTH_DP = 760
private const val FLOATING_CAPSULE_ELEVATION_DP = 3
private const val COMPACT_SEARCH_BUTTON_MIN_WIDTH_DP = 72
private const val COMPACT_SEARCH_LABEL_BREAKPOINT_DP = 460
private const val COMPACT_TRAY_CORNER_DP = 20
private const val COMPACT_SEARCH_CORNER_DP = 20
private const val DISPLAY_PILL_CORNER_DP = 26

@Composable
internal fun ToolbarSurfaceContainer(
    useFloatingCapsule: Boolean,
    backgroundColor: Color,
    capsuleBorderColor: Color,
    capsuleBorderWidth: Dp = 1.dp,
    content: @Composable () -> Unit,
) {
    if (!useFloatingCapsule) {
        Surface(color = backgroundColor, content = content)
        return
    }

    Box(
        modifier =
            Modifier.fillMaxWidth()
                .padding(
                    horizontal = FLOATING_CAPSULE_HORIZONTAL_PADDING_DP.dp,
                    vertical = FLOATING_CAPSULE_VERTICAL_PADDING_DP.dp,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = FLOATING_CAPSULE_MAX_WIDTH_DP.dp).fillMaxWidth(),
            shape = RoundedCornerShape(DISPLAY_PILL_CORNER_DP.dp),
            color = backgroundColor,
            border = BorderStroke(capsuleBorderWidth, capsuleBorderColor),
            shadowElevation = FLOATING_CAPSULE_ELEVATION_DP.dp,
            content = content,
        )
    }
}

@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod", "CognitiveComplexMethod")
@Composable
internal fun FullDisplayToolbar(
    pageOrigin: PageOrigin,
    gravity: ToolbarGravity,
    progressBarConfig: ProgressBarConfig?,
    browserActionsStart: List<Action>,
    pageActionsStart: List<Action>,
    pageActionsEnd: List<Action>,
    browserActionsEnd: List<Action>,
    onInteraction: (BrowserToolbarEvent) -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    outlineColor: Color = DividerDefaults.color,
    showDivider: Boolean = true,
    useFloatingCapsule: Boolean = false,
    useCompactSearchButton: Boolean = false,
    compactSearchLabel: String? = null,
    capsuleBorderColor: Color = outlineColor,
    browserActionsColor: Color? = null,
    browserActionsStartModifier: Modifier = Modifier,
    pageActionsStartModifier: Modifier = Modifier,
    originModifier: Modifier = Modifier,
    pageActionsEndModifier: Modifier = Modifier,
    browserActionsEndModifier: Modifier = Modifier,
) {
    ToolbarSurfaceContainer(
        useFloatingCapsule = useFloatingCapsule,
        backgroundColor = backgroundColor,
        capsuleBorderColor = capsuleBorderColor,
    ) {
        Box(
            modifier =
                modifier
                    .let { if (useFloatingCapsule) it.clip(RoundedCornerShape(DISPLAY_PILL_CORNER_DP.dp)) else it }
                    .semantics { testTagsAsResourceId = true },
        ) {
            if (useCompactSearchButton) {
                CompactSearchDisplayRow(
                    pageOrigin = pageOrigin,
                    useFloatingCapsule = useFloatingCapsule,
                    compactSearchLabel = compactSearchLabel,
                    browserActionsStart = browserActionsStart,
                    pageActionsStart = pageActionsStart,
                    pageActionsEnd = pageActionsEnd,
                    browserActionsEnd = browserActionsEnd,
                    browserActionsColor = browserActionsColor,
                    onInteraction = onInteraction,
                    browserActionsStartModifier = browserActionsStartModifier,
                    pageActionsStartModifier = pageActionsStartModifier,
                    originModifier = originModifier,
                    pageActionsEndModifier = pageActionsEndModifier,
                    browserActionsEndModifier = browserActionsEndModifier,
                )
            } else {
                Row(
                    modifier = if (useFloatingCapsule) Modifier else Modifier.adaptiveHorizontalPadding(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (browserActionsStart.isNotEmpty()) {
                        BrowserActionsColorScheme(browserActionsColor) {
                            ActionContainer(
                                actions = browserActionsStart,
                                onInteraction = onInteraction,
                                modifier = browserActionsStartModifier,
                            )
                        }
                    }

                    Row(
                        modifier =
                            Modifier.padding(
                                    start =
                                        when (browserActionsStart.isEmpty()) {
                                            true -> TOOLBAR_PADDING_DP.dp
                                            false -> NO_TOOLBAR_PADDING_DP.dp
                                        },
                                    top = TOOLBAR_PADDING_DP.dp,
                                    end =
                                        when (browserActionsEnd.isEmpty()) {
                                            true -> TOOLBAR_PADDING_DP.dp
                                            false -> NO_TOOLBAR_PADDING_DP.dp
                                        },
                                    bottom =
                                        when {
                                            useFloatingCapsule -> TOOLBAR_PADDING_DP
                                            gravity == Top -> TOOLBAR_PADDING_DP
                                            browserActionsEnd.isEmpty() -> NO_TOOLBAR_PADDING_DP
                                            else -> TOOLBAR_PADDING_DP
                                        }.dp,
                                )
                                .height(48.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = RoundedCornerShape(DISPLAY_PILL_CORNER_DP.dp),
                                )
                                .padding(
                                    start =
                                        when (pageActionsStart.isEmpty()) {
                                            true -> TOOLBAR_PADDING_DP.dp
                                            false -> NO_TOOLBAR_PADDING_DP.dp
                                        },
                                    top = NO_TOOLBAR_PADDING_DP.dp,
                                    end =
                                        when (pageActionsEnd.isEmpty()) {
                                            true -> TOOLBAR_PADDING_DP.dp
                                            false -> NO_TOOLBAR_PADDING_DP.dp
                                        },
                                    bottom = NO_TOOLBAR_PADDING_DP.dp,
                                )
                                .weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (pageActionsStart.isNotEmpty()) {
                            ActionContainer(
                                actions = pageActionsStart,
                                onInteraction = onInteraction,
                                modifier = pageActionsStartModifier,
                            )
                        }

                        Origin(
                            hint = pageOrigin.hint,
                            modifier = Modifier.height(56.dp).weight(1f).testTag(ADDRESSBAR_URL_BOX).then(originModifier),
                            url = pageOrigin.url,
                            title = pageOrigin.title,
                            textGravity = pageOrigin.textGravity,
                            contextualMenuOptions = pageOrigin.contextualMenuOptions,
                            onClick = pageOrigin.onClick,
                            onLongClick = pageOrigin.onLongClick,
                            onInteraction = onInteraction,
                        )

                        if (pageActionsEnd.isNotEmpty()) {
                            ActionContainer(
                                actions = pageActionsEnd,
                                onInteraction = onInteraction,
                                modifier = pageActionsEndModifier,
                            )
                        }
                    }

                    if (browserActionsEnd.isNotEmpty()) {
                        BrowserActionsColorScheme(browserActionsColor) {
                            ActionContainer(
                                actions = browserActionsEnd,
                                onInteraction = onInteraction,
                                modifier = browserActionsEndModifier,
                            )
                        }
                    }
                }
            }

            if (showDivider) {
                HorizontalDivider(
                    modifier =
                        Modifier.testTag(ADDRESSBAR_HORIZONTAL_DIVIDER)
                            .align(
                                when (gravity) {
                                    Top -> Alignment.BottomCenter
                                    Bottom -> Alignment.TopCenter
                                }
                            ),
                    color = outlineColor,
                )
            }

            if (progressBarConfig != null) {
                AnimatedProgressBar(
                    progress = progressBarConfig.progress,
                    color = progressBarConfig.color,
                    trackColor = Color.Transparent,
                    modifier =
                        Modifier.semantics {
                                testTag = ADDRESSBAR_PROGRESSBAR
                            }
                            .align(
                                when (gravity) {
                                    Top -> Alignment.BottomCenter
                                    Bottom -> Alignment.TopCenter
                                }
                            ),
                )
            }
        }
    }
}

/**
 * Renders the compact Canover display row where the omnibox lives behind a centered squircle Search
 * command button flanked by tonal start and end action trays inside the docked toolbar.
 */
@Composable
private fun CompactSearchDisplayRow(
    pageOrigin: PageOrigin,
    useFloatingCapsule: Boolean,
    compactSearchLabel: String?,
    browserActionsStart: List<Action>,
    pageActionsStart: List<Action>,
    pageActionsEnd: List<Action>,
    browserActionsEnd: List<Action>,
    browserActionsColor: Color?,
    onInteraction: (BrowserToolbarEvent) -> Unit,
    browserActionsStartModifier: Modifier,
    pageActionsStartModifier: Modifier,
    originModifier: Modifier,
    pageActionsEndModifier: Modifier,
    browserActionsEndModifier: Modifier,
) {
    val searchDescription =
        listOfNotNull(
            stringResource(pageOrigin.hint),
            pageOrigin.title?.takeIf { it.isNotBlank() },
            pageOrigin.url?.toString()?.takeIf { it.isNotBlank() },
        ).joinToString(separator = ", ")

    val colorScheme = MaterialTheme.colorScheme
    val searchFillColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)

    BoxWithConstraints(
        modifier =
            Modifier.fillMaxWidth()
                .let { if (useFloatingCapsule) it else it.adaptiveHorizontalPadding() }
                .padding(horizontal = TOOLBAR_PADDING_DP.dp, vertical = 6.dp),
    ) {
        val showSearchLabel = compactSearchLabel != null && maxWidth >= COMPACT_SEARCH_LABEL_BREAKPOINT_DP.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                CompactActionTray(
                    browserActions = browserActionsStart,
                    pageActions = pageActionsStart,
                    browserActionsFirst = true,
                    browserActionsColor = browserActionsColor,
                    onInteraction = onInteraction,
                    browserActionsModifier = browserActionsStartModifier,
                    pageActionsModifier = pageActionsStartModifier,
                )
            }

            Surface(
                onClick = { pageOrigin.onClick?.let(onInteraction) },
                enabled = pageOrigin.onClick != null,
                shape = RoundedCornerShape(COMPACT_SEARCH_CORNER_DP.dp),
                color = searchFillColor,
                border = BorderStroke(0.75.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                shadowElevation = 0.dp,
                modifier =
                    Modifier.height(42.dp)
                        .widthIn(min = COMPACT_SEARCH_BUTTON_MIN_WIDTH_DP.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = searchDescription
                            role = Role.Button
                            testTag = ADDRESSBAR_URL_BOX
                        },
            ) {
                Row(
                    modifier =
                        Modifier.height(42.dp)
                            .then(originModifier)
                            .padding(
                                horizontal = if (showSearchLabel) 20.dp else 18.dp,
                            ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(iconsR.drawable.mozac_ic_search_24),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = colorScheme.onSurfaceVariant,
                    )
                    if (showSearchLabel) {
                        Text(
                            text = compactSearchLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                CompactActionTray(
                    browserActions = browserActionsEnd,
                    pageActions = pageActionsEnd,
                    browserActionsFirst = false,
                    browserActionsColor = browserActionsColor,
                    onInteraction = onInteraction,
                    browserActionsModifier = browserActionsEndModifier,
                    pageActionsModifier = pageActionsEndModifier,
                )
            }
        }
    }
}

@Composable
private fun CompactActionTray(
    browserActions: List<Action>,
    pageActions: List<Action>,
    browserActionsFirst: Boolean,
    browserActionsColor: Color?,
    onInteraction: (BrowserToolbarEvent) -> Unit,
    browserActionsModifier: Modifier,
    pageActionsModifier: Modifier,
) {
    if (browserActions.isEmpty() && pageActions.isEmpty()) return

    val colorScheme = MaterialTheme.colorScheme
    val allActions = if (browserActionsFirst) browserActions + pageActions else pageActions + browserActions

    // Keep each action in its own 25%-wider (60.dp) squircle tray so buttons never merge.
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        allActions.forEach { action ->
            val isBrowserAction = action in browserActions
            val itemModifier = if (isBrowserAction) browserActionsModifier else pageActionsModifier
            Surface(
                shape = RoundedCornerShape(COMPACT_TRAY_CORNER_DP.dp),
                color = lerp(colorScheme.surfaceContainerHigh, colorScheme.primary, 0.06f).copy(alpha = 0.78f),
                border = BorderStroke(0.75.dp, colorScheme.outlineVariant.copy(alpha = 0.42f)),
                modifier = Modifier.clip(RoundedCornerShape(COMPACT_TRAY_CORNER_DP.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 60.dp)
                        .height(42.dp)
                        .then(itemModifier)
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isBrowserAction) {
                        BrowserActionsColorScheme(browserActionsColor) {
                            ActionContainer(
                                actions = listOf(action),
                                onInteraction = onInteraction,
                            )
                        }
                    } else {
                        ActionContainer(
                            actions = listOf(action),
                            onInteraction = onInteraction,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Overrides `onSurface` for [content] with [color] so browser action icons (and the tab counter) can be tinted
 * independently of the page actions inside the address bar. A `null` [color] leaves the ambient color scheme untouched.
 */
@Composable
private fun BrowserActionsColorScheme(
    color: Color?,
    content: @Composable () -> Unit,
) {
    if (color == null) {
        content()
    } else {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(onSurface = color),
            content = content,
        )
    }
}

/**
 * Applies the toolbar's adaptive horizontal padding, depending on the width of the current screen.
 *
 * This is an interim fix for https://issuetracker.google.com/issues/515098186.
 */
private fun Modifier.adaptiveHorizontalPadding() = layout { measurable, constraints ->
    val isSmallWidthScreen = constraints.maxWidth < WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND.dp.roundToPx()
    val padding =
        when (isSmallWidthScreen) {
                true -> NO_TOOLBAR_PADDING_DP
                else -> LARGE_TOOLBAR_PADDING_DP
            }
            .dp
            .roundToPx()

    val horizontal = padding * 2
    val placeable =
        measurable.measure(
            constraints.copy(
                minWidth = (constraints.minWidth - horizontal).coerceAtLeast(0),
                maxWidth =
                    when (constraints.maxWidth) {
                        Constraints.Infinity -> Constraints.Infinity
                        else -> (constraints.maxWidth - horizontal).coerceAtLeast(0)
                    },
            )
        )

    layout((placeable.width + horizontal).coerceAtMost(constraints.maxWidth), placeable.height) {
        placeable.place(padding, 0)
    }
}

@PreviewLightDark
@Composable
private fun FullDisplayToolbarPreview(
    @PreviewParameter(DisplayToolbarDataProvider::class) config: DisplayToolbarPreviewModel
) {
    AcornTheme {
        FullDisplayToolbar(
            gravity = config.gravity,
            progressBarConfig = ProgressBarConfig(progress = 66),
            browserActionsStart = config.browserStartActions,
            pageActionsStart = config.pageActionsStart,
            pageOrigin =
                PageOrigin(
                    hint = R.string.mozac_browser_toolbar_search_hint,
                    title = config.title,
                    url = config.url,
                    onClick = object : BrowserToolbarEvent {},
                ),
            pageActionsEnd = config.pageActionsEnd,
            browserActionsEnd = config.browserEndActions,
            onInteraction = {},
        )
    }
}

@Preview
@Composable
private fun FullDisplayToolbarPrivatePreview(
    @PreviewParameter(DisplayToolbarDataProvider::class) config: DisplayToolbarPreviewModel
) {
    AcornTheme(
        colors = privateColorPalette,
        colorScheme = acornPrivateColorScheme(),
    ) {
        FullDisplayToolbar(
            gravity = config.gravity,
            progressBarConfig = ProgressBarConfig(progress = 66),
            browserActionsStart = config.browserStartActions,
            pageActionsStart = config.pageActionsStart,
            pageOrigin =
                PageOrigin(
                    hint = R.string.mozac_browser_toolbar_search_hint,
                    title = config.title,
                    url = config.url,
                    onClick = object : BrowserToolbarEvent {},
                ),
            pageActionsEnd = config.pageActionsEnd,
            browserActionsEnd = config.browserEndActions,
            onInteraction = {},
        )
    }
}
