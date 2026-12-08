/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockRateLimiterTest {

    private class FakeStore : AppLockRateLimiter.Store {
        var failuresCount = 0
        var lockoutUntilTimestamp = 0L
        var elapsedLockoutUntilTimestamp = 0L
        var storedBootCount = -1
        var rateLimitEnabled = true
        override fun getFailures(): Int = failuresCount
        override fun setFailures(count: Int) {
            failuresCount = count
        }
        override fun getLockoutUntil(): Long = lockoutUntilTimestamp
        override fun setLockoutUntil(timestamp: Long) {
            lockoutUntilTimestamp = timestamp
        }
        override fun getElapsedLockoutUntil(): Long = elapsedLockoutUntilTimestamp
        override fun setElapsedLockoutUntil(timestamp: Long) {
            elapsedLockoutUntilTimestamp = timestamp
        }
        override fun getLockoutBootCount(): Int = storedBootCount
        override fun setLockoutBootCount(bootCount: Int) {
            storedBootCount = bootCount
        }
        override fun isRateLimitEnabled(): Boolean = rateLimitEnabled
    }

    private var now = 1_000_000L
    private var elapsed = 50_000L
    private var boot = 7
    private val store = FakeStore()
    private val limiter = AppLockRateLimiter(
        store = store,
        now = { now },
        elapsedNow = { elapsed },
        bootCount = { boot },
    )

    @Test
    fun `the first free attempts trigger no lockout`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS) {
            assertEquals(0, limiter.registerFailure())
            assertEquals(0L, store.lockoutUntilTimestamp)
        }
    }

    @Test
    fun `the sixth failure starts a 30 second lockout and the ladder doubles`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS) { limiter.registerFailure() }

        assertEquals(30, limiter.registerFailure())
        assertEquals(60, limiter.registerFailure())
        assertEquals(120, limiter.registerFailure())
        assertEquals(240, limiter.registerFailure())
        assertEquals(300, limiter.registerFailure())
    }

    @Test
    fun `further failures cap at 5 minutes`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 10) { limiter.registerFailure() }

        assertEquals(300, limiter.registerFailure())
    }

    @Test
    fun `remaining seconds count down and round up`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 1) { limiter.registerFailure() }

        now += 10_000L
        elapsed += 10_000L
        assertEquals(20, limiter.remainingLockoutSeconds())

        now += 10_500L
        elapsed += 10_500L
        assertEquals(10, limiter.remainingLockoutSeconds())

        now += 9_500L
        elapsed += 9_500L
        assertEquals(0, limiter.remainingLockoutSeconds())
    }

    @Test
    fun `moving wall clock forward within the same boot does not bypass lockout`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 1) { limiter.registerFailure() }

        now += 3_600_000L
        elapsed += 10_000L

        assertEquals(20, limiter.remainingLockoutSeconds())

        elapsed += 20_000L
        assertEquals(0, limiter.remainingLockoutSeconds())
    }

    @Test
    fun `reboot falls back to wall clock deadline`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 1) { limiter.registerFailure() }

        boot += 1
        elapsed = 5_000L
        now += 12_000L

        assertEquals(18, limiter.remainingLockoutSeconds())

        now += 18_000L
        assertEquals(0, limiter.remainingLockoutSeconds())
    }

    @Test
    fun `a distant persisted deadline saturates instead of wrapping open`() {
        store.lockoutUntilTimestamp = Long.MAX_VALUE

        assertEquals(Int.MAX_VALUE, limiter.remainingLockoutSeconds())
    }

    @Test
    fun `a correct entry clears failures and any running lockout`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 1) { limiter.registerFailure() }

        limiter.registerSuccess()

        assertEquals(0, limiter.remainingLockoutSeconds())
        assertEquals(0L, store.elapsedLockoutUntilTimestamp)
        assertEquals(-1, store.storedBootCount)
        assertEquals(0, limiter.registerFailure())
    }

    @Test
    fun `state survives a new instance over the same store`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 1) { limiter.registerFailure() }
        now += 5_000L
        elapsed += 5_000L

        val revived = AppLockRateLimiter(
            store = store,
            now = { now },
            elapsedNow = { elapsed },
            bootCount = { boot },
        )

        assertTrue(revived.remainingLockoutSeconds() > 0)
        assertEquals(60, revived.registerFailure())
    }

    @Test
    fun `the ladder is bounded by the free attempts`() {
        assertEquals(0, AppLockRateLimiter.lockoutSecondsFor(0))
        assertEquals(0, AppLockRateLimiter.lockoutSecondsFor(AppLockRateLimiter.FREE_ATTEMPTS))
        assertEquals(30, AppLockRateLimiter.lockoutSecondsFor(AppLockRateLimiter.FREE_ATTEMPTS + 1))
    }

    @Test
    fun `remaining time is zero without a lockout`() {
        assertEquals(0L, store.lockoutUntilTimestamp)
        assertEquals(0, limiter.remainingLockoutSeconds())
        assertFalse(limiter.remainingLockoutSeconds() > 0)
    }

    @Test
    fun `when rate limit is disabled failures do not record or lock out`() {
        store.rateLimitEnabled = false

        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 5) {
            assertEquals(0, limiter.registerFailure())
        }
        assertEquals(0, store.failuresCount)
        assertEquals(0, limiter.remainingLockoutSeconds())

        store.rateLimitEnabled = true
        assertEquals(0, limiter.registerFailure())
    }

    @Test
    fun `disabling rate limit suppresses an active lockout`() {
        repeat(AppLockRateLimiter.FREE_ATTEMPTS + 1) { limiter.registerFailure() }
        assertTrue(limiter.remainingLockoutSeconds() > 0)

        store.rateLimitEnabled = false
        assertEquals(0, limiter.remainingLockoutSeconds())

        limiter.registerSuccess()
        store.rateLimitEnabled = true
        assertEquals(0, limiter.remainingLockoutSeconds())
        assertEquals(0, store.failuresCount)
    }
}
