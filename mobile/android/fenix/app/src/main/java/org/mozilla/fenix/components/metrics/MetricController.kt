/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components.metrics

import androidx.annotation.VisibleForTesting
import mozilla.components.support.base.log.logger.Logger
import org.mozilla.fenix.utils.Settings

interface MetricController {
    fun start(type: MetricServiceType)

    fun stop(type: MetricServiceType)

    fun track(event: Event)

    companion object {
        fun create(
            services: List<MetricsService>,
            isDataTelemetryEnabled: () -> Boolean,
            isMarketingDataTelemetryEnabled: () -> Boolean,
            isUsageTelemetryEnabled: () -> Boolean,
            settings: Settings,
        ): MetricController = DebugMetricController()
    }
}

@VisibleForTesting
internal class DebugMetricController(private val logger: Logger = Logger()) : MetricController {

    override fun start(type: MetricServiceType) = Unit

    override fun stop(type: MetricServiceType) = Unit

    override fun track(event: Event) = Unit
}
