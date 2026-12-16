/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import android.content.Context
import mozilla.components.feature.push.AutoPushFeature
import mozilla.components.lib.crash.CrashReporter

/**
 * Component group for push services. Push is disabled in this build.
 */
class Push(@Suppress("UNUSED_PARAMETER") val context: Context, @Suppress("UNUSED_PARAMETER") crashReporter: CrashReporter) {
    val feature: AutoPushFeature? = null
}
