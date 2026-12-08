/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components.metrics

import android.content.Context
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import java.util.UUID

class GleanUsageReportingMetricsService(
    private val lifecycleOwner: LifecycleOwner = ProcessLifecycleOwner.get(),
    private val gleanUsageReportingLifecycleObserver: LifecycleEventObserver = GleanUsageReportingLifecycleObserver(),
    private val gleanUsageReporting: GleanUsageReportingApi = GleanUsageReporting(),
    private val gleanProfileId: GleanProfileId = UsageProfileId(),
    private val gleanProfileIdStore: GleanProfileIdStore,
) : MetricsService {
    override val type: MetricServiceType = MetricServiceType.UsageReporting

    override fun start() = Unit

    override fun stop() = Unit

    override fun track(event: Event) = Unit

    override fun shouldTrack(event: Event): Boolean = false
}

interface GleanProfileId {
    fun generateAndSet(): UUID

    fun set(profileId: UUID)

    fun unset()
}

class UsageProfileId : GleanProfileId {
    override fun generateAndSet(): UUID = UUID(0L, 0L)

    override fun set(profileId: UUID) = Unit

    override fun unset() = Unit
}

interface GleanProfileIdStore {
    var profileId: String?

    fun clear()
}

class GleanProfileIdPreferenceStore(context: Context) : GleanProfileIdStore {
    override var profileId: String? = null

    override fun clear() = Unit
}
