/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home

import org.junit.Assert.assertEquals
import org.junit.Test

class StardustParallaxTest {
    @Test
    fun `consumed page scroll moves the dust by the parallax fraction`() {
        assertEquals(35f, calculateStardustParallaxOffset(0f, -100f, 64f, enabled = true), 0.001f)
    }

    @Test
    fun `reverse page scroll returns the dust to its starting position`() {
        assertEquals(0f, calculateStardustParallaxOffset(35f, 100f, 64f, enabled = true), 0.001f)
    }

    @Test
    fun `dust offset stays inside the overhang`() {
        assertEquals(64f, calculateStardustParallaxOffset(0f, -1000f, 64f, enabled = true), 0.001f)
        assertEquals(0f, calculateStardustParallaxOffset(10f, 1000f, 64f, enabled = true), 0.001f)
    }

    @Test
    fun `reduced motion disables the parallax offset`() {
        assertEquals(0f, calculateStardustParallaxOffset(24f, -100f, 64f, enabled = false), 0.001f)
    }
}
