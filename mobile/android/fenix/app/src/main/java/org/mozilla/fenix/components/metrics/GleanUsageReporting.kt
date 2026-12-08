/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components.metrics

/** Telemetry usage reporting is permanently disabled in Canover. */
class GleanUsageReporting : GleanUsageReportingApi {
    override fun setEnabled(enabled: Boolean) = Unit

    override fun setDuration(durationMillis: Long) = Unit

    override fun setUsageReason(usageReason: GleanUsageReportingApi.UsageReason) = Unit

    override fun submitPing() = Unit

    override fun requestDataDeletion() = Unit
}
