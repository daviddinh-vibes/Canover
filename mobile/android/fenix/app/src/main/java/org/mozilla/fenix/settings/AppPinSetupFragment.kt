/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.settings.biometric.AppLockSession
import org.mozilla.fenix.settings.biometric.PinKeypadView
import org.mozilla.fenix.settings.biometric.TwoStepPinSetupCoordinator
import org.mozilla.fenix.utils.AppPinManager

/**
 * Two-step PIN setup for App lock: the user picks a 4-to-8-digit PIN and confirms it, then
 * App lock is enabled. Uses the same PIN keypad design as the lock screen.
 */
class AppPinSetupFragment : Fragment() {

    private val pinManager by lazy { AppPinManager(requireContext()) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? = inflater.inflate(R.layout.fragment_app_pin_setup, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val instructions = view.findViewById<TextView>(R.id.pin_setup_instructions)
        val keypad = view.findViewById<PinKeypadView>(R.id.pin_setup_keypad)

        TwoStepPinSetupCoordinator(
            instructions = instructions,
            keypad = keypad,
            onConfirmed = { pin ->
                pinManager.setPin(pin)
                requireContext().components.settings.appLockEnabled = true
                // The user just proved knowledge of the PIN, so the current foreground session is
                // unlocked; otherwise the next background/foreground would lock immediately.
                AppLockSession.shared.onUnlocked()
                parentFragmentManager.popBackStack()
            },
        )
    }

    override fun onResume() {
        super.onResume()
        activity?.title = getString(R.string.app_lock_setup_title)
    }
}
