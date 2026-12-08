/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import org.mozilla.fenix.flex.theme.LocalFlexKustomCornerRadius
import org.mozilla.fenix.flex.theme.LocalFlexKustomTextureModifier

/**
 * Drop-in Material 3 [AlertDialog] wrapper for Canover Flex menus and dialogs that applies the
 * active theme surface texture (e.g. shiny silver, velvet, moss fuzzy, stardust, or Kustom CSS
 * texture) and Kustom corner radius instead of rendering as a flat untextured container.
 */
@Suppress("LongParameterList")
@Composable
fun FlexAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    val kustomRadius = LocalFlexKustomCornerRadius.current
    val resolvedShape = if (kustomRadius != null && shape == AlertDialogDefaults.shape) {
        RoundedCornerShape(kustomRadius)
    } else {
        shape
    }
    val textureModifier = LocalFlexKustomTextureModifier.current
    val useTexture = textureModifier != Modifier

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = if (useTexture) {
            modifier
                .clip(resolvedShape)
                .background(containerColor, resolvedShape)
                .then(textureModifier)
        } else {
            modifier
        },
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = resolvedShape,
        containerColor = if (useTexture) Color.Transparent else containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = if (useTexture) 0.dp else tonalElevation,
        properties = properties,
    )
}
