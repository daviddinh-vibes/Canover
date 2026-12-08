/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.metrics

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import mozilla.components.feature.addons.AddonsProvider
import org.mozilla.fenix.utils.Settings

/**
 * Stubbed RTAMO attribution handler for Canover: install referrer attribution is disabled.
 */
@Suppress("UnusedPrivateProperty", "UNUSED_PARAMETER")
class RtamoAttributionHandler(
    private val context: Context,
    private val settings: Settings,
    private val addonsProvider: AddonsProvider,
    private val scope: CoroutineScope,
) {
    /** Disabled in Canover. */
    fun handleReferrer(installReferrerResponse: String?) = Unit
}
