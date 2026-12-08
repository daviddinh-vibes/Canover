/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A reusable Canover card surface with rounded corners and a quiet outline in the selected accent. */
@Composable
fun CanoverCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceBright,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = CANOVER_CARD_BORDER_ALPHA),
    cornerRadius: Dp = CANOVER_CARD_CORNER_RADIUS,
    elevation: Dp = CANOVER_CARD_ELEVATION,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(CANOVER_CARD_BORDER_WIDTH, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        content = { content() },
    )
}

private val CANOVER_CARD_CORNER_RADIUS = 28.dp
private val CANOVER_CARD_BORDER_WIDTH = 1.dp
private const val CANOVER_CARD_BORDER_ALPHA = 0.36f
private val CANOVER_CARD_ELEVATION = 2.dp
