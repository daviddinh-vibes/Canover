/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.perf

import android.view.View
import mozilla.components.support.utils.RunWhenReadyQueue
import mozilla.components.support.utils.SafeIntent

/** Cold startup telemetry is disabled in Canover. */
class ColdStartupDurationTelemetry {

    /** Disabled in Canover. */
    @Suppress("UNUSED_PARAMETER")
    fun onHomeActivityOnCreate(
        visualCompletenessQueue: RunWhenReadyQueue,
        startupStateProvider: StartupStateProvider,
        safeIntent: SafeIntent,
        rootContainer: View,
    ) = Unit
}
