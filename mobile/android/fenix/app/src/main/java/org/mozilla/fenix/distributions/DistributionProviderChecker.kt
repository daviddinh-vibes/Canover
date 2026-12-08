/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.distributions

import android.content.Context

/** A tool for trying to get a provider from a content resolver meant for adjust. */
interface DistributionProviderChecker {
    /** Looks for the provider value */
    suspend fun queryProvider(): String?
}

/**
 * Canover stub for [DistributionProviderChecker]: third-party referral content provider queries
 * (`com.attribution.REFERRAL_PROVIDER`) are disabled.
 */
@Suppress("UnusedPrivateProperty")
class DefaultDistributionProviderChecker(private val context: Context) : DistributionProviderChecker {
    override suspend fun queryProvider(): String? = null
}
