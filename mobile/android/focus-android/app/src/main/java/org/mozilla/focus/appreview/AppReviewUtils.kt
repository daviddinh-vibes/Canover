/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.focus.appreview

import android.app.Activity
import android.content.Context

/** Utility class for in-app review. Review prompt is disabled in this build. */
object AppReviewUtils {
    /**
     * Shows in app review when available.
     *
     * @param activity where In App review is triggered
     */
    @Suppress("UNUSED_PARAMETER")
    fun showAppReview(activity: Activity) = Unit

    /**
     * Set the number of app openings and the flag when In App Review is needed.
     *
     * @param context needed for SharePref
     */
    @Suppress("UNUSED_PARAMETER")
    fun addAppOpenings(context: Context) = Unit
}
