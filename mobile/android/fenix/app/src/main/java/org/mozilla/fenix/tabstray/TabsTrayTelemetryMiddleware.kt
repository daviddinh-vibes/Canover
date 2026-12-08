/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.experiments.nimbus.NimbusEventStore
import org.mozilla.fenix.tabstray.redux.action.TabsTrayAction
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState

/** TabsTray Glean telemetry middleware is disabled in Canover. */
@Suppress("UnusedPrivateProperty")
class TabsTrayTelemetryMiddleware(private val nimbusEventStore: NimbusEventStore) :
    Middleware<TabsTrayState, TabsTrayAction> {
    override fun invoke(
        store: Store<TabsTrayState, TabsTrayAction>,
        next: (TabsTrayAction) -> Unit,
        action: TabsTrayAction,
    ) {
        next(action)
    }

    /**
     * Enum representing the type of tabs tray item.
     *
     * @property telemetryId The telemetry identifier.
     */
    enum class TabItemType(val telemetryId: String) {
        TAB("tab"),
        TAB_GROUP("tab_group"),
        UNKNOWN("unknown"),
    }
}
