/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.menu

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Optional Canover chromatic chrome styling for [Menu] surfaces, grouped cards, and action tiles.
 *
 * @param sheetColor Sheet and sticky footer container color.
 * @param groupColor List item group row container color.
 * @param tileColor Grid and footer squircle tile container color.
 * @param borderColor Hairline border color framing cards, tiles, and footer divider.
 */
@Immutable
data class CanoverMenuPalette(
    val sheetColor: Color,
    val groupColor: Color,
    val tileColor: Color,
    val borderColor: Color,
)

internal val LocalCanoverMenuPalette = staticCompositionLocalOf<CanoverMenuPalette?> { null }

internal val CanoverMenuTileShape = RoundedCornerShape(14.dp)
internal val CanoverMenuGroupShape = RoundedCornerShape(18.dp)
