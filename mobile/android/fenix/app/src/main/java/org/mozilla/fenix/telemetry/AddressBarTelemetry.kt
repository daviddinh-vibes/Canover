/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.telemetry

import org.mozilla.fenix.components.lens.CameraMode

/** Address bar telemetry is disabled in Canover. */
@Suppress("UNUSED_PARAMETER")
internal fun recordAddressBarButtonTapped(item: String, sourceTabId: String?) = Unit

/** Lens button telemetry is disabled in Canover. */
@Suppress("UNUSED_PARAMETER")
internal fun recordLensButtonTapped(lensCameraLastMode: CameraMode, sourceTabId: String?) = Unit
