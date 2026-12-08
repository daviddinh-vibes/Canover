/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components

import android.content.Context
import mozilla.components.concept.fetch.Client
import mozilla.components.support.base.log.logger.Logger

/** Telemetry / Glean initialization is permanently disabled in Canover. */
fun initializeGlean(
    applicationContext: Context,
    logger: Logger,
    isTelemetryUploadEnabled: Boolean,
    client: Client,
) = Unit
