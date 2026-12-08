/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.perf

import android.content.Context
import kotlinx.coroutines.CoroutineScope

/** Storage stats Glean reporting is disabled in Canover. */
object StorageStatsMetrics {
    /** Disabled in Canover. */
    @Suppress("UNUSED_PARAMETER")
    fun report(context: Context, scope: CoroutineScope) = Unit

    /** Disabled in Canover. */
    @Suppress("UNUSED_PARAMETER")
    fun reportSync(context: Context) = Unit
}
