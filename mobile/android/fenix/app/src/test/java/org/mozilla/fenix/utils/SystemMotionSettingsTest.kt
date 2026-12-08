/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import android.content.Context
import android.content.ContextWrapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.FenixApplication
import org.mozilla.fenix.components.Components

class SystemMotionSettingsTest {
    @Test
    fun `motion stays enabled when both system scales are positive`() {
        assertFalse(SystemMotionSettings.isReducedMotion(1f, 1f))
        assertFalse(SystemMotionSettings.isReducedMotion(0.5f, 0.5f))
    }

    @Test
    fun `transition animation scale zero enables reduced motion`() {
        assertTrue(SystemMotionSettings.isReducedMotion(0f, 1f))
    }

    @Test
    fun `animator duration scale zero enables reduced motion`() {
        assertTrue(SystemMotionSettings.isReducedMotion(1f, 0f))
    }

    @Test
    fun `nonpositive system scale enables reduced motion`() {
        assertTrue(SystemMotionSettings.isReducedMotion(-1f, 1f))
    }

    @Test
    fun `Canover reduced-motion choice adds reduction without overriding system scales`() {
        assertTrue(SystemMotionSettings.isReducedMotion(1f, 1f, canoverReducedMotion = true))
        assertFalse(SystemMotionSettings.isReducedMotion(1f, 1f, canoverReducedMotion = false))
        assertTrue(SystemMotionSettings.isReducedMotion(0f, 1f, canoverReducedMotion = false))
    }

    @Test
    fun `app context settings avoids opening SharedPreferences on activity context`() {
        val settings = mockk<Settings> {
            every { canoverReduceMotion } returns true
        }
        val components = mockk<Components> {
            every { this@mockk.settings } returns settings
        }
        val app = mockk<FenixApplication> {
            every { this@mockk.components } returns components
        }
        val activityContext = mockk<ContextWrapper>(relaxed = true) {
            every { applicationContext } returns app
            every { contentResolver } throws SecurityException("not needed when canoverReduceMotion is true")
        }

        assertTrue(SystemMotionSettings.isReducedMotion(activityContext))
        verify(exactly = 0) { activityContext.getSharedPreferences(any(), any()) }
    }
}
