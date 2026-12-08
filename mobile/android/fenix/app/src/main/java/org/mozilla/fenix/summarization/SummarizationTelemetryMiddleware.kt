/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.summarization

import java.util.UUID
import mozilla.components.feature.summarize.SummarizationAction
import mozilla.components.feature.summarize.SummarizationState
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store

/** The type of network connection available on the device. */
enum class ConnectionType {
    WIFI,
    CELLULAR,
    OTHER,
    NONE,
}

/** Summarization Glean telemetry is disabled in Canover. */
@Suppress("UnusedPrivateProperty", "UNUSED_PARAMETER")
class SummarizationTelemetryMiddleware(
    private val connectionType: ConnectionType,
    sessionId: String = UUID.randomUUID().toString(),
    private val currentTimeMillis: () -> Long = { System.currentTimeMillis() },
) : Middleware<SummarizationState, SummarizationAction> {
    override fun invoke(
        store: Store<SummarizationState, SummarizationAction>,
        next: (SummarizationAction) -> Unit,
        action: SummarizationAction,
    ) {
        next(action)
    }
}
