/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier

/**
 * Permanently locked top toolbar (no autohide) for Canover Web App Mode and installed PWAs.
 *
 * Exposes navigation arrows (`<`, `>`), Home, Reload, and `Ctrl` desktop controls, plus optional
 * Install-as-PWA and Exit Web App buttons when launched from the Canover Flex workspace.
 */
@Composable
fun FlexWebAppTopBar(
    title: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit,
    onCtrlControls: () -> Unit,
    modifier: Modifier = Modifier,
    onRenameTitle: (() -> Unit)? = null,
    onInstallPwa: (() -> Unit)? = null,
    onExitWebApp: (() -> Unit)? = null,
) {
    val contentColor = MaterialTheme.colorScheme.onSurface
    val disabledColor = contentColor.copy(alpha = 0.35f)
    val buttonBg = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("flex_webapp_top_bar"),
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(LocalFlexKustomTextureModifier.current),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 8.dp),
            ) {
                WebAppBarIconButton(
                    contentDesc = "Back",
                    tag = "flex_webapp_back",
                    enabled = canGoBack,
                    backgroundColor = buttonBg,
                    onClick = onBack,
                ) {
                    FlexChevronIcon(
                        tint = if (canGoBack) contentColor else disabledColor,
                        direction = ChevronDirection.LEFT,
                    )
                }

                WebAppBarIconButton(
                    contentDesc = "Forward",
                    tag = "flex_webapp_forward",
                    enabled = canGoForward,
                    backgroundColor = buttonBg,
                    onClick = onForward,
                ) {
                    FlexChevronIcon(
                        tint = if (canGoForward) contentColor else disabledColor,
                        direction = ChevronDirection.RIGHT,
                    )
                }

                WebAppBarIconButton(
                    contentDesc = "Web App Home",
                    tag = "flex_webapp_home",
                    enabled = true,
                    backgroundColor = buttonBg,
                    onClick = onHome,
                ) {
                    FlexHomeIcon(tint = contentColor)
                }

                WebAppBarIconButton(
                    contentDesc = "Reload",
                    tag = "flex_webapp_reload",
                    enabled = true,
                    backgroundColor = buttonBg,
                    onClick = onReload,
                ) {
                    FlexReloadIcon(tint = contentColor)
                }

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (onRenameTitle != null) {
                                Modifier
                                    .clickable(role = Role.Button, onClick = onRenameTitle)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .semantics { contentDescription = "Rename Web App" }
                                    .testTag("flex_webapp_rename_title")
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Text(
                        text = title.ifBlank { "Web App" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (onRenameTitle != null) {
                        Text(
                            text = "✎",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.65f),
                        )
                    }
                }

                WebAppBarPillButton(
                    label = "Ctrl",
                    contentDesc = "Desktop controls (Ctrl)",
                    tag = "flex_webapp_ctrl",
                    backgroundColor = buttonBg,
                    textColor = contentColor,
                    onClick = onCtrlControls,
                )

                if (onInstallPwa != null) {
                    WebAppBarPillButton(
                        label = "Install",
                        contentDesc = "Install as PWA",
                        tag = "flex_webapp_install_pwa",
                        backgroundColor = buttonBg,
                        textColor = MaterialTheme.colorScheme.primary,
                        onClick = onInstallPwa,
                    )
                }

                if (onExitWebApp != null) {
                    WebAppBarPillButton(
                        label = "Exit",
                        contentDesc = "Exit Web App mode",
                        tag = "flex_webapp_exit",
                        backgroundColor = buttonBg,
                        textColor = contentColor,
                        onClick = onExitWebApp,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun WebAppBarIconButton(
    contentDesc: String,
    tag: String,
    enabled: Boolean,
    backgroundColor: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(backgroundColor)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .testTag(tag),
    ) {
        icon()
    }
}

@Composable
private fun WebAppBarPillButton(
    label: String,
    contentDesc: String,
    tag: String,
    backgroundColor: Color,
    textColor: Color,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(backgroundColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp)
            .semantics { contentDescription = contentDesc }
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )
    }
}

/** Crisp vector Home icon for the locked Web App top bar. */
@Composable
fun FlexHomeIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val roof = Path().apply {
            moveTo(w * 0.14f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.50f)
        }
        drawPath(roof, color = tint, style = stroke)
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.45f)
            lineTo(w * 0.24f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.45f)
        }
        drawPath(body, color = tint, style = stroke)
    }
}

/** Crisp vector Web App window icon for the Flex sidebar toolbar. */
@Composable
fun FlexWebAppIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(19.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.16f),
            size = Size(w * 0.76f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = stroke,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.14f, h * 0.36f),
            end = Offset(w * 0.86f, h * 0.36f),
            strokeWidth = w * 0.09f,
        )
        drawCircle(color = tint, radius = w * 0.055f, center = Offset(w * 0.28f, h * 0.26f))
        drawCircle(color = tint, radius = w * 0.055f, center = Offset(w * 0.42f, h * 0.26f))
    }
}
