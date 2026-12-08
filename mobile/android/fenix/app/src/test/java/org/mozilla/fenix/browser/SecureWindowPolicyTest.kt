/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class SecureWindowPolicyTest {

    @Test
    fun `app lock always keeps the window secure while private mode honors its screenshot preference`() {
        for (isPrivateTab in listOf(false, true)) {
            for (screenshotsAllowed in listOf(false, true)) {
                for (appLockRequiresSecureWindow in listOf(false, true)) {
                    assertEquals(
                        "private=$isPrivateTab screenshotsAllowed=$screenshotsAllowed " +
                            "appLock=$appLockRequiresSecureWindow",
                        appLockRequiresSecureWindow || (isPrivateTab && !screenshotsAllowed),
                        secureWindowRequiredForTab(
                            isPrivateTab = isPrivateTab,
                            screenshotsAllowed = screenshotsAllowed,
                            appLockRequiresSecureWindow = appLockRequiresSecureWindow,
                        ),
                    )
                }
            }
        }
    }
}
