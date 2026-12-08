/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components

import mozilla.components.support.base.log.logger.Logger

/** Telemetry metric services are permanently disabled in Canover. */
fun startMetricsIfEnabled(
    logger: Logger,
    analytics: Analytics,
    isTelemetryEnabled: Boolean,
    isMarketingTelemetryEnabled: Boolean,
    isDailyUsagePingEnabled: Boolean,
) = Unit
