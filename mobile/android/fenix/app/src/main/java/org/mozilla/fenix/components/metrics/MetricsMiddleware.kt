/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.metrics

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.experiments.nimbus.NimbusEventStore
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.appstate.AppState

/** Metrics middleware is disabled in Canover; passes all actions through unchanged. */
@Suppress("UnusedPrivateProperty")
class MetricsMiddleware(
    private val metrics: MetricController,
    private val nimbusEventStore: NimbusEventStore,
) : Middleware<AppState, AppAction> {
    override fun invoke(
        store: Store<AppState, AppAction>,
        next: (AppAction) -> Unit,
        action: AppAction,
    ) {
        next(action)
    }
}
