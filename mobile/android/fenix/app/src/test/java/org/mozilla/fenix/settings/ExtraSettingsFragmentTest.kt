/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.DialogInterface
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.preference.ListPreference
import androidx.preference.SwitchPreferenceCompat
import io.mockk.every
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
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.getPreferenceKey
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlertDialog
import com.google.android.material.R as materialR

@RunWith(RobolectricTestRunner::class)
class ExtraSettingsFragmentTest {

    private lateinit var settings: Settings
    private lateinit var fragment: ExtraSettingsFragment

    @Before
    fun setUp() {
        settings = Settings(testContext)
        every { testContext.components.settings } returns settings
        settings.appLockTimeoutMinutes = 2

        val activity = Robolectric.buildActivity(AppCompatActivity::class.java)
            .create()
            .start()
            .resume()
            .get()
        activity.setTheme(materialR.style.Theme_Material3_DayNight_NoActionBar)

        fragment = ExtraSettingsFragment()
        activity.supportFragmentManager
            .beginTransaction()
            .add(fragment, "ExtraSettingsFragmentTest")
            .commitNow()
    }

    @After
    fun tearDown() {
        ShadowAlertDialog.reset()
        settings.preferences.edit { clear() }
    }

    @Test
    fun `GIVEN 2 minute timeout WHEN selecting 10 minutes and cancelling THEN timeout stays at 2 minutes`() {
        val pref = timeoutPreference()

        val result = pref.onPreferenceChangeListener!!.onPreferenceChange(pref, "10")
        shadowOf(fragment.requireActivity().mainLooper).idle()

        assertEquals(false, result)
        val dialog = ShadowAlertDialog.getLatestDialog() as? AlertDialog
        assertNotNull(dialog)
        assertEquals(2, settings.appLockTimeoutMinutes)
        assertEquals("2", pref.value)

        dialog!!.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        shadowOf(fragment.requireActivity().mainLooper).idle()

        assertEquals(2, settings.appLockTimeoutMinutes)
        assertEquals("2", pref.value)
    }

    @Test
    fun `GIVEN 2 minute timeout WHEN selecting 10 minutes and confirming THEN timeout updates to 10 minutes`() {
        val pref = timeoutPreference()

        pref.onPreferenceChangeListener!!.onPreferenceChange(pref, "10")
        shadowOf(fragment.requireActivity().mainLooper).idle()

        val dialog = ShadowAlertDialog.getLatestDialog() as AlertDialog
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(fragment.requireActivity().mainLooper).idle()

        assertEquals(10, settings.appLockTimeoutMinutes)
        assertEquals("10", pref.value)
    }

    @Test
    fun `GIVEN 2 minute timeout WHEN selecting 5 minutes THEN timeout updates immediately without confirmation dialog`() {
        ShadowAlertDialog.reset()
        val pref = timeoutPreference()

        val result = pref.onPreferenceChangeListener!!.onPreferenceChange(pref, "5")

        assertEquals(true, result)
        assertNull(ShadowAlertDialog.getLatestDialog())
        assertEquals(5, settings.appLockTimeoutMinutes)
        assertEquals("5", pref.value)
    }

    @Test
    fun `WHEN app lock is off THEN security questions switch is disabled and unchecked`() {
        val pref = securityQuestionsPreference()
        val editPref = editSecurityQuestionsPreference()
        assertFalse(pref.isEnabled)
        assertFalse(pref.isChecked)
        assertFalse(editPref.isVisible)
    }

    @Test
    fun `WHEN app lock and security questions are configured THEN switch reflects enabled state and turning off opens PIN verify overlay`() {
        val pinManager = AppPinManager(testContext, settings.preferences)
        pinManager.setPin("1234")
        pinManager.setSecurityQuestions(
            "What was your first school?",
            "Oakwood",
            "What was your first pet?",
            "Biscuit",
        )
        settings.appLockEnabled = true
        settings.appLockSecurityQuestionsEnabled = true

        fragment.onResume()
        val pref = securityQuestionsPreference()
        val editPref = editSecurityQuestionsPreference()
        assertTrue(pref.isEnabled)
        assertTrue(pref.isChecked)
        assertTrue(editPref.isVisible)
        assertEquals(
            fragment.getString(R.string.preferences_app_lock_edit_security_questions_summary_many, 2),
            editPref.summary.toString(),
        )

        val result = pref.onPreferenceChangeListener!!.onPreferenceChange(pref, false)
        assertEquals(false, result)
        assertNotNull(
            fragment.requireActivity().window.decorView
                .findViewById<android.view.View>(R.id.app_lock_forgot_pin_button),
        )
        assertTrue(settings.appLockSecurityQuestionsEnabled)
    }

    @Test
    fun `WHEN tapping Change security questions THEN PIN verification overlay opens first`() {
        val pinManager = AppPinManager(testContext, settings.preferences)
        pinManager.setPin("1234")
        pinManager.setSecurityQuestions(
            listOf(AppPinManager.SecurityQuestion("Only question?", "Oakwood")),
        )
        settings.appLockEnabled = true
        settings.appLockSecurityQuestionsEnabled = true

        fragment.onResume()
        val editPref = editSecurityQuestionsPreference()
        assertTrue(editPref.isVisible)
        assertEquals(
            fragment.getString(R.string.preferences_app_lock_edit_security_questions_summary_one),
            editPref.summary.toString(),
        )

        editPref.performClick()
        assertNotNull(
            fragment.requireActivity().window.decorView
                .findViewById<android.view.View>(R.id.app_lock_forgot_pin_button),
        )
    }

    @Test
    fun `WHEN tapping Back up browser data THEN explicit consent dialog shows with encryption option`() {
        val backupPref = fragment.findPreference<androidx.preference.Preference>(
            fragment.getPreferenceKey(R.string.pref_key_backup_export),
        )!!

        backupPref.performClick()
        shadowOf(fragment.requireActivity().mainLooper).idle()

        val dialog = ShadowAlertDialog.getLatestDialog() as? AlertDialog
        assertNotNull(dialog)
        assertTrue(dialog!!.isShowing)
        assertNotNull(dialog.getButton(DialogInterface.BUTTON_POSITIVE))
        assertEquals(
            fragment.getString(R.string.backup_export_choose_file),
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).text.toString(),
        )
    }

    @Test
    fun `WHEN tapping Restore from backup THEN explicit consent dialog shows before opening picker`() {
        ShadowAlertDialog.reset()
        val restorePref = fragment.findPreference<androidx.preference.Preference>(
            fragment.getPreferenceKey(R.string.pref_key_backup_restore),
        )!!

        restorePref.performClick()
        shadowOf(fragment.requireActivity().mainLooper).idle()

        val dialog = ShadowAlertDialog.getLatestDialog() as? AlertDialog
        assertNotNull(dialog)
        assertTrue(dialog!!.isShowing)
        assertEquals(
            fragment.getString(R.string.backup_restore_choose_file),
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).text.toString(),
        )
    }

    private fun timeoutPreference(): ListPreference =
        fragment.findPreference(fragment.getPreferenceKey(R.string.pref_key_app_lock_timeout))!!

    private fun securityQuestionsPreference(): SwitchPreferenceCompat =
        fragment.findPreference(
            fragment.getPreferenceKey(R.string.pref_key_app_lock_security_questions),
        )!!

    private fun editSecurityQuestionsPreference(): androidx.preference.Preference =
        fragment.findPreference(
            fragment.getPreferenceKey(R.string.pref_key_app_lock_edit_security_questions),
        )!!
}
