/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.utils.AppPinManager

/**
 * In-window PIN verification overlay for sensitive actions, e.g. turning App lock off
 * (BUG-030) or gating standalone autofill flows (S-03). Deliberately an activity-window overlay
 * rather than a dialog: dialog windows cannot receive touches on Huawei/HarmonyOS (BUG-020).
 *
 * The shared PIN pad is shown in the Canover palette along with forgotten-PIN recovery
 * ([AppLockRecoveryView]). Only a correct PIN calls [onVerified]; recovering via security questions
 * saves the new PIN and invokes [onPinReset]; erasing data invokes [onDataWiped]; the system back
 * gesture/button steps back from recovery or dismisses the overlay without changing anything.
 */
class PinVerifyOverlay(
    private val activity: ComponentActivity,
    private val titleText: String,
    private val onVerified: () -> Unit,
    private val onDismissed: () -> Unit,
    private val onPinReset: () -> Unit = onVerified,
    private val onDataWiped: () -> Unit = {},
) {

    private var challengeHost: PinChallengeHost? = null
    private var backCallback: OnBackPressedCallback? = null

    /** Adds the overlay over the activity content and takes over the back gesture. */
    fun show() {
        if (challengeHost != null) return

        val host = PinChallengeHost(
            context = activity,
            titleText = titleText,
            pinManager = AppPinManager(activity),
            rateLimiter = AppLockRateLimiter(activity, activity.components.settings.preferences),
            settings = activity.components.settings,
            onPinVerified = {
                onVerified()
                dismiss()
            },
            onPinReset = {
                onPinReset()
                dismiss()
            },
            onDataWiped = {
                onDataWiped()
                dismiss()
            },
        )

        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!host.handleBackPressed()) {
                    dismiss()
                }
            }
        }.also { callback ->
            activity.onBackPressedDispatcher.addCallback(callback)
        }

        if (host.attachToActivity(activity)) {
            challengeHost = host
            backCallback = callback
        } else {
            callback.remove()
            host.destroy()
            onDismissed()
        }
    }

    /** Removes the overlay and restores the back gesture. Safe to call more than once. */
    fun dismiss() {
        val host = challengeHost ?: return
        host.destroy()
        backCallback?.remove()
        backCallback = null
        challengeHost = null
        onDismissed()
    }
}
