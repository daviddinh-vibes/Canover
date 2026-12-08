/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components

/**
 * Locks the whole browser behind the in-app Canover PIN keypad (pindark.svg / pinlight.svg
 * design).
 *
 * The lock engages when the app returns to the foreground after the configured inactivity timeout
 * (measured while the app is in the background or the screen is off), and always on a fresh
 * process. While locked the window is flagged [FLAG_SECURE] unless the debug-only sensitive-screen
 * screenshot override is enabled. The PIN pad is shown as a full-screen overlay inside the activity
 * window (deliberately not a dialog: dialog windows cannot receive touches on Huawei/HarmonyOS,
 * see BUG-020).
 *
 * The same [FLAG_SECURE] flag is also applied when the app is paused even if the timeout has not
 * expired yet. Otherwise the app-switcher snapshot during the grace period would expose the last
 * page, silently weakening the lock.
 */
class AppLockController internal constructor(
    private val activity: Context,
    private val session: AppLockSession = AppLockSession.shared,
    /**
     * Called when the lock releases its FLAG_SECURE claim (unlock, or resume while unlocked).
     * HomeActivity passes [HomeActivity.updateSecureWindowFlags] so private browsing can keep
     * its own secure flag; the default keeps the old unconditional clear.
     */
    private val onSecureFlagReleased: (() -> Unit)? = null,
) {

    /**
     * Whether the lock currently requires FLAG_SECURE on the activity window (locked, or
     * backgrounded with a lock configured). HomeActivity consults this before clearing the
     * flag for normal browsing, so the two owners of the flag do not fight (BUG-033).
     */
    var secureFlagRequired: Boolean = false
        private set

    private val pinManager by lazy { org.mozilla.fenix.utils.AppPinManager(activity) }
    private val rateLimiter = AppLockRateLimiter(activity, activity.components.settings.preferences)

    private var showOverlayOnResume = false
    private var challengeHost: PinChallengeHost? = null
    private var recoveryBackCallback: OnBackPressedCallback? = null

    private val screenReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        if (hasLockConfigured()) {
                            session.onBackground()
                            addSecureFlag()
                        }
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        // The activity may not have gone through onStop while the screen was off,
                        // so re-evaluate and let the pending overlay show once resumed.
                        maybeLock()
                        val hostActivity = activity.asActivity()
                        val isResumed = (hostActivity as? LifecycleOwner)
                            ?.lifecycle
                            ?.currentState
                            ?.isAtLeast(Lifecycle.State.RESUMED) == true
                        if (showOverlayOnResume && isResumed) {
                            hostActivity.window?.decorView?.post {
                                val isStillResumed = (hostActivity as? LifecycleOwner)
                                    ?.lifecycle
                                    ?.currentState
                                    ?.isAtLeast(Lifecycle.State.RESUMED) == true
                                if (isStillResumed) onActivityResumed()
                            }
                        }
                    }
                }
            }
        }

    private val userPresentReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_USER_PRESENT) onUserPresent()
            }
        }

    init {
        runCatching {
            ContextCompat.registerReceiver(
                activity,
                screenReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        runCatching {
            // USER_PRESENT is protected by Android and sent from SystemUI. Export this receiver
            // so the privileged system app can deliver the wake event on Android 14+.
            ContextCompat.registerReceiver(
                activity,
                userPresentReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
    }

    /** Evaluates the timeout when the activity comes to the foreground. */
    fun onActivityStarted() {
        maybeLock()
    }

    /**
     * Shows the PIN pad overlay for an engaged lock, or clears the background-only secure flag
     * when the app is still within its grace period.
     */
    fun onActivityResumed() {
        maybeLock()
        if (!session.isLocked) {
            // Clear the background timestamp so returning within the grace window doesn't let
            // the earlier background timestamp expire during active foreground use.
            session.onForeground()
            // Another activity may have completed the shared PIN challenge while this
            // controller still holds a stale overlay. Never re-show it after that unlock.
            showOverlayOnResume = false
            removeOverlay()
            clearSecureFlag()
        } else if (showOverlayOnResume) {
            showOverlayOnResume = false
            showOverlay()
        }
    }

    /**
     * Protects the app-switcher snapshot even before the timeout expires. The flag is removed in
     * [onActivityResumed] only when the session is unlocked.
     */
    fun onActivityPaused() {
        if (hasLockConfigured()) addSecureFlag()
    }

    /** Starts the inactivity clock when the app leaves the foreground. */
    fun onActivityStopped() {
        if (hasLockConfigured()) session.onBackground()
    }

    /** Releases the screen-state receiver with the activity. */
    fun onActivityDestroyed() {
        removeOverlay()
        runCatching { activity.unregisterReceiver(screenReceiver) }
        runCatching { activity.unregisterReceiver(userPresentReceiver) }
    }

    private fun onUserPresent() {
        maybeLock()
        val hostActivity = activity.asActivity()
        val isResumed = (hostActivity as? LifecycleOwner)
            ?.lifecycle
            ?.currentState
            ?.isAtLeast(Lifecycle.State.RESUMED) == true
        if (isResumed) {
            hostActivity.window?.decorView?.post {
                val isStillResumed = (hostActivity as? LifecycleOwner)
                    ?.lifecycle
                    ?.currentState
                    ?.isAtLeast(Lifecycle.State.RESUMED) == true
                if (isStillResumed) onActivityResumed()
            }
        }
    }

    private fun maybeLock() {
        if (!hasLockConfigured()) {
            disableLock()
            return
        }

        val timeout = AppLockTimeout.toMillis(activity.components.settings.appLockTimeoutMinutes)
        if (session.shouldLock(timeout)) {
            session.lock()
            ensureOverlayForLockedSession()
            addSecureFlag()
        } else if (session.isLocked) {
            ensureOverlayForLockedSession()
            addSecureFlag()
        }
    }

    /** Keeps a locked session's PIN challenge mounted after content or lifecycle replacement. */
    private fun ensureOverlayForLockedSession() {
        val hostActivity = activity.asActivity()
        if (challengeHost?.let { host ->
                hostActivity?.let(host::isMountedIn)
            } != true
        ) {
            // A navigation or OEM lifecycle transition can replace the content tree after the
            // host was mounted. Drop the stale host so resume retries a clean attachment.
            removeOverlay()
            showOverlayOnResume = true
        } else {
            hostActivity?.let { PinChallengeHost.dismissCompetingOverlays(it) }
            challengeHost?.rootView?.bringToFront()
        }
    }

    private fun hasLockConfigured(): Boolean =
        AppLockGate.hasLockConfigured(activity, pinManager)

    private fun disableLock() {
        session.onDisabled()
        showOverlayOnResume = false
        removeOverlay()
        clearSecureFlag()
    }

    private fun showOverlay() {
        val hostActivity = activity.asActivity() ?: return
        if (challengeHost != null) return

        var callback: OnBackPressedCallback? = null
        val host = PinChallengeHost(
            context = hostActivity,
            titleText = hostActivity.getString(R.string.app_lock_prompt_title),
            pinManager = pinManager,
            rateLimiter = rateLimiter,
            settings = hostActivity.components.settings,
            onPinVerified = { unlock() },
            onPinReset = { unlock() },
            onDataWiped = { disableLock() },
            onRecoveryModeChanged = { inRecovery -> callback?.isEnabled = inRecovery },
        )

        if (hostActivity is ComponentActivity) {
            callback = object : OnBackPressedCallback(false) {
                override fun handleOnBackPressed() {
                    if (!host.handleBackPressed()) {
                        isEnabled = false
                    }
                }
            }.also { backCallback ->
                hostActivity.onBackPressedDispatcher.addCallback(backCallback)
            }
        }

        if (host.attachToActivity(hostActivity)) {
            challengeHost = host
            recoveryBackCallback = callback
        } else {
            callback?.remove()
            host.destroy()
            showOverlayOnResume = true
        }
    }

    private fun unlock() {
        session.onUnlocked()
        removeOverlay()
        clearSecureFlag()
    }

    private fun removeOverlay() {
        recoveryBackCallback?.remove()
        recoveryBackCallback = null
        val host = challengeHost ?: return
        host.destroy()
        challengeHost = null
    }

    private fun addSecureFlag() {
        secureFlagRequired = true
        if (!activity.components.settings.allowScreenCaptureInSecureScreens) {
            activity.asActivity()?.window?.addFlags(FLAG_SECURE)
        }
    }

    private fun clearSecureFlag() {
        secureFlagRequired = false
        if (onSecureFlagReleased != null) {
            onSecureFlagReleased.invoke()
        } else {
            activity.asActivity()?.window?.clearFlags(FLAG_SECURE)
        }
    }

    private fun Context.asActivity(): android.app.Activity? = this as? android.app.Activity
}
