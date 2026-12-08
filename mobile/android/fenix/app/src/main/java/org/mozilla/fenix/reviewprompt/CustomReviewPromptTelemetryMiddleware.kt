/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.reviewprompt

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store

/** Telemetry middleware disabled in Canover; passes all actions through unchanged. */
internal class CustomReviewPromptTelemetryMiddleware : Middleware<CustomReviewPromptState, CustomReviewPromptAction> {
    override fun invoke(
        store: Store<CustomReviewPromptState, CustomReviewPromptAction>,
        next: (CustomReviewPromptAction) -> Unit,
        action: CustomReviewPromptAction,
    ) {
        next(action)
    }
}
