/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.os.Handler
import android.os.Looper

/**
 * One-second ticker used while a wrong-PIN lockout runs, shared by the lock overlay and the
 * PIN verification overlay. [onTick] receives the seconds remaining, ending with 0 so the
 * owner can re-enable the keypad.
 */
class LockoutCountdown(private val onTick: (Int) -> Unit) {

    private val handler = Handler(Looper.getMainLooper())
    private var secondsLeft = 0

    /** Whether a countdown is currently running. */
    val isRunning: Boolean
        get() = secondsLeft > 0

    /** Starts (or restarts) the countdown at [seconds]; 0 or less is a no-op. */
    fun start(seconds: Int) {
        cancel()
        if (seconds <= 0) return
        secondsLeft = seconds
        onTick(secondsLeft)
        scheduleNextTick()
    }

    /** Stops the countdown without a final tick. */
    fun cancel() {
        handler.removeCallbacksAndMessages(null)
        secondsLeft = 0
    }

    private fun scheduleNextTick() {
        handler.postDelayed(
            {
                if (secondsLeft > 0) {
                    secondsLeft -= 1
                    onTick(secondsLeft)
                    if (secondsLeft > 0) scheduleNextTick()
                }
            },
            1000L,
        )
    }
}
