/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.app.Application
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.core.view.ViewCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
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
import org.mozilla.fenix.theme.FenixBaseTheme
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class AppLockControllerTest {

    private lateinit var settings: Settings
    private lateinit var activity: FragmentActivity
    private lateinit var activityController: ActivityController<FragmentActivity>
    private lateinit var session: AppLockSession
    private var elapsed = 10_000L
    private var wall = 1_000_000L
    private var releasedCalls = 0
    private var controller: AppLockController? = null

    @Before
    fun setUp() {
        elapsed = 10_000L
        wall = 1_000_000L
        releasedCalls = 0
        session = AppLockSession(elapsedNow = { elapsed }, wallNow = { wall })

        val prefs = testContext.getSharedPreferences("app_lock_controller_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        settings = mockk(relaxed = true)
        every { settings.preferences } returns prefs
        every { settings.appLockEnabled } returns true
        every { settings.appLockTimeoutMinutes } returns 2
        every { settings.allowScreenCaptureInSecureScreens } returns false
        every { settings.canoverReduceMotion } returns true
        every { settings.baseTheme } returns FenixBaseTheme.AQUA
        every { testContext.components.settings } returns settings

        activityController = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        activity = activityController.get()
        AppPinManager(activity, prefs).setPin("214421")
    }

    @After
    fun tearDown() {
        controller?.onActivityDestroyed()
        controller = null
    }

    private fun createController(): AppLockController =
        AppLockController(
            activity = activity,
            session = session,
            onSecureFlagReleased = {
                releasedCalls++
                if (!controller!!.secureFlagRequired) {
                    activity.window.clearFlags(FLAG_SECURE)
                }
            },
        ).also { controller = it }

    private fun contentRoot(): ViewGroup = activity.findViewById(android.R.id.content)

    private fun findKeypad(root: ViewGroup = contentRoot()): PinKeypadView? {
        fun walk(group: ViewGroup): PinKeypadView? {
            for (i in 0 until group.childCount) {
                val child = group.getChildAt(i)
                if (child is PinKeypadView) return child
                if (child is ViewGroup) walk(child)?.let { return it }
            }
            return null
        }
        return walk(root)
    }

    @Test
    fun `fresh launch shows lock overlay with FLAG_SECURE matching PIN digit count and no confirm key`() {
        val baseCount = contentRoot().childCount
        val lock = createController()

        lock.onActivityStarted()
        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)
        assertNull(findKeypad())

        lock.onActivityResumed()

        assertTrue(session.isLocked)
        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)
        assertEquals(baseCount + 1, contentRoot().childCount)
        val accessibilityRoot = contentRoot().getChildAt(baseCount)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, accessibilityRoot.importantForAccessibility)
        assertTrue(accessibilityRoot.isFocusable)
        assertEquals(
            activity.getString(org.mozilla.fenix.R.string.app_lock_prompt_title),
            ViewCompat.getAccessibilityPaneTitle(accessibilityRoot)?.toString(),
        )
        val keypad = findKeypad()
        assertNotNull(keypad)
        assertFalse(keypad!!.showConfirmKey)
        assertEquals(6, keypad.submitLength)
        assertEquals(6, keypad.displayDotCount)
    }

    @Test
    fun `capture override keeps PIN overlay while suppressing FLAG_SECURE`() {
        every { settings.allowScreenCaptureInSecureScreens } returns true
        val lock = createController()

        lock.onActivityStarted()
        lock.onActivityResumed()

        assertTrue(session.isLocked)
        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE == 0)
        val overlayRoot = contentRoot().getChildAt(contentRoot().childCount - 1)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, overlayRoot.importantForAccessibility)
        assertNotNull(findKeypad())
    }

    @Test
    fun `4-digit PIN displays 4 dots and auto-submits on the 4th digit without pressing confirm`() {
        val prefs = settings.preferences
        AppPinManager(activity, prefs).setPin("1357")
        val lock = createController()

        lock.onActivityStarted()
        lock.onActivityResumed()

        val keypad = findKeypad()!!
        assertFalse(keypad.showConfirmKey)
        assertEquals(4, keypad.submitLength)
        assertEquals(4, keypad.displayDotCount)

        assertTrue(keypad.performAccessibilityAction(org.mozilla.fenix.R.id.pin_key_action_digit_1, null))
        assertTrue(keypad.performAccessibilityAction(org.mozilla.fenix.R.id.pin_key_action_digit_3, null))
        assertTrue(keypad.performAccessibilityAction(org.mozilla.fenix.R.id.pin_key_action_digit_5, null))
        assertTrue(session.isLocked)

        assertTrue(keypad.performAccessibilityAction(org.mozilla.fenix.R.id.pin_key_action_digit_7, null))
        assertFalse(session.isLocked)
        assertNull(findKeypad())
    }

    @Test
    fun `unlocking removes overlay clears FLAG_SECURE and stays unlocked within grace timeout`() {
        val baseCount = contentRoot().childCount
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()

        findKeypad()!!.onPinCompleted?.invoke("214421")

        assertFalse(session.isLocked)
        assertFalse(lock.secureFlagRequired)
        assertEquals(baseCount, contentRoot().childCount)
        assertNull(findKeypad())
        assertTrue(activity.window.attributes.flags and FLAG_SECURE == 0)
        assertEquals(1, releasedCalls)

        lock.onActivityPaused()
        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)
        lock.onActivityStopped()

        elapsed += 60_000L
        lock.onActivityStarted()
        lock.onActivityResumed()

        assertFalse(session.isLocked)
        assertFalse(lock.secureFlagRequired)
        assertEquals(baseCount, contentRoot().childCount)
        assertNull(findKeypad())
        assertEquals(2, releasedCalls)
    }

    @Test
    fun `resume removes stale overlay after another activity unlocks shared session`() {
        val baseCount = contentRoot().childCount
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        assertNotNull(findKeypad())

        // Models a successful PIN challenge completed in a different activity/controller.
        session.onUnlocked()
        lock.onActivityResumed()

        assertFalse(session.isLocked)
        assertFalse(lock.secureFlagRequired)
        assertNull(findKeypad())
        assertEquals(baseCount, contentRoot().childCount)
    }

    @Test
    fun `returning at or past timeout locks again and shows overlay`() {
        val baseCount = contentRoot().childCount
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        findKeypad()!!.onPinCompleted?.invoke("214421")

        lock.onActivityPaused()
        lock.onActivityStopped()
        elapsed += 120_000L

        lock.onActivityStarted()
        lock.onActivityResumed()

        assertTrue(session.isLocked)
        assertTrue(lock.secureFlagRequired)
        assertEquals(baseCount + 1, contentRoot().childCount)
        assertNotNull(findKeypad())
    }

    @Test
    fun `screen off receiver backgrounds session and screen on re-evaluates timeout`() {
        val baseCount = contentRoot().childCount
        val app = ApplicationProvider.getApplicationContext<Application>()
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        findKeypad()!!.onPinCompleted?.invoke("214421")

        val receiversAfterInit = shadowOf(app).registeredReceivers
        assertTrue(
            receiversAfterInit.any { it.intentFilter.hasAction(Intent.ACTION_SCREEN_OFF) },
        )
        assertTrue(
            receiversAfterInit.any { it.intentFilter.hasAction(Intent.ACTION_USER_PRESENT) },
        )

        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()

        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)

        elapsed += 120_000L
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()

        assertTrue(session.isLocked)
        assertEquals(baseCount + 1, contentRoot().childCount)
        assertNotNull(findKeypad())

        lock.onActivityDestroyed()
        assertEquals(baseCount, contentRoot().childCount)
        assertNull(findKeypad())
        assertFalse(
            shadowOf(app).registeredReceivers.any { it.intentFilter.hasAction(Intent.ACTION_SCREEN_OFF) },
        )
        assertFalse(
            shadowOf(app).registeredReceivers.any { it.intentFilter.hasAction(Intent.ACTION_USER_PRESENT) },
        )
    }

    @Test
    fun `screen wake within grace releases secure flag after user present without activity resume`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        findKeypad()!!.onPinCompleted?.invoke("214421")

        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()
        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)

        elapsed += 30_000L
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()
        assertFalse(session.isLocked)
        assertTrue(lock.secureFlagRequired)

        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()

        assertFalse(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE == 0)
    }

    @Test
    fun `user present keeps secure flag while the activity is stopped`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        findKeypad()!!.onPinCompleted?.invoke("214421")
        lock.onActivityPaused()
        activityController.pause()
        lock.onActivityStopped()
        activityController.stop()

        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()
        elapsed += 30_000L
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON).setPackage(app.packageName))
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()

        assertFalse(session.isLocked)
        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)

        activityController.start().resume()
        lock.onActivityResumed()
        assertFalse(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE == 0)
    }

    @Test
    fun `user present posted resume does not clear secure flag after activity pauses`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        findKeypad()!!.onPinCompleted?.invoke("214421")

        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()
        elapsed += 30_000L
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()

        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT).setPackage(app.packageName))
        lock.onActivityPaused()
        activityController.pause()
        ShadowLooper.idleMainLooper()

        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)
    }

    @Test
    fun `failed overlay attachment is retried when the activity content returns`() {
        val content = contentRoot()
        val originalId = content.id
        val originalChildCount = content.childCount
        val lock = createController()

        content.id = View.NO_ID
        lock.onActivityStarted()
        lock.onActivityResumed()

        assertTrue(lock.secureFlagRequired)
        assertEquals(originalChildCount, content.childCount)
        assertNull(findKeypad(content))

        content.id = originalId
        lock.onActivityResumed()

        assertTrue(lock.secureFlagRequired)
        assertEquals(originalChildCount + 1, content.childCount)
        assertNotNull(findKeypad())
    }

    @Test
    fun `detached PIN overlay is recreated when the locked activity resumes`() {
        val content = contentRoot()
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()

        assertTrue(session.isLocked)
        assertTrue(lock.secureFlagRequired)
        assertNotNull(findKeypad())
        content.removeViewAt(content.childCount - 1)
        assertNull(findKeypad())

        lock.onActivityResumed()

        assertTrue(session.isLocked)
        assertTrue(lock.secureFlagRequired)
        assertTrue(activity.window.attributes.flags and FLAG_SECURE != 0)
        assertNotNull(findKeypad())
    }

    @Test
    fun `hidden PIN overlay is recreated when the locked activity resumes`() {
        val content = contentRoot()
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        val oldRoot = content.getChildAt(content.childCount - 1)
        oldRoot.visibility = View.GONE

        lock.onActivityResumed()

        val newRoot = content.getChildAt(content.childCount - 1)
        assertTrue(session.isLocked)
        assertTrue(lock.secureFlagRequired)
        assertTrue(newRoot !== oldRoot)
        assertEquals(View.VISIBLE, newRoot.visibility)
        assertNotNull(findKeypad())
    }

    @Test
    fun `PIN verification overlay reports dismissal when content is unavailable`() {
        val content = contentRoot()
        val originalId = content.id
        var dismissed = false
        content.id = View.NO_ID

        PinVerifyOverlay(
            activity = activity,
            titleText = "Verify PIN",
            onVerified = {},
            onDismissed = { dismissed = true },
        ).show()

        assertTrue(dismissed)
        assertNull(findKeypad(content))
        content.id = originalId
    }

    @Test
    fun `disabling lock removes active overlay and releases secure flag`() {
        val baseCount = contentRoot().childCount
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        assertEquals(baseCount + 1, contentRoot().childCount)
        assertNotNull(findKeypad())

        every { settings.appLockEnabled } returns false
        lock.onActivityResumed()

        assertFalse(lock.secureFlagRequired)
        assertEquals(baseCount, contentRoot().childCount)
        assertNull(findKeypad())
        assertTrue(releasedCalls >= 1)
    }

    @Test
    fun `previously open menu DialogFragment is dismissed when PIN prompt appears and cannot reopen over it`() {
        val lock = createController()
        lock.onActivityStarted()
        lock.onActivityResumed()
        findKeypad()!!.onPinCompleted?.invoke("214421")

        // Open a DialogFragment (representing the menu bottom sheet) while unlocked.
        val menuDialog = TestMenuDialogFragment()
        menuDialog.showNow(activity.supportFragmentManager, "menuDialog")
        assertTrue(menuDialog.isAdded)
        assertNotNull(activity.supportFragmentManager.findFragmentByTag("menuDialog"))

        // Lock after timeout: the open DialogFragment must be dismissed so it cannot cover the PIN prompt.
        lock.onActivityPaused()
        lock.onActivityStopped()
        elapsed += 120_000L
        lock.onActivityStarted()
        lock.onActivityResumed()
        ShadowLooper.idleMainLooper()

        assertTrue(session.isLocked)
        assertNotNull(findKeypad())
        assertNull(activity.supportFragmentManager.findFragmentByTag("menuDialog"))

        // Attempting to open another DialogFragment while locked is immediately dismissed by the guard.
        val lateDialog = TestMenuDialogFragment()
        lateDialog.showNow(activity.supportFragmentManager, "lateDialog")
        ShadowLooper.idleMainLooper()
        assertNull(activity.supportFragmentManager.findFragmentByTag("lateDialog"))
    }

    class TestMenuDialogFragment : DialogFragment()
}
