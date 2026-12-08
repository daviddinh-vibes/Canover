/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.toolbar

import mozilla.components.compose.browser.toolbar.store.BrowserToolbarAction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarState
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.utils.Settings

/** Telemetry middleware disabled in Canover; passes all actions through unchanged. */
@Suppress("UnusedPrivateProperty")
class BrowserToolbarTelemetryMiddleware(
    private val appStore: AppStore,
    private val settings: Settings,
) : Middleware<BrowserToolbarState, BrowserToolbarAction> {
    override fun invoke(
        store: Store<BrowserToolbarState, BrowserToolbarAction>,
        next: (BrowserToolbarAction) -> Unit,
        action: BrowserToolbarAction,
    ) {
        next(action)
    }
}
