/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import android.content.Context
import android.provider.Settings as AndroidSettings
import org.mozilla.fenix.FenixApplication
import org.mozilla.fenix.R

internal object SystemMotionSettings {
    fun isReducedMotion(context: Context): Boolean {
        // Read from preloaded app settings first so Activity ContextImpls do not hit
        // ContextImpl.getDataDir()/File.exists() under StrictMode on cold navigation.
        val canoverReducedMotion =
            (context.applicationContext as? FenixApplication)?.components?.settings?.canoverReduceMotion
                ?: context.getSharedPreferences(Settings.FENIX_PREFERENCES, Context.MODE_PRIVATE)
                    .getBoolean(context.getString(R.string.pref_key_canover_reduce_motion), false)
        return try {
            isReducedMotion(
                transitionAnimationScale =
                    AndroidSettings.Global.getFloat(
                        context.contentResolver,
                        AndroidSettings.Global.TRANSITION_ANIMATION_SCALE,
                        1f,
                    ),
                animatorDurationScale =
                    AndroidSettings.Global.getFloat(
                        context.contentResolver,
                        AndroidSettings.Global.ANIMATOR_DURATION_SCALE,
                        1f,
                    ),
                canoverReducedMotion = canoverReducedMotion,
            )
        } catch (_: Exception) {
            canoverReducedMotion
        }
    }

    internal fun isReducedMotion(
        transitionAnimationScale: Float,
        animatorDurationScale: Float,
    ): Boolean = transitionAnimationScale <= 0f || animatorDurationScale <= 0f

    internal fun isReducedMotion(
        transitionAnimationScale: Float,
        animatorDurationScale: Float,
        canoverReducedMotion: Boolean,
    ): Boolean = isReducedMotion(transitionAnimationScale, animatorDurationScale) || canoverReducedMotion
}
