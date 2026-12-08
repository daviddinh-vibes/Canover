/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu.middleware

import mozilla.components.lib.state.Action
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.State
import mozilla.components.lib.state.Store
import org.mozilla.fenix.components.menu.MenuAccessPoint

/** Telemetry middleware disabled in Canover; passes all actions through unchanged. */
@Suppress("UnusedPrivateProperty")
class MenuTelemetryMiddleware<S : State, A : Action>(private val accessPoint: MenuAccessPoint) : Middleware<S, A> {
    override fun invoke(
        store: Store<S, A>,
        next: (A) -> Unit,
        action: A,
    ) {
        next(action)
    }
}
