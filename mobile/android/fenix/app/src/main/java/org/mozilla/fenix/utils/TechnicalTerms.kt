/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import android.content.Context

/**
 * Returns the friendly label from [normalRes], or — while the "Use technical terms" toggle in
 * Hidden settings is on — the internal [codename] (the feature's pref-key identifier with the
 * leading "pref_key_" stripped) instead.
 */
fun Settings.technicalLabel(context: Context, normalRes: Int, codename: String): String =
    if (useTechnicalTerms) {
        codename
    } else {
        context.getString(normalRes)
    }
