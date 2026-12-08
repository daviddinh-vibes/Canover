/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.app.Activity
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import mozilla.components.support.ktx.android.view.createWindowInsetsController
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings

/**
 * Builds and coordinates the full-screen Canover PIN challenge UI shared by [AppLockController]
 * and [PinVerifyOverlay]: primary PIN pad, shared rate-limiter countdown, "Forgot PIN?" trigger,
 * and the in-window [AppLockRecoveryView].
 */
internal class PinChallengeHost(
    private val context: Context,
    private val titleText: String,
    private val pinManager: AppPinManager = AppPinManager(context),
    private val rateLimiter: AppLockRateLimiter = AppLockRateLimiter(
        context,
        context.components.settings.preferences,
    ),
    private val settings: Settings = context.components.settings,
    private val wipeAction: suspend () -> Unit = { AppLockDataResetter(context).wipeAll() },
    private val onPinVerified: () -> Unit,
    private val onPinReset: () -> Unit = onPinVerified,
    private val onDataWiped: () -> Unit,
    private val onRecoveryModeChanged: (Boolean) -> Unit = {},
    private val scopeProvider: () -> CoroutineScope = {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    },
) {
    private val palette = PinEntryPalette.forContext(context)
    private val density = context.resources.displayMetrics.density
    private val countdown = LockoutCountdown { remaining -> onCountdownTick(remaining) }
    private var savedWindowStyle: SavedWindowStyle? = null

    val rootView: FrameLayout
    private val primaryContainer: LinearLayout
    private val titleView: TextView
    private val keypad: PinKeypadView
    private val forgotPinButton: Button
    private val recoveryView: AppLockRecoveryView

    init {
        val overlayElevationPx = 1000f * density
        rootView = FrameLayout(context).apply {
            isClickable = true
            isFocusable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setBackgroundColor(palette.background)
            ViewCompat.setElevation(this, overlayElevationPx)
            ViewCompat.setTranslationZ(this, overlayElevationPx)
            setOnTouchListener { _, _ -> true }
        }

        val spacing = (24 * density).toInt()
        primaryContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(spacing, spacing, spacing, spacing)
        }
        // Allow vertical scrolling when extreme font/display scaling exceeds short landscape viewports.
        val scrollContainer = ScrollView(context).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(
                primaryContainer,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        rootView.addView(
            scrollContainer,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        titleView = TextView(context).apply {
            text = titleText
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(palette.keyText)
        }
        ViewCompat.setAccessibilityPaneTitle(rootView, titleView.text)
        ViewCompat.setAccessibilityHeading(titleView, true)
        primaryContainer.addView(
            titleView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = spacing },
        )

        keypad = PinKeypadView(context)
        primaryContainer.addView(
            keypad,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        // Unlock prompts hide the confirm key, display the exact stored PIN digit count, and
        // auto-submit as soon as all digits have been entered.
        keypad.showConfirmKey = false
        syncKeypadLength()
        keypad.requestFocus()

        keypad.onPinChanged = { candidate ->
            // Fallback for pre-existing records missing a stored length: auto-verify once at least
            // MIN_PIN_LENGTH digits are typed, which also upgrades the stored record with the length.
            if (keypad.submitLength == null && candidate.length >= AppPinManager.MIN_PIN_LENGTH) {
                if (pinManager.verifyPin(candidate)) {
                    syncKeypadLength()
                    rateLimiter.registerSuccess()
                    onPinVerified()
                } else if (candidate.length == AppPinManager.MAX_PIN_LENGTH) {
                    handleWrongEntry()
                }
            }
        }

        keypad.onPinCompleted = { pin ->
            if (pinManager.verifyPin(pin)) {
                rateLimiter.registerSuccess()
                onPinVerified()
            } else {
                handleWrongEntry()
            }
        }

        forgotPinButton = Button(context).apply {
            id = R.id.app_lock_forgot_pin_button
            setText(R.string.app_lock_forgot_pin)
            isAllCaps = false
            minHeight = (48 * density).toInt()
            setTextColor(palette.keyText)
            setPadding((20 * density).toInt(), (10 * density).toInt(), (20 * density).toInt(), (10 * density).toInt())
            background = GradientDrawable().apply {
                setColor(palette.keyTop)
                cornerRadius = 12 * density
                setStroke((1 * density).toInt(), palette.keyStroke)
            }
            setOnClickListener { openRecoveryPanel() }
        }
        primaryContainer.addView(
            forgotPinButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = (16 * density).toInt() },
        )

        recoveryView = AppLockRecoveryView(
            context = context,
            pinManager = pinManager,
            rateLimiter = rateLimiter,
            settings = settings,
            wipeAction = wipeAction,
            onBackToPin = { closeRecoveryPanel() },
            onPinReset = onPinReset,
            onDataWiped = onDataWiped,
            scopeProvider = scopeProvider,
        ).apply {
            visibility = View.GONE
        }
        rootView.addView(
            recoveryView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        syncLockoutFromRateLimiter(announceIfLockedOut = true)
    }

    private data class SavedSiblingState(
        val view: View,
        val importantForAccessibility: Int,
        val descendantFocusability: Int?,
    )

    private data class SavedWindowStyle(
        val statusBarColor: Int,
        val navigationBarColor: Int,
        val navigationBarDividerColor: Int?,
        val lightStatusBars: Boolean,
        val lightNavigationBars: Boolean,
    )

    private val savedSiblingStates = mutableListOf<SavedSiblingState>()
    private var attachedActivity: Activity? = null
    private val dialogGuardCallbacks =
        object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentStarted(fm: FragmentManager, f: Fragment) {
                if (f is DialogFragment) {
                    runCatching { f.dismissAllowingStateLoss() }
                }
            }

            override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
                if (f is DialogFragment) {
                    runCatching { f.dismissAllowingStateLoss() }
                }
            }
        }

    /**
     * Dismisses any open menus, dialogs, or keyboards, suppresses underlying content focus and
     * accessibility, and mounts [rootView] at the top of [activity]'s content container so nothing
     * can cover the PIN prompt.
     */
    fun attachToActivity(activity: Activity): Boolean {
        val contentContainer =
            activity.window?.decorView?.findViewById<ViewGroup>(android.R.id.content) ?: return false
        dismissCompetingOverlays(activity)
        attachedActivity = activity
        applyWindowStyle(activity.window)
        if (activity is FragmentActivity) {
            runCatching {
                activity.supportFragmentManager.registerFragmentLifecycleCallbacks(
                    dialogGuardCallbacks,
                    true,
                )
            }
        }

        savedSiblingStates.clear()
        for (i in 0 until contentContainer.childCount) {
            val child = contentContainer.getChildAt(i)
            if (child !== rootView) {
                savedSiblingStates.add(
                    SavedSiblingState(
                        view = child,
                        importantForAccessibility = child.importantForAccessibility,
                        descendantFocusability = (child as? ViewGroup)?.descendantFocusability,
                    ),
                )
                child.clearFocus()
                child.importantForAccessibility =
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                if (child is ViewGroup) {
                    child.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                }
            }
        }

        if (rootView.parent !== contentContainer) {
            (rootView.parent as? ViewGroup)?.removeView(rootView)
            contentContainer.addView(
                rootView,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        rootView.bringToFront()
        keypad.requestFocus()
        return true
    }

    /** Returns whether the PIN challenge is still mounted and visible in this activity. */
    fun isMountedIn(activity: Activity): Boolean {
        val contentContainer =
            activity.window?.decorView?.findViewById<ViewGroup>(android.R.id.content) ?: return false
        return rootView.parent === contentContainer && rootView.visibility == View.VISIBLE
    }

    /** Detaches [rootView], unregisters the dialog guard, and restores sibling view states. */
    fun detachFromActivity() {
        val activity = attachedActivity
        activity?.let { restoreWindowStyle(it.window) }
        if (activity is FragmentActivity) {
            runCatching {
                activity.supportFragmentManager.unregisterFragmentLifecycleCallbacks(
                    dialogGuardCallbacks,
                )
            }
        }
        attachedActivity = null

        for (saved in savedSiblingStates) {
            saved.view.importantForAccessibility = saved.importantForAccessibility
            if (saved.view is ViewGroup && saved.descendantFocusability != null) {
                saved.view.descendantFocusability = saved.descendantFocusability
            }
        }
        savedSiblingStates.clear()
        (rootView.parent as? ViewGroup)?.removeView(rootView)
    }

    @Suppress("DEPRECATION")
    private fun applyWindowStyle(window: Window) {
        if (savedWindowStyle == null) {
            val insetsController = window.createWindowInsetsController()
            savedWindowStyle = SavedWindowStyle(
                statusBarColor = window.statusBarColor,
                navigationBarColor = window.navigationBarColor,
                navigationBarDividerColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    window.navigationBarDividerColor
                } else {
                    null
                },
                lightStatusBars = insetsController.isAppearanceLightStatusBars,
                lightNavigationBars = insetsController.isAppearanceLightNavigationBars,
            )
        }

        window.statusBarColor = palette.background
        window.navigationBarColor = palette.background
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.navigationBarDividerColor = palette.cardStroke
        }
        window.createWindowInsetsController().apply {
            isAppearanceLightStatusBars = !palette.isDark
            isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreWindowStyle(window: Window) {
        val saved = savedWindowStyle ?: return
        window.statusBarColor = saved.statusBarColor
        window.navigationBarColor = saved.navigationBarColor
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            saved.navigationBarDividerColor?.let { window.navigationBarDividerColor = it }
        }
        window.createWindowInsetsController().apply {
            isAppearanceLightStatusBars = saved.lightStatusBars
            isAppearanceLightNavigationBars = saved.lightNavigationBars
        }
        savedWindowStyle = null
    }

    /** Handles a system back gesture while inside the recovery panel; returns true if consumed. */
    fun handleBackPressed(): Boolean = recoveryView.handleBackPressed()

    /** Cancels active countdowns and detaches recovery timers before the overlay is removed. */
    fun destroy() {
        countdown.cancel()
        recoveryView.cancelTimers()
        onRecoveryModeChanged(false)
        detachFromActivity()
    }

    private fun openRecoveryPanel() {
        countdown.cancel()
        primaryContainer.visibility = View.GONE
        recoveryView.visibility = View.VISIBLE
        recoveryView.openRecovery()
        onRecoveryModeChanged(true)
    }

    private fun closeRecoveryPanel() {
        recoveryView.visibility = View.GONE
        primaryContainer.visibility = View.VISIBLE
        syncKeypadLength()
        syncLockoutFromRateLimiter(announceIfLockedOut = false)
        keypad.requestFocus()
        onRecoveryModeChanged(false)
    }

    private fun syncKeypadLength() {
        val pinLength = pinManager.pinLength()
        keypad.submitLength = pinLength
        keypad.displayDotCount = pinLength
    }

    private fun syncLockoutFromRateLimiter(announceIfLockedOut: Boolean) {
        val remaining = rateLimiter.remainingLockoutSeconds()
        if (remaining > 0) {
            keypad.inputEnabled = false
            countdown.start(remaining)
            if (announceIfLockedOut) {
                titleView.announceCompat(titleView.text)
            }
        } else {
            keypad.inputEnabled = true
            keypad.reset()
            titleView.text = titleText
        }
    }

    private fun handleWrongEntry() {
        keypad.reset()
        val lockoutSeconds = rateLimiter.registerFailure()
        if (lockoutSeconds > 0) {
            keypad.inputEnabled = false
            countdown.start(lockoutSeconds)
            titleView.announceCompat(titleView.text)
        } else {
            titleView.text = context.getString(R.string.app_lock_wrong_pin)
            titleView.announceCompat(titleView.text)
        }
    }

    private fun onCountdownTick(remainingSeconds: Int) {
        if (remainingSeconds <= 0) {
            keypad.inputEnabled = true
            keypad.reset()
            titleView.text = titleText
            titleView.announceCompat(titleView.text)
        } else {
            titleView.text =
                context.getString(R.string.app_lock_rate_limited_title, remainingSeconds)
        }
    }

    companion object {
        /**
         * Dismisses any open [DialogFragment]s (such as the menu bottom sheet, tabs tray, or
         * prompts), closes options/context menus, and hides the soft keyboard so no secondary
         * window can sit above the PIN prompt.
         */
        internal fun dismissCompetingOverlays(activity: Activity) {
            runCatching { activity.closeOptionsMenu() }
            runCatching { activity.closeContextMenu() }
            runCatching {
                val imm =
                    activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                val decor = activity.window?.decorView
                if (decor != null) {
                    imm?.hideSoftInputFromWindow(decor.windowToken, 0)
                }
            }
            if (activity is FragmentActivity) {
                dismissDialogFragmentsRecursively(activity.supportFragmentManager)
            }
        }

        private fun dismissDialogFragmentsRecursively(fragmentManager: FragmentManager) {
            val snapshot = runCatching { fragmentManager.fragments.toList() }.getOrDefault(emptyList())
            for (fragment in snapshot) {
                if (fragment == null) continue
                if (fragment.isAdded) {
                    runCatching {
                        dismissDialogFragmentsRecursively(fragment.childFragmentManager)
                    }
                }
                if (fragment is DialogFragment) {
                    runCatching { fragment.dismissAllowingStateLoss() }
                }
            }
        }
    }
}
