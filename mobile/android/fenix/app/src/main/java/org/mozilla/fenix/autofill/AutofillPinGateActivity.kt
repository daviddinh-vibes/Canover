/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.autofill

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.settings.biometric.AppLockGate
import org.mozilla.fenix.settings.biometric.AppLockSession
import org.mozilla.fenix.settings.biometric.PinVerifyOverlay

/**
 * Enforces Canover's App lock PIN before forwarding to the underlying Android Autofill activity
 * (S-03), so Autofill prompts and saved credentials are protected by the same lock policy as
 * the browser windows.
 */
abstract class BaseAutofillPinGateActivity : ComponentActivity() {
    protected abstract val targetActivity: Class<out Activity>?

    private var forwarded = false
    private var pinAccepted = false
    private var pinOverlay: PinVerifyOverlay? = null

    private val forwardLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            setResult(result.resultCode, result.data)
            finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState?.getBoolean(KEY_FORWARDED, false) == true) {
            forwarded = true
            return
        }

        if (!AppLockGate.shouldRequireUnlock(this)) {
            proceedAfterUnlock()
            return
        }

        if (!components.settings.allowScreenCaptureInSecureScreens) {
            window.addFlags(FLAG_SECURE)
        }

        pinOverlay = PinVerifyOverlay(
            activity = this,
            titleText = getString(R.string.app_lock_prompt_title),
            onVerified = {
                pinAccepted = true
                AppLockSession.shared.onUnlocked()
                proceedAfterUnlock()
            },
            onDismissed = {
                pinOverlay = null
                if (!pinAccepted && !forwarded) {
                    setResult(RESULT_CANCELED)
                    finish()
                }
            },
        ).also { it.show() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_FORWARDED, forwarded)
    }

    override fun onDestroy() {
        pinOverlay?.dismiss()
        pinOverlay = null
        super.onDestroy()
    }

    private fun proceedAfterUnlock() {
        val target = targetActivity
        if (target == null) {
            setResult(RESULT_OK)
            finish()
            return
        }

        forwarded = true
        val forwardIntent = Intent(intent).apply {
            setClass(this@BaseAutofillPinGateActivity, target)
            removeFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT)
        }
        forwardLauncher.launch(forwardIntent)
    }

    private companion object {
        private const val KEY_FORWARDED = "autofill_pin_gate_forwarded"
    }
}

/** App lock PIN gate preceding [AutofillUnlockActivity]. */
class AutofillUnlockGateActivity : BaseAutofillPinGateActivity() {
    override val targetActivity: Class<out Activity> = AutofillUnlockActivity::class.java
}

/** App lock PIN gate preceding [AutofillConfirmActivity]. */
class AutofillConfirmGateActivity : BaseAutofillPinGateActivity() {
    override val targetActivity: Class<out Activity> = AutofillConfirmActivity::class.java
}

/** App lock PIN gate preceding [AutofillSearchActivity]. */
class AutofillSearchGateActivity : BaseAutofillPinGateActivity() {
    override val targetActivity: Class<out Activity> = AutofillSearchActivity::class.java
}

/** Standalone full-screen PIN re-verification prompt when an open autofill flow times out. */
class AutofillReverifyActivity : BaseAutofillPinGateActivity() {
    override val targetActivity: Class<out Activity>? = null
}

/**
 * Protects credential-bearing autofill screens with [FLAG_SECURE] and requires PIN re-entry if
 * the App lock session expires while the activity is backgrounded.
 */
internal fun installAutofillAppLockGuard(activity: ComponentActivity) {
    var awaitingReverify = false
    val reverifyLauncher = activity.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        awaitingReverify = false
        if (result.resultCode != Activity.RESULT_OK) {
            activity.setResult(Activity.RESULT_CANCELED)
            activity.finish()
        }
    }

    activity.lifecycle.addObserver(
        object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                updateSecureWindowFlag(activity)
            }

            override fun onResume(owner: LifecycleOwner) {
                updateSecureWindowFlag(activity)
                if (!awaitingReverify && AppLockGate.shouldRequireUnlock(activity)) {
                    awaitingReverify = true
                    reverifyLauncher.launch(Intent(activity, AutofillReverifyActivity::class.java))
                }
            }

            override fun onStop(owner: LifecycleOwner) {
                if (!awaitingReverify && AppLockGate.hasLockConfigured(activity)) {
                    AppLockSession.shared.onBackground()
                }
            }
        },
    )
}

private fun updateSecureWindowFlag(activity: ComponentActivity) {
    if (activity.components.settings.allowScreenCaptureInSecureScreens) {
        activity.window.clearFlags(FLAG_SECURE)
    } else {
        activity.window.addFlags(FLAG_SECURE)
    }
}
