/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.state

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.library.history.HistoryFragmentAction
import org.mozilla.fenix.library.history.HistoryFragmentState

/** Telemetry middleware disabled in Canover; passes all actions through unchanged. */
@Suppress("UnusedPrivateProperty")
class HistoryTelemetryMiddleware(private val isInPrivateMode: Boolean) : Middleware<HistoryFragmentState, HistoryFragmentAction> {
    override fun invoke(
        store: Store<HistoryFragmentState, HistoryFragmentAction>,
        next: (HistoryFragmentAction) -> Unit,
        action: HistoryFragmentAction,
    ) {
        next(action)
    }
}
