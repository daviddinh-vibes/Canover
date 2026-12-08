/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.BottomSheetHandle
import org.mozilla.fenix.BuildConfig
import org.mozilla.fenix.designsystem.canoverMenuChromeStyle

/**
 * The menu dialog bottom sheet.
 *
 * @param modifier [Modifier] to be applied to [BottomSheetHandle].
 * @param onRequestDismiss Invoked when accessibility services or UI automation requests dismissal of the bottom sheet.
 * @param menuHandleState Configuration of the handle to use for the menu layout.
 * @param snackbarHostState The [SnackbarHostState] to display snackbars in.
 * @param cornerShape The shape of the bottom sheet's top corners.
 * @param content The children composable to be laid out.
 */
@Composable
fun MenuDialogBottomSheet(
    modifier: Modifier = Modifier,
    onRequestDismiss: () -> Unit,
    menuHandleState: MenuHandleState,
    snackbarHostState: SnackbarHostState,
    cornerShape: Shape =
        MaterialTheme.shapes.large.copy(
            bottomStart = CornerSize(0.dp),
            bottomEnd = CornerSize(0.dp),
        ),
    isCanoverStyle: Boolean = BuildConfig.CANOVER_FINAL_UI,
    content: @Composable () -> Unit,
) {
    val canoverStyle = if (isCanoverStyle) MaterialTheme.colorScheme.canoverMenuChromeStyle() else null
    val sheetBackgroundColor = canoverStyle?.sheetContainerColor ?: MaterialTheme.colorScheme.surface
    val sheetBorder = canoverStyle?.let { BorderStroke(1.dp, it.borderColor) }

    Box {
        Surface(
            modifier = Modifier.nestedScroll(rememberNestedScrollInteropConnection()),
            shape = cornerShape,
            color = sheetBackgroundColor,
            border = sheetBorder,
        ) {
            Column {
                if (menuHandleState.visible) {
                    if (canoverStyle != null) {
                        Box(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 6.dp)
                                    .semantics {
                                        contentDescription = menuHandleState.contentDescription
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier.width(36.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(canoverStyle.handleColor),
                            )
                        }
                    } else {
                        MenuBottomSheetHandle(
                            modifier = modifier,
                            onRequestDismiss = onRequestDismiss,
                            contentDescription = menuHandleState.contentDescription,
                            isMenuDragBarDark = menuHandleState.useDarkBackground,
                            cornerShape = cornerShape,
                        )
                    }
                }

                content()
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun MenuBottomSheetHandle(
    modifier: Modifier = Modifier,
    onRequestDismiss: () -> Unit,
    contentDescription: String,
    isMenuDragBarDark: Boolean = false,
    cornerShape: Shape =
        MaterialTheme.shapes.large.copy(
            bottomStart = CornerSize(0.dp),
            bottomEnd = CornerSize(0.dp),
        ),
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .background(
                    color =
                        if (isMenuDragBarDark) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            Color.Transparent
                        },
                    shape = cornerShape,
                )
                .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BottomSheetHandle(
            onRequestDismiss = onRequestDismiss,
            contentDescription = contentDescription,
            modifier = modifier,
        )
    }
}

/**
 * Configuration of the handle to use for the menu layout.
 *
 * @property contentDescription Custom content description for a11y services.
 * @property useDarkBackground Whether to use a dark background (screen wide) for the handle. Defaults to `false`.
 * @property visible Whether the handle should be visible. Defaults to `true`.
 */
data class MenuHandleState(
    val contentDescription: String,
    val useDarkBackground: Boolean = false,
    val visible: Boolean = true,
)
