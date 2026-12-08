/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components.metrics

import android.content.Context
import mozilla.components.support.utils.RunWhenReadyQueue
import org.mozilla.fenix.ext.components

class GleanMetricsService(
    private val context: Context,
    private val runWhenReadyQueue: RunWhenReadyQueue = context.components.performance.visualCompletenessQueue,
) : MetricsService {
    override val type = MetricServiceType.Data

    override fun start() = Unit

    override fun stop() = Unit

    override fun track(event: Event) = Unit

    override fun shouldTrack(event: Event): Boolean = false
}
