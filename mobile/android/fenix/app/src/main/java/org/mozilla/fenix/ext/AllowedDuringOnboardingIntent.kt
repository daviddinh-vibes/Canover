/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ext

import android.content.Intent
import org.mozilla.fenix.customtabs.EXTRA_IS_SANDBOX_CUSTOM_TAB

/**
 * Returns whether this intent is allowed to proceed during onboarding without onboarding being shown, namely a
 * sandboxed custom tab.
 */
fun Intent.isAllowedDuringOnboardingIntent(packageName: String): Boolean {
    return getBooleanExtra(EXTRA_IS_SANDBOX_CUSTOM_TAB, false)
}
