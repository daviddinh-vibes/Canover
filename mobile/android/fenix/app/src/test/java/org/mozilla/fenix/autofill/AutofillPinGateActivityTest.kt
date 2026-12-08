/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.autofill

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import io.mockk.every
import io.mockk.mockk
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.settings.biometric.AppLockSession
import org.mozilla.fenix.settings.biometric.PinKeypadView
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AutofillPinGateActivityTest {

    private lateinit var settings: Settings

    @Before
    fun setUp() {
        AppLockSession.shared.onDisabled()
        val prefs = testContext.getSharedPreferences("autofill_pin_gate_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        settings = mockk(relaxed = true)
        every { settings.preferences } returns prefs
        every { settings.appLockTimeoutMinutes } returns 2
        every { settings.allowScreenCaptureInSecureScreens } returns false
        every { settings.canoverReduceMotion } returns true
        every { testContext.components.settings } returns settings
    }

    @After
    fun tearDown() {
        AppLockSession.shared.onDisabled()
    }

    @Test
    fun `locked autofill gate blocks target launch until correct PIN is entered`() {
        every { settings.appLockEnabled } returns true
        AppPinManager(testContext).setPin("214421")

        val launchIntent = Intent(testContext, AutofillUnlockGateActivity::class.java)
            .putExtra("sample_extra", "kept")
        val controller = Robolectric.buildActivity(AutofillUnlockGateActivity::class.java, launchIntent).setup()
        val activity = controller.get()

        assertNull(shadowOf(activity).nextStartedActivity)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)

        val keypad = findFirst(activity.findViewById(android.R.id.content), PinKeypadView::class.java)
        assertNotNull(keypad)

        keypad!!.onPinCompleted?.invoke("214421")

        val forwarded = shadowOf(activity).nextStartedActivity
        assertNotNull(forwarded)
        assertEquals(AutofillUnlockActivity::class.java.name, forwarded.component?.className)
        assertEquals("kept", forwarded.getStringExtra("sample_extra"))
        assertFalse(AppLockSession.shared.isLocked)
    }

    @Test
    fun `dismissing locked autofill search gate cancels without launching search activity`() {
        every { settings.appLockEnabled } returns true
        AppPinManager(testContext).setPin("214421")

        val controller = Robolectric.buildActivity(AutofillSearchGateActivity::class.java).setup()
        val activity = controller.get()

        assertNull(shadowOf(activity).nextStartedActivity)
        activity.onBackPressedDispatcher.onBackPressed()

        assertNull(shadowOf(activity).nextStartedActivity)
        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    @Test
    fun `autofill confirm gate forwards immediately when app lock is disabled`() {
        every { settings.appLockEnabled } returns false

        val controller = Robolectric.buildActivity(AutofillConfirmGateActivity::class.java).setup()
        val activity = controller.get()

        val forwarded = shadowOf(activity).nextStartedActivity
        assertNotNull(forwarded)
        assertEquals(AutofillConfirmActivity::class.java.name, forwarded.component?.className)
    }

    private fun <T : View> findFirst(root: View?, type: Class<T>): T? {
        if (type.isInstance(root)) return type.cast(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findFirst(root.getChildAt(i), type)?.let { return it }
            }
        }
        return null
    }
}
