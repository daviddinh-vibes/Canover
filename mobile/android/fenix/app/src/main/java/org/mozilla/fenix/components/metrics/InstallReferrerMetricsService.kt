/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.metrics

import android.content.Context
import mozilla.components.support.base.log.logger.Logger
import org.mozilla.fenix.utils.Settings

/**
 * Canover stub for [InstallReferrerMetricsService]: Google Play Install Referrer attribution
 * via [InstallReferrerWorker] is disabled.
 */
@Suppress("UnusedPrivateProperty")
class InstallReferrerMetricsService(
    private val context: Context,
    private val settings: Settings,
) : MetricsService {
    private val logger = Logger("InstallReferrerMetricsService")
    override val type = MetricServiceType.Data

    override fun start() {
        logger.debug("Install referrer attribution disabled in Canover")
    }

    override fun stop() = Unit

    override fun track(event: Event) = Unit

    override fun shouldTrack(event: Event): Boolean = false

    companion object {
        internal const val MAX_RETRIES = 3
    }
}
