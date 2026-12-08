/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import android.content.Context
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppPinManagerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = PreferenceManager.getDefaultSharedPreferences(context)
    private val pinManager = AppPinManager(context, preferences)

    companion object {
        /** The stored-format version the manager writes; 2 = PBKDF2-HMAC-SHA256. */
        private const val CURRENT_KDF_VERSION = 2
        private const val LEGACY_KDF_VERSION = 1
    }

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
    }

    @Test
    fun `a fresh install has no pin`() {
        assertFalse(pinManager.hasPin())
        assertNull(pinManager.pinLength())
        assertFalse(pinManager.verifyPin("1234"))
    }

    @Test
    fun `setPin stores pin length in the atomic record and verifies the pin`() {
        preferences.edit().putInt("pref_key_app_lock_pin_length", 4).commit()

        pinManager.setPin("214421")

        assertTrue(pinManager.hasPin())
        org.junit.Assert.assertFalse(preferences.contains("pref_key_app_lock_pin_length"))
        assertEquals(6, pinManager.pinLength())
        assertTrue(pinManager.verifyPin("214421"))
        assertFalse(pinManager.verifyPin("214422"))
    }

    @Test
    fun `setPin writes an atomic record in the current hash format`() {
        pinManager.setPin("123456")

        val rawRecord = preferences.getString("pref_key_app_lock_pin_record", null)
        val record = JSONObject(rawRecord!!)
        assertEquals(CURRENT_KDF_VERSION, record.getInt("kdf"))
        assertEquals(6, record.getInt("length"))
        assertTrue(record.getString("salt").isNotEmpty())
        assertTrue(record.getString("hash").isNotEmpty())
        assertEquals(6, pinManager.pinLength())
        assertFalse(preferences.contains("pref_key_app_lock_pin_salt"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_hash"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_kdf"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_length"))
    }

    @Test
    fun `the same pin hashes differently under different salts`() {
        val saltA = ByteArray(16) { 1 }
        val saltB = ByteArray(16) { 2 }

        assertNotEquals(
            AppPinManager.computeHash("1234", saltA, CURRENT_KDF_VERSION),
            AppPinManager.computeHash("1234", saltB, CURRENT_KDF_VERSION),
        )
    }

    @Test
    fun `a legacy hash still verifies and is upgraded in place into an atomic record`() {
        val salt = ByteArray(16) { (it + 1).toByte() }
        val legacyHash = AppPinManager.computeHash("214421", salt, LEGACY_KDF_VERSION)
        preferences.edit()
            .putString("pref_key_app_lock_pin_salt", salt.toTestHex())
            .putString("pref_key_app_lock_pin_hash", legacyHash)
            .putInt("pref_key_app_lock_pin_length", 6)
            .apply()

        // The old format exposes the legacy length, accepts the right PIN, and migrates into the single record.
        assertEquals(6, pinManager.pinLength())
        assertTrue(pinManager.verifyPin("214421"))
        val rawRecord = preferences.getString("pref_key_app_lock_pin_record", null)
        val record = JSONObject(rawRecord!!)
        assertEquals(CURRENT_KDF_VERSION, record.getInt("kdf"))
        assertEquals(6, record.getInt("length"))
        assertEquals(6, pinManager.pinLength())
        assertNotEquals(legacyHash, record.getString("hash"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_salt"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_hash"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_length"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_kdf"))

        // After migration the stored record keeps verifying.
        assertTrue(pinManager.verifyPin("214421"))
        assertFalse(pinManager.verifyPin("111111"))
    }

    @Test
    fun `a legacy wrong pin does not migrate anything`() {
        val salt = ByteArray(16) { (it + 1).toByte() }
        preferences.edit()
            .putString("pref_key_app_lock_pin_salt", salt.toTestHex())
            .putString("pref_key_app_lock_pin_hash", AppPinManager.computeHash("214421", salt, LEGACY_KDF_VERSION))
            .putInt("pref_key_app_lock_pin_length", 6)
            .apply()

        assertFalse(pinManager.verifyPin("111111"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_record"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_kdf"))
    }

    @Test
    fun `a malformed stored salt or pin record fails verification without falling back`() {
        val salt = ByteArray(16) { (it + 1).toByte() }
        preferences.edit()
            .putString("pref_key_app_lock_pin_record", "{not-json")
            .putString("pref_key_app_lock_pin_salt", salt.toTestHex())
            .putString("pref_key_app_lock_pin_hash", AppPinManager.computeHash("1234", salt, CURRENT_KDF_VERSION))
            .putInt("pref_key_app_lock_pin_kdf", CURRENT_KDF_VERSION)
            .apply()

        assertFalse(pinManager.hasPin())
        assertFalse(pinManager.verifyPin("1234"))

        preferences.edit()
            .remove("pref_key_app_lock_pin_record")
            .putString("pref_key_app_lock_pin_salt", "not-hex-zz")
            .putString("pref_key_app_lock_pin_hash", "00")
            .putInt("pref_key_app_lock_pin_length", 4)
            .apply()

        assertFalse(pinManager.verifyPin("1234"))
    }

    @Test
    fun `an unsupported stored hash version fails closed`() {
        val salt = ByteArray(16) { (it + 1).toByte() }
        val legacyHash = AppPinManager.computeHash("214421", salt, LEGACY_KDF_VERSION)
        val unsupportedRecord = JSONObject()
            .put("kdf", 999)
            .put("salt", salt.toTestHex())
            .put("hash", legacyHash)
            .toString()
        preferences.edit()
            .putString("pref_key_app_lock_pin_record", unsupportedRecord)
            .commit()

        assertFalse(pinManager.verifyPin("214421"))
        assertEquals(unsupportedRecord, preferences.getString("pref_key_app_lock_pin_record", null))
    }

    @Test
    fun `clearPin removes every stored piece`() {
        pinManager.setPin("4321")
        pinManager.clearPin()

        assertFalse(pinManager.hasPin())
        assertNull(pinManager.pinLength())
        assertFalse(pinManager.verifyPin("4321"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_record"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_hash"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_salt"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_length"))
        assertFalse(preferences.contains("pref_key_app_lock_pin_kdf"))
    }

    @Test
    fun `setSecurityQuestions stores distinct custom questions and verifies normalized answers`() {
        pinManager.setSecurityQuestions(
            firstQuestion = "  What   school did you attend? ",
            firstAnswer = "  Oakwood   High ",
            secondQuestion = "Name of your first pet?",
            secondAnswer = "Sir Biscuit",
        )

        assertTrue(pinManager.hasSecurityQuestions())
        val configured = pinManager.configuredSecurityQuestions()
        assertEquals(listOf("What school did you attend?", "Name of your first pet?"), configured)

        assertTrue(pinManager.verifySecurityAnswers("OAKWOOD HIGH", "  sir    biscuit "))
        assertFalse(pinManager.verifySecurityAnswers("Oakwood High", "Wrong Pet"))
        assertFalse(pinManager.verifySecurityAnswers("Wrong School", "Sir Biscuit"))
    }

    @Test
    fun `setSecurityQuestions supports single question and up to max count`() {
        pinManager.setSecurityQuestions(
            listOf(AppPinManager.SecurityQuestion("Favorite planet?", "Neptune")),
        )
        assertEquals(listOf("Favorite planet?"), pinManager.configuredSecurityQuestions())
        assertTrue(pinManager.verifySecurityAnswers(listOf("neptune")))
        assertFalse(pinManager.verifySecurityAnswers(listOf("Neptune", "Extra")))
        assertFalse(pinManager.verifySecurityAnswers(emptyList()))

        val fiveQuestions = (1..AppPinManager.MAX_SECURITY_QUESTIONS).map { index ->
            AppPinManager.SecurityQuestion(
                prompt = "Question $index?",
                answer = "Answer $index",
            )
        }
        pinManager.setSecurityQuestions(fiveQuestions)
        assertEquals(
            (1..AppPinManager.MAX_SECURITY_QUESTIONS).map { "Question $it?" },
            pinManager.configuredSecurityQuestions(),
        )
        assertTrue(
            pinManager.verifySecurityAnswers(
                (1..AppPinManager.MAX_SECURITY_QUESTIONS).map { "answer $it" },
            ),
        )
        assertFalse(
            pinManager.verifySecurityAnswers(
                listOf("Answer 1", "Answer 2", "Answer 3", "Answer 4", "Wrong 5"),
            ),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `setSecurityQuestions rejects empty question list`() {
        pinManager.setSecurityQuestions(emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `setSecurityQuestions rejects more than max questions`() {
        val tooMany = (1..AppPinManager.MAX_SECURITY_QUESTIONS + 1).map { index ->
            AppPinManager.SecurityQuestion("Question $index?", "Answer $index")
        }
        pinManager.setSecurityQuestions(tooMany)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `setSecurityQuestions rejects blank questions`() {
        pinManager.setSecurityQuestions(
            firstQuestion = "   ",
            firstAnswer = "Oakwood",
            secondQuestion = "First pet?",
            secondAnswer = "Biscuit",
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `setSecurityQuestions rejects duplicate questions regardless of case and spacing`() {
        pinManager.setSecurityQuestions(
            firstQuestion = "Name of first pet?",
            firstAnswer = "Biscuit",
            secondQuestion = "  name  of   FIRST pet? ",
            secondAnswer = "Shadow",
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `setSecurityQuestions rejects answers shorter than minimum length`() {
        pinManager.setSecurityQuestions(
            firstQuestion = "First school?",
            firstAnswer = "  a b ",
            secondQuestion = "First pet?",
            secondAnswer = "x ",
        )
    }

    @Test
    fun `configuredSecurityQuestions falls back to legacy preset question IDs`() {
        val q1Salt = ByteArray(16) { 0x11 }
        val q2Salt = ByteArray(16) { 0x22 }
        val q1Hash = AppPinManager.computeHash("oakwood", q1Salt, CURRENT_KDF_VERSION)
        val q2Hash = AppPinManager.computeHash("kyoto", q2Salt, CURRENT_KDF_VERSION)
        preferences.edit()
            .putString("pref_key_app_lock_sq_q1_id", "first_school")
            .putString("pref_key_app_lock_sq_q1_salt", q1Salt.toTestHex())
            .putString("pref_key_app_lock_sq_q1_hash", q1Hash)
            .putString("pref_key_app_lock_sq_q2_id", "birth_city")
            .putString("pref_key_app_lock_sq_q2_salt", q2Salt.toTestHex())
            .putString("pref_key_app_lock_sq_q2_hash", q2Hash)
            .putInt("pref_key_app_lock_sq_kdf", CURRENT_KDF_VERSION)
            .commit()

        val configured = pinManager.configuredSecurityQuestions()
        assertEquals(
            listOf(
                context.getString(org.mozilla.fenix.R.string.app_lock_security_question_first_school),
                context.getString(org.mozilla.fenix.R.string.app_lock_security_question_birth_city),
            ),
            configured,
        )
        assertTrue(pinManager.verifySecurityAnswers("Oakwood", "Kyoto"))
    }

    @Test
    fun `clearPin also clears configured security questions`() {
        pinManager.setPin("1234")
        pinManager.setSecurityQuestions(
            firstQuestion = "First school?",
            firstAnswer = "Oakwood",
            secondQuestion = "Birth city?",
            secondAnswer = "Kyoto",
        )

        pinManager.clearPin()

        assertFalse(pinManager.hasPin())
        assertFalse(pinManager.hasSecurityQuestions())
        assertTrue(pinManager.configuredSecurityQuestions().isEmpty())
        assertFalse(pinManager.verifySecurityAnswers("Oakwood", "Kyoto"))
    }

    @Test
    fun `clearSecurityQuestions leaves the PIN intact`() {
        pinManager.setPin("1234")
        pinManager.setSecurityQuestions(
            firstQuestion = "First school?",
            firstAnswer = "Oakwood",
            secondQuestion = "Birth city?",
            secondAnswer = "Kyoto",
        )

        pinManager.clearSecurityQuestions()

        assertTrue(pinManager.hasPin())
        assertTrue(pinManager.verifyPin("1234"))
        assertFalse(pinManager.hasSecurityQuestions())
    }

    @Test
    fun `malformed or missing security question state fails closed`() {
        pinManager.setSecurityQuestions(
            firstQuestion = "First school?",
            firstAnswer = "Oakwood",
            secondQuestion = "Birth city?",
            secondAnswer = "Kyoto",
        )
        preferences.edit().putString("pref_key_app_lock_sq_records", "{broken-json").commit()

        assertFalse(pinManager.hasSecurityQuestions())
        assertFalse(pinManager.verifySecurityAnswers("Oakwood", "Kyoto"))
    }

    private fun ByteArray.toTestHex(): String = joinToString("") { "%02x".format(it) }
}
