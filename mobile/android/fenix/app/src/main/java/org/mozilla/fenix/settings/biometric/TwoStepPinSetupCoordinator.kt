/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.widget.TextView
import org.mozilla.fenix.R

/**
 * Shared two-step PIN entry state machine for [PinKeypadView]: first entry, confirmation entry,
 * mismatch reset, and completion callback.
 */
internal class TwoStepPinSetupCoordinator(
    private val instructions: TextView,
    private val keypad: PinKeypadView,
    private val onConfirmed: (String) -> Unit,
) {
    private var firstPin: String? = null

    init {
        reset()
        keypad.onPinCompleted = { pin -> handleCompletedPin(pin) }
    }

    /** Clears any partial entry and resets instructions to the initial prompt. */
    fun reset() {
        firstPin = null
        keypad.showConfirmKey = true
        keypad.submitLength = null
        keypad.displayDotCount = null
        keypad.reset()
        instructions.setText(R.string.app_lock_setup_enter)
    }

    private fun handleCompletedPin(pin: String) {
        val first = firstPin
        if (first == null) {
            firstPin = pin
            keypad.showConfirmKey = false
            keypad.submitLength = pin.length
            keypad.displayDotCount = pin.length
            instructions.setText(R.string.app_lock_setup_confirm)
            keypad.reset()
        } else if (pin == first) {
            onConfirmed(pin)
        } else {
            firstPin = null
            keypad.showConfirmKey = true
            keypad.submitLength = null
            keypad.displayDotCount = null
            instructions.setText(R.string.app_lock_setup_mismatch)
            keypad.reset()
        }
    }
}
