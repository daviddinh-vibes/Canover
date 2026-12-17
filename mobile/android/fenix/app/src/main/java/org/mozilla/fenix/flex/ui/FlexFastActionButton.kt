/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.withTimeoutOrNull
import org.mozilla.fenix.R
import org.mozilla.fenix.flex.data.FlexFastActionSide
import org.mozilla.fenix.flex.data.FlexFastActionTap

private enum class FabAction(val id: String) {
    TABS("tabs"),
    SETTINGS("set"),
    RELOAD("rl"),
    MORE("more"),
}

private data class FabActionSpec(
    val action: FabAction,
    val middleAngleDeg: Float,
    val rightAngleDeg: Float,
)

private val FAB_ACTIONS = listOf(
    FabActionSpec(FabAction.TABS, middleAngleDeg = 150f, rightAngleDeg = 100f),
    FabActionSpec(FabAction.SETTINGS, middleAngleDeg = 110f, rightAngleDeg = 140f),
    FabActionSpec(FabAction.RELOAD, middleAngleDeg = 70f, rightAngleDeg = 160f),
    FabActionSpec(FabAction.MORE, middleAngleDeg = 30f, rightAngleDeg = 200f),
)

private fun angleFor(action: FabActionSpec, side: FlexFastActionSide): Float {
    return when (side) {
        FlexFastActionSide.MIDDLE -> action.middleAngleDeg
        FlexFastActionSide.RIGHT -> action.rightAngleDeg
        FlexFastActionSide.LEFT -> 180f - action.rightAngleDeg
    }
}

/**
 * Fast action button overlay for Flex workspace.
 * Quick tap switches tab (recent or next). Long press opens a radial action ring.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxScope.FlexFastActionButton(
    enabled: Boolean,
    side: FlexFastActionSide,
    bolt: Boolean,
    tapMode: FlexFastActionTap,
    tabs: List<FlexTabUiItem>,
    selectedTabId: String?,
    onSwitchTab: (String) -> Unit,
    onNewTab: () -> Unit = {},
    onOpenTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onReload: () -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return

    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurface = MaterialTheme.colorScheme.onSurface
    val outline = MaterialTheme.colorScheme.outlineVariant

    var ringOpen by remember { mutableStateOf(false) }
    var selectionConsumed by remember { mutableStateOf(false) }
    val ringProgress by animateFloatAsState(
        targetValue = if (ringOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "flex_fab_ring_progress",
    )
    val fabScale by animateFloatAsState(
        targetValue = if (ringOpen) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "flex_fab_scale",
    )
    val fabShadow by animateDpAsState(
        targetValue = if (ringOpen) 18.dp else 8.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "flex_fab_shadow",
    )
    val breathe = rememberInfiniteTransition(label = "flex_fab_breathe")
    val breatheAlpha by breathe.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flex_fab_breathe_alpha",
    )
    var activeAction by remember { mutableStateOf<FabAction?>(null) }
    var activeTabId by remember { mutableStateOf<String?>(null) }
    var lastTabId by remember(selectedTabId) { mutableStateOf<String?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    // Keep last non-current tab for "recent" tap.
    if (selectedTabId != null && selectedTabId != lastTabId) {
        // lastTabId stores previous selected id; updated when selected changes.
    }
    var previousSelected by remember { mutableStateOf(selectedTabId) }
    if (selectedTabId != previousSelected) {
        if (previousSelected != null) {
            lastTabId = previousSelected
        }
        previousSelected = selectedTabId
    }

    val density = LocalDensity.current
    val fabSize = 56.dp
    val fabRadiusPx = with(density) { (fabSize / 2).toPx() }
    val ringRadiusPx = with(density) { 84.dp.toPx() }
    val hitMinPx = with(density) { 38.dp.toPx() }
    val hitMaxPx = with(density) { 190.dp.toPx() }
    val actionSize = 48.dp
    val actionRadiusPx = with(density) { (actionSize / 2).toPx() }

    val alignment = when (side) {
        FlexFastActionSide.MIDDLE -> Alignment.BottomCenter
        FlexFastActionSide.LEFT -> Alignment.BottomStart
        FlexFastActionSide.RIGHT -> Alignment.BottomEnd
    }
    val edgePadding = 20.dp
    val bottomPadding = 20.dp

    // Compute FAB center in box coordinates for drag hit testing.
    val fabOffsetX = when (side) {
        FlexFastActionSide.MIDDLE -> ((boxSize.width - with(density) { fabSize.toPx() }) / 2f)
        FlexFastActionSide.LEFT -> with(density) { edgePadding.toPx() }
        FlexFastActionSide.RIGHT -> (boxSize.width - with(density) { (edgePadding + fabSize).toPx() })
    }
    val fabOffsetY = boxSize.height - with(density) { (bottomPadding + fabSize).toPx() }
    val fabCenter = Offset(fabOffsetX + fabRadiusPx, fabOffsetY + fabRadiusPx)

    fun pickAction(pointer: Offset): FabAction? {
        val dx = pointer.x - fabCenter.x
        val dy = pointer.y - fabCenter.y
        val distance = kotlin.math.hypot(dx, dy)
        if (distance < hitMinPx || distance > hitMaxPx) return null
        val angle = ((atan2(-dy, dx) * 180.0 / Math.PI) + 360.0) % 360.0
        var best: FabAction? = null
        var bestDelta = 999.0
        FAB_ACTIONS.forEach { spec ->
            val target = angleFor(spec, side).toDouble()
            val raw = kotlin.math.abs(angle - target)
            val delta = minOf(raw, 360.0 - raw)
            if (delta < bestDelta) {
                bestDelta = delta
                best = spec.action
            }
        }
        return if (bestDelta < 24.0) best else null
    }

    fun pickTab(pointer: Offset): String? {
        // Tab chips are shown in a row near bottom when ring is open.
        // Approximate: if pointer is in the tab-row band, select by x bucket.
        // Cover all wrapped rows of tab chips, not just the first row, so lower rows
        // remain reachable by drag as well as by tap.
        val rowTop = boxSize.height - with(density) { (bottomPadding + fabSize + 360.dp).toPx() }
        val rowBottom = boxSize.height - with(density) { (bottomPadding + fabSize + 120.dp).toPx() }
        if (pointer.y < rowTop || pointer.y > rowBottom || tabs.isEmpty()) return null
        val index = ((pointer.x / boxSize.width.coerceAtLeast(1)) * tabs.size)
            .toInt()
            .coerceIn(0, tabs.lastIndex)
        return tabs[index].id
    }

    fun doQuickTap() {
        if (tabs.size < 2) {
            // Demo shows a toast only. It must not create a new tab.
            return
        }
        val nextId = if (tapMode == FlexFastActionTap.RECENT) {
            tabs.firstOrNull { it.id == lastTabId }?.id ?: run {
                val current = tabs.indexOfFirst { it.id == selectedTabId }
                tabs[(if (current < 0) 0 else (current + 1) % tabs.size)].id
            }
        } else {
            val current = tabs.indexOfFirst { it.id == selectedTabId }
            tabs[(if (current < 0) 0 else (current + 1) % tabs.size)].id
        }
        onSwitchTab(nextId)
    }

    fun runAction(action: FabAction) {
        when (action) {
            FabAction.TABS -> onOpenTabs()
            FabAction.SETTINGS -> onOpenSettings()
            FabAction.RELOAD -> onReload()
            FabAction.MORE -> onOpenMore()
        }
    }

    val contentDesc = stringResource(R.string.flex_fast_action_content_description)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it },
    ) {
        if (ringProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.20f * ringProgress))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            ringOpen = false
                            activeAction = null
                            activeTabId = null
                        },
                    )
                    .testTag("flex_fab_scrim"),
            )

            // Tab chips row (demo behavior: hold shows tab row and drag can select a tab).
            if (tabs.isNotEmpty() && ringProgress > 0.01f) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 12.dp, end = 12.dp, bottom = bottomPadding + fabSize + 120.dp)
                        .testTag("flex_fab_tabrow"),
                ) {
                    tabs.take(8).forEach { tab ->
                        val isCurrent = tab.id == selectedTabId
                        val isHot = tab.id == activeTabId
                        val bg = when {
                            isHot -> accent
                            else -> surface.copy(alpha = 0.85f)
                        }
                        val fg = when {
                            isHot -> onAccent
                            isCurrent -> accent
                            else -> onSurface
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = bg,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isCurrent || isHot) accent else outline,
                            ),
                            modifier = Modifier
                                .testTag("flex_fab_tabchip_${tab.id}")
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        selectionConsumed = true
                                        onSwitchTab(tab.id)
                                        ringOpen = false
                                        activeTabId = null
                                    },
                                ),
                        ) {
                            Text(
                                text = tab.title.ifBlank { tab.url.ifBlank { stringResource(R.string.flex_tab_new) } },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        }

        // Action ring around FAB.
        if (ringProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .align(alignment)
                    .padding(
                        start = if (side == FlexFastActionSide.LEFT) edgePadding else 0.dp,
                        end = if (side == FlexFastActionSide.RIGHT) edgePadding else 0.dp,
                        bottom = bottomPadding,
                    )
                    .size(fabSize),
            ) {
                FAB_ACTIONS.forEach { spec ->
                    val a = Math.toRadians(angleFor(spec, side).toDouble())
                    val x = (cos(a) * ringRadiusPx - actionRadiusPx).roundToInt()
                    val y = (-sin(a) * ringRadiusPx - actionRadiusPx).roundToInt()
                    val isActive = activeAction == spec.action
                    val isActiveScale by animateFloatAsState(
                        targetValue = if (isActive) 1.18f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                        label = "flex_fab_action_scale_${spec.action.id}",
                    )
                    val bg = if (isActive) accent else surface
                    val fg = if (isActive) onAccent else onSurface
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((x * ringProgress).roundToInt(), (y * ringProgress).roundToInt()) }
                            .graphicsLayer {
                                alpha = ringProgress
                                val s = (0.55f + 0.45f * ringProgress) * isActiveScale
                                scaleX = s
                                scaleY = s
                            }
                            .size(actionSize)
                            .clip(CircleShape)
                            .background(bg)
                            .border(1.dp, if (isActive) accent else outline, CircleShape)
                            .testTag("flex_fab_action_${spec.action.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        FabActionIcon(action = spec.action, tint = fg)
                        if (isActive) {
                            val label = when (spec.action) {
                                FabAction.TABS -> stringResource(R.string.flex_fast_action_tabs)
                                FabAction.SETTINGS -> stringResource(R.string.flex_fast_action_settings)
                                FabAction.RELOAD -> stringResource(R.string.flex_fast_action_reload)
                                FabAction.MORE -> stringResource(R.string.flex_fast_action_more)
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 24.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.inverseSurface),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main FAB.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(alignment)
                .padding(
                    start = if (side == FlexFastActionSide.LEFT) edgePadding else 0.dp,
                    end = if (side == FlexFastActionSide.RIGHT) edgePadding else 0.dp,
                    bottom = bottomPadding,
                )
                .graphicsLayer {
                    scaleX = fabScale
                    scaleY = fabScale
                    shadowElevation = fabShadow.toPx()
                    shape = CircleShape
                    clip = false
                }
                .size(fabSize)
                .clip(CircleShape)
                .background(if (ringOpen) accent.copy(alpha = breatheAlpha) else accent)
                .border(1.dp, onAccent.copy(alpha = 0.18f), CircleShape)
                .semantics { this.contentDescription = contentDesc }
                .testTag("flex_fast_action_button")
                .pointerInput(enabled, side, tapMode, tabs, selectedTabId, lastTabId, boxSize) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position + Offset(fabOffsetX, fabOffsetY)
                        var opened = false
                        activeAction = null
                        activeTabId = null
                        selectionConsumed = false

                        val longPress = withTimeoutOrNull(120L) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed()) {
                                    return@withTimeoutOrNull false
                                }
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    // keep waiting until timeout; movement doesn't cancel like click
                                }
                            }
                            false
                        }

                        if (longPress == null) {
                            // timeout elapsed -> open ring
                            ringOpen = true
                            opened = true
                        } else {
                            // released before timeout -> quick tap
                            if (enabled) {
                                doQuickTap()
                            }
                            return@awaitEachGesture
                        }

                        // Drag while ring is open, act on release.
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.first()
                            val pointer = change.position + Offset(fabOffsetX, fabOffsetY)
                            val pickedTab = pickTab(pointer)
                            activeTabId = pickedTab
                            // Do not highlight/select a menu action while hovering a tab chip.
                            activeAction = if (pickedTab != null) null else pickAction(pointer)
                            if (change.changedToUpIgnoreConsumed()) {
                                val chosenTab = activeTabId
                                val chosenAction = activeAction
                                ringOpen = false
                                activeAction = null
                                activeTabId = null
                                if (opened && !selectionConsumed) {
                                    when {
                                        chosenTab != null -> onSwitchTab(chosenTab)
                                        chosenAction != null -> runAction(chosenAction)
                                    }
                                }
                                break
                            }
                        }
                    }
                },
        ) {
            if (bolt) {
                FlexLightningIcon(tint = onAccent, modifier = Modifier.size(24.dp))
            } else {
                FlexThreeLinesIcon(tint = onAccent, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun FabActionIcon(action: FabAction, tint: Color) {
    val iconSize = 22.dp
    when (action) {
        FabAction.TABS -> FlexTabsIcon(tint = tint, modifier = Modifier.size(iconSize))
        FabAction.SETTINGS -> FlexSettingsGearIcon(tint = tint, modifier = Modifier.size(iconSize))
        FabAction.RELOAD -> FlexReloadIcon(tint = tint, modifier = Modifier.size(iconSize))
        FabAction.MORE -> FlexMoreDotsIcon(tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun FlexThreeLinesIcon(tint: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.1f
        val left = size.width * 0.2f
        val right = size.width * 0.8f
        listOf(0.3f, 0.5f, 0.7f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(left, size.height * y),
                end = Offset(right, size.height * y),
                strokeWidth = sw,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun FlexLightningIcon(tint: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier = modifier) {
        // Minimal lightning bolt matching the HTML demo (ic-b).
        val path = Path().apply {
            moveTo(size.width * 13f / 24f, size.height * 2f / 24f)
            lineTo(size.width * 4f / 24f, size.height * 14f / 24f)
            lineTo(size.width * 11f / 24f, size.height * 14f / 24f)
            lineTo(size.width * 10f / 24f, size.height * 22f / 24f)
            lineTo(size.width * 19f / 24f, size.height * 10f / 24f)
            lineTo(size.width * 12f / 24f, size.height * 10f / 24f)
            close()
        }
        drawPath(path = path, color = tint, style = Fill)
    }
}

@Composable
private fun FlexTabsIcon(tint: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.1f
        val front = androidx.compose.ui.geometry.Rect(
            left = size.width * 0.16f,
            top = size.height * 0.34f,
            right = size.width * 0.68f,
            bottom = size.height * 0.84f,
        )
        val back = Path().apply {
            moveTo(size.width * 0.34f, size.height * 0.20f)
            lineTo(size.width * 0.80f, size.height * 0.20f)
            lineTo(size.width * 0.80f, size.height * 0.66f)
        }
        drawRoundRect(
            color = tint,
            topLeft = front.topLeft,
            size = front.size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * 0.1f),
            style = Stroke(width = sw, join = StrokeJoin.Round),
        )
        drawPath(back, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun FlexMoreDotsIcon(tint: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.085f
        val y = size.height * 0.5f
        listOf(0.25f, 0.5f, 0.75f).forEach { x ->
            drawCircle(color = tint, radius = r, center = Offset(size.width * x, y))
        }
    }
}
