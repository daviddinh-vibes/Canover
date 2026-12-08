/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.metrics

/**
 * Records Adjust conversion events. Disabled in Canover.
 */
interface ConversionEventRecorder {

    /** Records conversion event. */
    fun recordConversionEvent(eventNumber: Int)
}

/**
 * No-op [ConversionEventRecorder] implementation for Canover (Glean/Adjust disabled).
 */
class GleanConversionEventRecorder : ConversionEventRecorder {

    override fun recordConversionEvent(eventNumber: Int) = Unit
}
