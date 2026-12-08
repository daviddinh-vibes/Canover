/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.perf

import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** Startup type Glean telemetry is disabled in Canover. */
@Suppress("UnusedPrivateProperty", "UNUSED_PARAMETER")
class StartupTypeTelemetry(
    private val startupStateProvider: StartupStateProvider,
    private val startupPathProvider: StartupPathProvider,
    private val applicationScope: CoroutineScope,
) {
    /** Disabled in Canover. */
    fun attachOnHomeActivityOnCreate(lifecycle: Lifecycle) = Unit

    /** Disabled in Canover. */
    fun record(dispatcher: CoroutineDispatcher = Dispatchers.IO) = Unit
}
