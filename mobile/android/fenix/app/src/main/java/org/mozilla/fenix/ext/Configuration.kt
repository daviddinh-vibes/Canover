/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.ext

import android.content.Context

/** Custom Glean server lookup removed with Glean in Canover. */
fun getCustomGleanServerUrlIfAvailable(context: Context): String? = null
