/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings as SystemSettings

/**
 * Bounds on-device guessing of the App lock PIN: after [FREE_ATTEMPTS] consecutive wrong
 * entries every further wrong entry triggers an escalating lockout (30 s doubling up to a 5
 * minute cap) during which the keypad ignores input.
 *
 * State is persisted so the count survives process death, force-stops, and reboots. Within the
 * same boot (tracked via `Settings.Global.BOOT_COUNT`), lockouts measure elapsed monotonic uptime
 * (`SystemClock.elapsedRealtime`), so moving the device clock forward cannot bypass an active
 * lockout; across a reboot, it falls back to the persisted wall-clock deadline.
 *
 * The same instance state guards every PIN surface (lock overlay, autofill gate, and settings
 * verification), because they all share the underlying preference keys.
 */
class AppLockRateLimiter internal constructor(
    private val store: Store,
    private val now: () -> Long,
    private val elapsedNow: () -> Long = SystemClock::elapsedRealtime,
    private val bootCount: () -> Int = { UNAVAILABLE_BOOT_COUNT },
) {

    /** Production constructor backed by the app's shared preferences without boot tracking. */
    constructor(
        preferences: SharedPreferences,
        now: () -> Long = System::currentTimeMillis,
    ) : this(SharedPreferencesStore(preferences), now)

    /** Production constructor with boot-scoped monotonic lockout tracking. */
    constructor(
        context: Context,
        preferences: SharedPreferences,
        now: () -> Long = System::currentTimeMillis,
        elapsedNow: () -> Long = SystemClock::elapsedRealtime,
    ) : this(
        store = SharedPreferencesStore(preferences),
        now = now,
        elapsedNow = elapsedNow,
        bootCount = { readBootCount(context) },
    )

    /** Seconds the caller must still wait before the next attempt; 0 when input is allowed. */
    fun remainingLockoutSeconds(): Int {
        if (!store.isRateLimitEnabled()) return 0

        val storedBoot = store.getLockoutBootCount()
        val currentBoot = bootCount()
        val sameBoot = storedBoot >= 0 && currentBoot >= 0 && storedBoot == currentBoot
        val elapsedUntil = store.getElapsedLockoutUntil()

        return if (sameBoot && elapsedUntil > 0L) {
            secondsUntil(elapsedUntil, elapsedNow())
        } else {
            secondsUntil(store.getLockoutUntil(), now())
        }
    }

    /**
     * Records a wrong entry and returns the lockout it triggered in seconds (0 = still within
     * the free attempts or lockout disabled, no wait required).
     */
    fun registerFailure(): Int {
        if (!store.isRateLimitEnabled()) return 0

        val failures = store.getFailures() + 1
        store.setFailures(failures)
        val lockoutSeconds = lockoutSecondsFor(failures)
        if (lockoutSeconds > 0) {
            val lockoutMillis = lockoutSeconds * 1000L
            store.setLockoutUntil(now() + lockoutMillis)
            store.setElapsedLockoutUntil(elapsedNow() + lockoutMillis)
            store.setLockoutBootCount(bootCount())
        }
        return lockoutSeconds
    }

    /** Clears the failure count and any running lockout after a correct entry. */
    fun registerSuccess() {
        store.setFailures(0)
        store.setLockoutUntil(0L)
        store.setElapsedLockoutUntil(0L)
        store.setLockoutBootCount(UNAVAILABLE_BOOT_COUNT)
    }

    /** Persisted failure state; backed by [SharedPreferences] in the app. */
    interface Store {
        fun getFailures(): Int
        fun setFailures(count: Int)
        fun getLockoutUntil(): Long
        fun setLockoutUntil(timestamp: Long)
        fun getElapsedLockoutUntil(): Long = 0L
        fun setElapsedLockoutUntil(timestamp: Long) = Unit
        fun getLockoutBootCount(): Int = UNAVAILABLE_BOOT_COUNT
        fun setLockoutBootCount(bootCount: Int) = Unit
        fun isRateLimitEnabled(): Boolean = true
    }

    private class SharedPreferencesStore(private val preferences: SharedPreferences) : Store {
        override fun getFailures(): Int = preferences.getInt(FAILURES_KEY, 0)
        override fun setFailures(count: Int) = preferences.edit().putInt(FAILURES_KEY, count).apply()
        override fun getLockoutUntil(): Long = preferences.getLong(LOCKOUT_UNTIL_KEY, 0L)
        override fun setLockoutUntil(timestamp: Long) =
            preferences.edit().putLong(LOCKOUT_UNTIL_KEY, timestamp).apply()
        override fun getElapsedLockoutUntil(): Long =
            preferences.getLong(LOCKOUT_ELAPSED_UNTIL_KEY, 0L)
        override fun setElapsedLockoutUntil(timestamp: Long) =
            preferences.edit().putLong(LOCKOUT_ELAPSED_UNTIL_KEY, timestamp).apply()
        override fun getLockoutBootCount(): Int =
            preferences.getInt(LOCKOUT_BOOT_COUNT_KEY, UNAVAILABLE_BOOT_COUNT)
        override fun setLockoutBootCount(bootCount: Int) =
            preferences.edit().putInt(LOCKOUT_BOOT_COUNT_KEY, bootCount).apply()
        override fun isRateLimitEnabled(): Boolean =
            preferences.getBoolean(RATE_LIMIT_ENABLED_KEY, true)
    }

    private fun secondsUntil(until: Long, currentTime: Long): Int {
        if (until <= currentTime) return 0

        // Persisted values can be malformed or come from a clock change. Saturate instead of
        // narrowing a huge positive duration to a negative Int, which would re-enable the keypad.
        val remainingMillis = runCatching { Math.subtractExact(until, currentTime) }
            .getOrDefault(Long.MAX_VALUE)
        val remainingSeconds = remainingMillis / 1000L + if (remainingMillis % 1000L == 0L) 0 else 1
        return remainingSeconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    companion object {
        private const val FAILURES_KEY = "pref_key_app_lock_wrong_attempts"
        private const val LOCKOUT_UNTIL_KEY = "pref_key_app_lock_lockout_until"
        private const val LOCKOUT_ELAPSED_UNTIL_KEY = "pref_key_app_lock_lockout_elapsed_until"
        private const val LOCKOUT_BOOT_COUNT_KEY = "pref_key_app_lock_lockout_boot_count"
        private const val RATE_LIMIT_ENABLED_KEY = "pref_key_app_lock_rate_limit"
        private const val UNAVAILABLE_BOOT_COUNT = -1

        /** Wrong entries that carry no penalty. */
        const val FREE_ATTEMPTS = 5

        /** Lockout triggered by failure FREE_ATTEMPTS + n, doubling up to the 5 minute cap. */
        private val LOCKOUT_LADDER_SECONDS = intArrayOf(30, 60, 120, 240, 300)

        /** The lockout in seconds triggered by the given consecutive failure number. */
        internal fun lockoutSecondsFor(failureCount: Int): Int {
            // The first `FREE_ATTEMPTS` failures are penalty-free. The next one starts the ladder.
            val ladderIndex = failureCount - FREE_ATTEMPTS - 1
            if (ladderIndex < 0) return 0
            return LOCKOUT_LADDER_SECONDS[ladderIndex.coerceAtMost(LOCKOUT_LADDER_SECONDS.size - 1)]
        }

        private fun readBootCount(context: Context): Int =
            runCatching {
                SystemSettings.Global.getInt(
                    context.contentResolver,
                    SystemSettings.Global.BOOT_COUNT,
                    UNAVAILABLE_BOOT_COUNT,
                )
            }.getOrDefault(UNAVAILABLE_BOOT_COUNT)
    }
}
