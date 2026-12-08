/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("unused", "UNUSED_PARAMETER")

package mozilla.telemetry.glean.internal

enum class Lifetime {
    PING,
    APPLICATION,
    USER,
}

enum class TimeUnit {
    NANOSECOND,
    MICROSECOND,
    MILLISECOND,
    SECOND,
    MINUTE,
    HOUR,
    DAY,
}

sealed class MetricLabel

data class CommonMetricData(
    var category: String,
    var name: String,
    var sendInPings: List<String>,
    var lifetime: Lifetime,
    var disabled: Boolean,
    var label: MetricLabel? = null,
    var inSession: Boolean = false,
)

sealed class LabeledMetricData {
    data class Common(val cmd: CommonMetricData) : LabeledMetricData()
}
