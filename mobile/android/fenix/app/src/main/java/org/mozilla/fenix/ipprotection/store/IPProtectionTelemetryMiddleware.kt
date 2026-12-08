/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ipprotection.store

import android.os.SystemClock
import mozilla.components.feature.ipprotection.store.IPProtectionAction
import mozilla.components.feature.ipprotection.store.state.IPProtectionState
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store

/** Telemetry middleware disabled in Canover; passes all actions through unchanged. */
@Suppress("UnusedPrivateProperty")
internal class IPProtectionTelemetryMiddleware(
    private val currentTimeInMillis: () -> Long = { SystemClock.elapsedRealtime() },
) : Middleware<IPProtectionState, IPProtectionAction> {
    override fun invoke(
        store: Store<IPProtectionState, IPProtectionAction>,
        next: (IPProtectionAction) -> Unit,
        action: IPProtectionAction,
    ) {
        next(action)
    }
}
