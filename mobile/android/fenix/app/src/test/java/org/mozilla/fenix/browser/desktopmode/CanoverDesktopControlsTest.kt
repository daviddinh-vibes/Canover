/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.browser.desktopmode

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.mozilla.fenix.theme.FenixBaseTheme

class CanoverDesktopControlsTest {

    @Test
    fun `cursor colors have theme-specific inside fills for Velvet, Aqua, and Aqua Dark`() {
        val light = resolveDesktopCursorColors(FenixBaseTheme.LIGHT)
        val dark = resolveDesktopCursorColors(FenixBaseTheme.DARK)
        val velvet = resolveDesktopCursorColors(FenixBaseTheme.VELVET)
        val aqua = resolveDesktopCursorColors(FenixBaseTheme.AQUA)
        val aquaDark = resolveDesktopCursorColors(FenixBaseTheme.AQUA_DARK)

        assertEquals(Color(0xFF1E293B), light.fill)
        assertEquals(Color(0xFFFFFFFF), dark.fill)
        assertNotEquals(dark.fill, velvet.fill)
        assertNotEquals(light.fill, aqua.fill)
        assertNotEquals(dark.fill, aquaDark.fill)
    }
}
