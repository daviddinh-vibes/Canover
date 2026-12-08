/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ext

import android.content.ComponentName
import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.components.metrics.MozillaProductDetector
import org.mozilla.fenix.customtabs.EXTRA_IS_SANDBOX_CUSTOM_TAB
import org.robolectric.RobolectricTestRunner

private val FIREFOX_PACKAGE_NAME = MozillaProductDetector.MozillaProducts.FIREFOX.productName

@RunWith(RobolectricTestRunner::class)
class AllowedDuringOnboardingIntentTest {

    @Test
    fun `WHEN the sandbox custom tab extra is true THEN it is allowed during onboarding`() {
        val intent = Intent().putExtra(EXTRA_IS_SANDBOX_CUSTOM_TAB, true)

        assertTrue(intent.isAllowedDuringOnboardingIntent(packageName = "unused"))
    }

    @Test
    fun `WHEN the sandbox custom tab extra is false THEN it is not allowed during onboarding`() {
        val intent = Intent().putExtra(EXTRA_IS_SANDBOX_CUSTOM_TAB, false)

        assertFalse(intent.isAllowedDuringOnboardingIntent(packageName = "unused"))
    }

    @Test
    fun `WHEN the intent has no extras or component THEN it is not allowed during onboarding`() {
        assertFalse(Intent().isAllowedDuringOnboardingIntent(packageName = "unused"))
    }

    @Test
    fun `WHEN the component is set and sandbox extra is absent THEN it is not allowed during onboarding`() {
        val intent =
            Intent().apply {
                component = ComponentName(FIREFOX_PACKAGE_NAME, "wrong class")
            }

        assertFalse(intent.isAllowedDuringOnboardingIntent(packageName = FIREFOX_PACKAGE_NAME))
    }

    @Test
    fun `WHEN the sandbox custom tab extra is true THEN it is still allowed during onboarding regardless of component`() {
        val intent =
            Intent().apply {
                putExtra(EXTRA_IS_SANDBOX_CUSTOM_TAB, true)
                component = ComponentName(FIREFOX_PACKAGE_NAME, "wrong class")
            }

        assertTrue(intent.isAllowedDuringOnboardingIntent(packageName = "unused"))
    }
}
