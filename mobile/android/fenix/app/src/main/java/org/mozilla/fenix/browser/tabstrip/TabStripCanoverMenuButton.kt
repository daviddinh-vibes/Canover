/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.browser.tabstrip

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mozilla.components.compose.base.menu.DropdownMenu
import mozilla.components.compose.base.menu.MenuItem
import org.mozilla.fenix.R

@Composable
fun TabStripCanoverMenuButton(
    size: Dp,
    menuItems: List<MenuItem>,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val description = stringResource(R.string.canover_tab_strip_menu)
    val buttonShape = RoundedCornerShape(14.dp)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier =
                Modifier.size(36.dp)
                    .clip(buttonShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        shape = buttonShape,
                    )
                    .clickable(role = Role.Button) { menuExpanded = true }
                    .clearAndSetSemantics {
                        contentDescription = description
                        role = Role.Button
                    },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "C",
                color = MaterialTheme.colorScheme.primary,
                fontFamily = FontFamily(Font(R.font.hedvig_letters_serif, FontWeight.Normal)),
                fontWeight = FontWeight.Normal,
                fontSize = 20.sp,
                lineHeight = 20.sp,
                style = MaterialTheme.typography.titleMedium,
            )
        }

        DropdownMenu(
            menuItems = menuItems,
            expanded = menuExpanded,
            offset = DpOffset(x = 0.dp, y = -size),
            onDismissRequest = { menuExpanded = false },
        )
    }
}
