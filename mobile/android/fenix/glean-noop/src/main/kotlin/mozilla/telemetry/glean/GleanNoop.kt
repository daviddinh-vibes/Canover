/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("unused", "UNUSED_PARAMETER", "TooManyFunctions")

package mozilla.telemetry.glean

/**
 * Minimal runtime-only no-op stub matching the binary ABI referenced by prebuilt Mozilla
 * `org.mozilla.appservices.nightly` AARs after removing `org.mozilla.telemetry:glean`.
 * Performs no disk I/O, no IPC, and no network uploads.
 */
open class GleanInternalAPI {
    fun registerPings(pings: Any) = Unit

    @JvmOverloads
    fun setExperimentActive(
        experimentId: String,
        branch: String,
        extra: Map<String, String>? = null,
    ) = Unit

    fun setExperimentInactive(experimentId: String) = Unit
}

object Glean : GleanInternalAPI()
