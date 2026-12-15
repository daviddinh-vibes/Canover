/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import android.content.Context
import android.content.res.Configuration

/**
 * Canover Flex is a multi-pane workspace shell. On phones the docked
 * sidebar rail and side panel crowd out the page, so Flex uses a
 * phone-optimised layout instead (full-width page, always-visible
 * address bar, bottom bar, overlay panel, single pane).
 *
 * Thresholds match the project-wide large-screen breakpoint (600dp
 * smallest width), which also drives the existing split-pane collapse.
 */

/** Largest smallest-width (dp) that still counts as a phone form factor. */
const val FLEX_PHONE_MAX_WIDTH_DP = 599

/**
 * True on phone-sized devices. Based on the smallest screen width, so
 * rotating the device or resizing a window does not flip the layout.
 * A folding phone unfolded to tablet width counts as a tablet while
 * unfolded and as a phone while folded.
 */
fun Context.isPhoneFormFactor(): Boolean =
    resources.configuration.smallestScreenWidthDp in 1..FLEX_PHONE_MAX_WIDTH_DP

/** True when the current window width is phone-sized (used for one-shot routing checks). */
fun Context.isPhoneWindow(): Boolean =
    resources.configuration.screenWidthDp in 1..FLEX_PHONE_MAX_WIDTH_DP

/** True when [config] is phone-sized by the current window width. */
fun isPhoneConfig(config: Configuration): Boolean =
    config.screenWidthDp in 1..FLEX_PHONE_MAX_WIDTH_DP
