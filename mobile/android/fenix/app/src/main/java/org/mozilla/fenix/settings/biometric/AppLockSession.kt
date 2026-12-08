/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import android.os.SystemClock
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.utils.AppPinManager

/** Shared App lock eligibility check across browser and autofill activities. */
internal object AppLockGate {
    fun hasLockConfigured(
        context: Context,
        pinManager: AppPinManager = AppPinManager(context),
    ): Boolean = context.components.settings.appLockEnabled && pinManager.hasPin()

    fun shouldRequireUnlock(
        context: Context,
        session: AppLockSession = AppLockSession.shared,
        pinManager: AppPinManager = AppPinManager(context),
    ): Boolean {
        if (!hasLockConfigured(context, pinManager)) return false
        val timeout = AppLockTimeout.toMillis(context.components.settings.appLockTimeoutMinutes)
        return session.shouldLock(timeout)
    }
}

/** The auto-lock timeouts offered in Settings, in minutes. */
object AppLockTimeout {
    /** Recommended default: long enough for quick app switches, short enough to matter. */
    const val DEFAULT_MINUTES = 2

    /** The only values the UI offers. Anything else falls back to [DEFAULT_MINUTES]. */
    val VALID_MINUTES = listOf(1, 2, 5, 10)

    /** Coerces persisted values (old builds, manual edits) into a supported timeout. */
    fun sanitize(minutes: Int): Int = minutes.takeIf { it in VALID_MINUTES } ?: DEFAULT_MINUTES

    /** Converts a sanitized timeout to milliseconds. */
    fun toMillis(minutes: Int): Long = sanitize(minutes) * 60_000L
}

/**
 * Tracks whether the app lock should engage after the app has been in the background or the
 * screen has been off.
 *
 * The session deliberately lives in memory only: a process death or a reboot must never restore an
 * "unlocked" state, so a fresh process always fails closed and asks for the PIN. A rotation or
 * other configuration change keeps the same session, so it does not spuriously lock.
 *
 * Timeouts use [SystemClock.elapsedRealtime] because it is monotonic and survives wall-clock
 * changes. The wall clock is also recorded to detect a reboot (elapsed time resets to a small
 * value) and manual clock rollbacks; either condition locks immediately.
 */
internal class AppLockSession(
    private val elapsedNow: () -> Long = SystemClock::elapsedRealtime,
    private val wallNow: () -> Long = System::currentTimeMillis,
) {
    private var hasSession = false
    private var backgroundElapsed: Long? = null
    private var backgroundWall: Long? = null

    /** Whether the lock is currently engaged for this session. */
    var isLocked: Boolean = false
        private set

    /** Called after a successful PIN entry. Starts an unlocked foreground session. */
    fun onUnlocked() {
        hasSession = true
        isLocked = false
        backgroundElapsed = null
        backgroundWall = null
    }

    /** Records the moment the app left the foreground or the screen turned off. */
    fun onBackground() {
        if (!hasSession) return
        // Multiple lifecycle/screen-off callbacks can describe the same background period.
        // Keep the first timestamp so repeated callbacks cannot extend the grace window.
        if (backgroundElapsed != null && backgroundWall != null) return
        backgroundElapsed = elapsedNow()
        backgroundWall = wallNow()
    }

    /** Whether the PIN must be requested now, given the configured [timeoutMillis]. */
    fun shouldLock(timeoutMillis: Long): Boolean {
        if (isLocked) return true
        if (!hasSession) return true

        val backgroundElapsed = backgroundElapsed ?: return false
        val backgroundWall = backgroundWall ?: return false
        val nowElapsed = elapsedNow()
        val nowWall = wallNow()

        // Reboot (monotonic clock reset) or wall-clock rollback: fail closed.
        if (nowElapsed < backgroundElapsed || nowWall < backgroundWall) return true

        return nowElapsed - backgroundElapsed >= timeoutMillis
    }

    /** Clears the background inactivity timestamp when returning to the foreground unlocked. */
    fun onForeground() {
        if (!isLocked) {
            backgroundElapsed = null
            backgroundWall = null
        }
    }

    /** Engages the lock and keeps it engaged until [onUnlocked]. */
    fun lock() {
        isLocked = true
    }

    /** Forgets everything when app lock is disabled, so re-enabling starts from a locked state. */
    fun onDisabled() {
        hasSession = false
        isLocked = false
        backgroundElapsed = null
        backgroundWall = null
    }

    companion object {
        /** The single session for the process. */
        val shared = AppLockSession()
    }
}
