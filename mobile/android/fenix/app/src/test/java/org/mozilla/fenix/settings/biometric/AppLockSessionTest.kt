/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockSessionTest {

    private var elapsed = 1_000L
    private var wall = 1_000_000L
    private val session = AppLockSession(elapsedNow = { elapsed }, wallNow = { wall })

    @Test
    fun `a fresh process fails closed`() {
        assertTrue(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `an unlocked foreground session does not lock`() {
        session.onUnlocked()

        assertFalse(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `a quick background return stays unlocked`() {
        session.onUnlocked()
        session.onBackground()
        elapsed += TIMEOUT - 1

        assertFalse(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `returning exactly at the timeout locks`() {
        session.onUnlocked()
        session.onBackground()
        elapsed += TIMEOUT

        assertTrue(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `repeated background callbacks do not extend the grace window`() {
        session.onUnlocked()
        session.onBackground()
        elapsed += TIMEOUT - 1
        wall += TIMEOUT - 1

        session.onBackground()
        elapsed += 1
        wall += 1

        assertTrue(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `a locked session stays locked`() {
        session.onUnlocked()
        session.lock()

        assertTrue(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `an elapsed clock reset locks`() {
        session.onUnlocked()
        session.onBackground()
        elapsed = 5L

        assertTrue(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `a wall clock rollback locks`() {
        session.onUnlocked()
        session.onBackground()
        wall -= 1L

        assertTrue(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `disabling resets to a fresh locked session`() {
        session.onUnlocked()
        session.onDisabled()

        assertTrue(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `a new unlock clears the previous background time`() {
        session.onUnlocked()
        session.onBackground()
        elapsed += TIMEOUT * 2
        session.onUnlocked()

        assertFalse(session.shouldLock(TIMEOUT))
    }

    @Test
    fun `timeouts are sanitized to supported values`() {
        assertEquals(2, AppLockTimeout.sanitize(3))
        assertEquals(2, AppLockTimeout.sanitize(0))
        assertEquals(10, AppLockTimeout.sanitize(10))
        assertEquals(120_000L, AppLockTimeout.toMillis(2))
    }

    private companion object {
        const val TIMEOUT = 120_000L
    }
}
