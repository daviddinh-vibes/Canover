/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.listentopage

import mozilla.components.feature.listentopage.ListenAction
import mozilla.components.feature.listentopage.ListenState
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store

/** Listen-to-page thermal telemetry is disabled in Canover. */
@Suppress("UnusedPrivateProperty")
class ListenThermalMiddleware(private val monitor: ThermalStatusMonitor) : Middleware<ListenState, ListenAction> {
    override fun invoke(
        store: Store<ListenState, ListenAction>,
        next: (ListenAction) -> Unit,
        action: ListenAction,
    ) {
        next(action)
    }
}
