/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabgroups.strip.redux

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store

/** Telemetry middleware disabled in Canover; passes all actions through unchanged. */
@Suppress("UnusedPrivateProperty")
class TabGroupsStripTelemetryMiddleware(private val isHomepageAsNewTabEnabled: () -> Boolean) : Middleware<TabGroupsStripState, TabGroupsStripAction> {
    override fun invoke(
        store: Store<TabGroupsStripState, TabGroupsStripAction>,
        next: (TabGroupsStripAction) -> Unit,
        action: TabGroupsStripAction,
    ) {
        next(action)
    }
}
