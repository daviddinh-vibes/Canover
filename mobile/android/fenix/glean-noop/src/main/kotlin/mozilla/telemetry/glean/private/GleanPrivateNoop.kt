/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("unused", "UNUSED_PARAMETER")

package mozilla.telemetry.glean.private

import java.util.Date
import java.util.UUID
import mozilla.telemetry.glean.internal.CommonMetricData
import mozilla.telemetry.glean.internal.LabeledMetricData
import mozilla.telemetry.glean.internal.TimeUnit

interface EventExtras {
    fun toExtraRecord(): Map<String, String>
}

class NoExtras : EventExtras {
    override fun toExtraRecord(): Map<String, String> = emptyMap()
}

interface ReasonCode {
    fun code(): Int
}

enum class NoReasonCodes(val value: Int) : ReasonCode {
    ;

    override fun code(): Int = value
}

class CounterMetricType(private val meta: CommonMetricData) {
    fun add(amount: Int = 1) = Unit
}

class DatetimeMetricType(
    private val meta: CommonMetricData,
    private val timeUnit: TimeUnit = TimeUnit.MILLISECOND,
) {
    fun set(value: Date = Date()) = Unit
}

class EventMetricType<ExtraObject : EventExtras>(
    private val meta: CommonMetricData,
    private val allowedExtraKeys: List<String>,
) {
    fun record(extra: ExtraObject? = null) = Unit
}

class LabeledMetricType<T>(
    private val meta: LabeledMetricData,
    private val subMetric: T,
    private val labels: Set<String>? = null,
) {
    operator fun get(label: String): T = subMetric

    operator fun get(item: Int): T = subMetric
}

class PingType<ReasonCodesEnum>(
    name: String,
    includeClientId: Boolean,
    sendIfEmpty: Boolean,
    useOhttp: Boolean,
    preciseTimestamps: Boolean,
    includeInfoSections: Boolean,
    val schedulesPings: List<String>,
    val reasonCodes: List<String>,
    followsCollectionEnabled: Boolean,
    val uploaderCapabilities: List<String>,
) where ReasonCodesEnum : Enum<ReasonCodesEnum>, ReasonCodesEnum : ReasonCode {
    fun submit(reason: ReasonCodesEnum? = null) = Unit

    fun submit() = Unit

    fun setEnabled(enabled: Boolean) = Unit
}

class StringListMetricType(private val meta: CommonMetricData) {
    fun set(value: List<String>) = Unit

    fun add(value: String) = Unit
}

class StringMetricType(private val meta: CommonMetricData) {
    fun set(value: String) = Unit
}

class TimingDistributionMetricType(
    private val meta: CommonMetricData,
    private val timeUnit: TimeUnit,
) {
    fun accumulateSingleSample(sample: Long) = Unit

    fun accumulateSamples(samples: List<Long>) = Unit

    fun <U> measure(funcToMeasure: () -> U): U = funcToMeasure()
}

class UuidMetricType(private val meta: CommonMetricData) {
    fun set(value: UUID) = Unit

    fun generateAndSet(): UUID = UUID(0L, 0L)
}
