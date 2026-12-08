/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home

internal fun calculateStardustParallaxOffset(
    currentOffsetPx: Float,
    consumedScrollDeltaPx: Float,
    overhangPx: Float,
    enabled: Boolean,
): Float =
    if (enabled) {
        (currentOffsetPx - consumedScrollDeltaPx * STARDUST_PARALLAX_FACTOR).coerceIn(0f, overhangPx)
    } else {
        0f
    }

private const val STARDUST_PARALLAX_FACTOR = 0.35f
