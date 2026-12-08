/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components

/**
 * Stores and verifies the App lock PIN and optional forgotten-PIN security questions. Neither the
 * PIN nor the security-question answers are stored: only salted hashes of them.
 *
 * PINs are between [MIN_PIN_LENGTH] and [MAX_PIN_LENGTH] digits. The PIN length is stored
 * alongside the salted hash in the atomic record so unlock prompts display the exact number of
 * digit dots and auto-submit as soon as the final digit is entered.
 *
 * Hashes are versioned through [PIN_KDF_KEY] so the stored format can be strengthened over time:
 * the current format is PBKDF2-HMAC-SHA256; a legacy single-round salted SHA-256 hash (versions
 * before 2026-11-12) is still verified, and is silently upgraded to the current format the first
 * time its PIN is entered correctly.
 *
 * PBKDF2's work factor is a deliberate trade-off: 30,000 iterations makes an offline brute force
 * of an extracted hash noticeably expensive while adding only a fraction of a second to each
 * unlock on old hardware. On-device guessing is bounded separately by the wrong-PIN rate limiter.
 */
class AppPinManager(
    private val context: Context,
    private val preferences: SharedPreferences = context.components.settings.preferences,
) {

    /**
     * Legacy preset prompts retained only for reading previously saved security-question IDs.
     */
    private enum class LegacySecurityQuestion(
        val id: String,
        @param:StringRes val labelRes: Int,
    ) {
        FIRST_SCHOOL("first_school", R.string.app_lock_security_question_first_school),
        CHILDHOOD_FRIEND("childhood_friend", R.string.app_lock_security_question_childhood_friend),
        FIRST_PET("first_pet", R.string.app_lock_security_question_first_pet),
        CHILDHOOD_STREET("childhood_street", R.string.app_lock_security_question_childhood_street),
        FAVORITE_BOOK("favorite_book", R.string.app_lock_security_question_favorite_book),
        BIRTH_CITY("birth_city", R.string.app_lock_security_question_birth_city),
        FAVORITE_TEACHER("favorite_teacher", R.string.app_lock_security_question_favorite_teacher),
        ;

        companion object {
            fun fromId(id: String?): LegacySecurityQuestion? = entries.firstOrNull { it.id == id }
        }
    }

    /** Pair of security question prompt and plaintext answer passed to [setSecurityQuestions]. */
    data class SecurityQuestion(
        val prompt: String,
        val answer: String,
    )

    private data class StoredSecurityQuestion(
        val prompt: String,
        val saltHex: String,
        val hashHex: String,
        val kdfVersion: Int,
    )

    private data class SaltedPbkdf2Hash(
        val saltHex: String,
        val hashHex: String,
    )

    private data class StoredPinRecord(
        val saltHex: String,
        val hashHex: String,
        val kdfVersion: Int,
        val pinLength: Int?,
        val fromLegacyKeys: Boolean,
    )

    /** Whether the user has set up a PIN yet. */
    fun hasPin(): Boolean = readPinRecord() != null

    /** Generates a new salt and stores the hash and length of the given PIN atomically in a single record. */
    fun setPin(pin: String) {
        val hashed = createSaltedPbkdf2Hash(pin)
        preferences.edit()
            .putString(
                PIN_RECORD_KEY,
                encodePinRecord(
                    kdfVersion = CURRENT_KDF_VERSION,
                    saltHex = hashed.saltHex,
                    hashHex = hashed.hashHex,
                    pinLength = pin.length,
                ),
            )
            .remove(PIN_SALT_KEY)
            .remove(PIN_HASH_KEY)
            .remove(PIN_LENGTH_KEY)
            .remove(PIN_KDF_KEY)
            .apply()
    }

    /** The number of digits in the stored PIN, or `null` when no PIN is set. */
    fun pinLength(): Int? = readPinRecord()?.pinLength

    /** Whether the given PIN matches the stored hash. */
    fun verifyPin(pin: String): Boolean {
        val record = readPinRecord() ?: return false
        val matches = verifySaltedHash(pin, record.saltHex, record.hashHex, record.kdfVersion)
        if (
            matches &&
            (
                record.fromLegacyKeys ||
                    record.kdfVersion != CURRENT_KDF_VERSION ||
                    record.pinLength != pin.length ||
                    preferences.contains(PIN_LENGTH_KEY)
                )
        ) {
            // One-time upgrade: migrate into an atomic PBKDF2 record with length and drop legacy keys.
            val salt = runCatching { record.saltHex.hexToBytes() }.getOrNull() ?: return true
            val upgradedHash = computeHash(pin, salt, CURRENT_KDF_VERSION)
            preferences.edit()
                .putString(
                    PIN_RECORD_KEY,
                    encodePinRecord(
                        kdfVersion = CURRENT_KDF_VERSION,
                        saltHex = record.saltHex,
                        hashHex = upgradedHash,
                        pinLength = pin.length,
                    ),
                )
                .remove(PIN_SALT_KEY)
                .remove(PIN_HASH_KEY)
                .remove(PIN_LENGTH_KEY)
                .remove(PIN_KDF_KEY)
                .apply()
        }
        return matches
    }

    /** Removes the stored PIN and any security questions tied to it. */
    fun clearPin() {
        preferences.edit()
            .remove(PIN_RECORD_KEY)
            .remove(PIN_HASH_KEY)
            .remove(PIN_SALT_KEY)
            .remove(PIN_LENGTH_KEY)
            .remove(PIN_KDF_KEY)
            .apply()
        clearSecurityQuestions()
    }

    private fun readPinRecord(): StoredPinRecord? {
        if (preferences.contains(PIN_RECORD_KEY)) {
            val raw = preferences.getString(PIN_RECORD_KEY, null) ?: return null
            return decodePinRecord(raw)
        }
        val saltHex = preferences.getString(PIN_SALT_KEY, null) ?: return null
        val storedHash = preferences.getString(PIN_HASH_KEY, null) ?: return null
        val kdfVersion = preferences.getInt(PIN_KDF_KEY, KDF_VERSION_LEGACY_SHA256)
        val legacyLength = preferences.getInt(PIN_LENGTH_KEY, 0)
            .takeIf { it in MIN_PIN_LENGTH..MAX_PIN_LENGTH }
        return StoredPinRecord(
            saltHex = saltHex,
            hashHex = storedHash,
            kdfVersion = kdfVersion,
            pinLength = legacyLength,
            fromLegacyKeys = true,
        )
    }

    private fun encodePinRecord(
        kdfVersion: Int,
        saltHex: String,
        hashHex: String,
        pinLength: Int,
    ): String =
        JSONObject()
            .put(JSON_KEY_KDF, kdfVersion)
            .put(JSON_KEY_SALT, saltHex)
            .put(JSON_KEY_HASH, hashHex)
            .put(JSON_KEY_LENGTH, pinLength)
            .toString()

    private fun decodePinRecord(raw: String): StoredPinRecord? = runCatching {
        val json = JSONObject(raw)
        val saltHex = json.optString(JSON_KEY_SALT, "")
        val hashHex = json.optString(JSON_KEY_HASH, "")
        if (saltHex.isEmpty() || hashHex.isEmpty() || !json.has(JSON_KEY_KDF)) {
            return null
        }
        val storedLength = json.optInt(JSON_KEY_LENGTH, 0)
            .takeIf { it in MIN_PIN_LENGTH..MAX_PIN_LENGTH }
            ?: preferences.getInt(PIN_LENGTH_KEY, 0)
                .takeIf { it in MIN_PIN_LENGTH..MAX_PIN_LENGTH }
        StoredPinRecord(
            saltHex = saltHex,
            hashHex = hashHex,
            kdfVersion = json.getInt(JSON_KEY_KDF),
            pinLength = storedLength,
            fromLegacyKeys = false,
        )
    }.getOrNull()

    /** Whether at least one valid set of recovery security questions is configured. */
    fun hasSecurityQuestions(): Boolean = configuredSecurityQuestions().isNotEmpty()

    /**
     * Returns the configured security question prompts in order, or an empty list when unset or
     * partially damaged.
     */
    fun configuredSecurityQuestions(): List<String> =
        readSecurityQuestionRecords().map { it.prompt }

    private fun readSecurityQuestionRecords(): List<StoredSecurityQuestion> {
        if (preferences.contains(SECURITY_RECORDS_KEY)) {
            val raw = preferences.getString(SECURITY_RECORDS_KEY, null) ?: return emptyList()
            return decodeSecurityQuestionRecords(raw)
        }
        return readLegacySecurityQuestionRecords()
    }

    private fun decodeSecurityQuestionRecords(raw: String): List<StoredSecurityQuestion> = runCatching {
        val array = JSONArray(raw)
        if (array.length() !in MIN_SECURITY_QUESTIONS..MAX_SECURITY_QUESTIONS) {
            return emptyList()
        }
        val records = ArrayList<StoredSecurityQuestion>(array.length())
        val seenNormalized = HashSet<String>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return emptyList()
            val prompt = cleanPrompt(obj.optString(JSON_KEY_PROMPT, ""))
            val saltHex = obj.optString(JSON_KEY_SALT, "")
            val hashHex = obj.optString(JSON_KEY_HASH, "")
            val kdfVersion = if (obj.has(JSON_KEY_KDF)) obj.getInt(JSON_KEY_KDF) else 0
            if (prompt.isEmpty() || saltHex.isEmpty() || hashHex.isEmpty() || kdfVersion != CURRENT_KDF_VERSION) {
                return emptyList()
            }
            if (!seenNormalized.add(normalizeText(prompt))) {
                return emptyList()
            }
            records.add(
                StoredSecurityQuestion(
                    prompt = prompt,
                    saltHex = saltHex,
                    hashHex = hashHex,
                    kdfVersion = kdfVersion,
                ),
            )
        }
        records
    }.getOrDefault(emptyList())

    private fun encodeSecurityQuestionRecords(records: List<StoredSecurityQuestion>): String =
        JSONArray().apply {
            for (record in records) {
                put(
                    JSONObject()
                        .put(JSON_KEY_PROMPT, record.prompt)
                        .put(JSON_KEY_KDF, record.kdfVersion)
                        .put(JSON_KEY_SALT, record.saltHex)
                        .put(JSON_KEY_HASH, record.hashHex),
                )
            }
        }.toString()

    private fun readLegacySecurityQuestionRecords(): List<StoredSecurityQuestion> {
        val first = resolveConfiguredQuestion(SECURITY_Q1_PROMPT_KEY, SECURITY_Q1_ID_KEY)
            ?: return emptyList()
        val second = resolveConfiguredQuestion(SECURITY_Q2_PROMPT_KEY, SECURITY_Q2_ID_KEY)
            ?: return emptyList()
        if (normalizeText(first) == normalizeText(second)) return emptyList()
        val q1Salt = preferences.getString(SECURITY_Q1_SALT_KEY, null) ?: return emptyList()
        val q1Hash = preferences.getString(SECURITY_Q1_HASH_KEY, null) ?: return emptyList()
        val q2Salt = preferences.getString(SECURITY_Q2_SALT_KEY, null) ?: return emptyList()
        val q2Hash = preferences.getString(SECURITY_Q2_HASH_KEY, null) ?: return emptyList()
        val kdfVersion = preferences.getInt(SECURITY_KDF_KEY, 0)
        if (kdfVersion != CURRENT_KDF_VERSION) return emptyList()
        return listOf(
            StoredSecurityQuestion(first, q1Salt, q1Hash, kdfVersion),
            StoredSecurityQuestion(second, q2Salt, q2Hash, kdfVersion),
        )
    }

    private fun resolveConfiguredQuestion(promptKey: String, legacyIdKey: String): String? {
        val custom = preferences.getString(promptKey, null)?.let(::cleanPrompt)
        if (!custom.isNullOrEmpty()) return custom
        return LegacySecurityQuestion.fromId(preferences.getString(legacyIdKey, null))
            ?.let { context.getString(it.labelRes) }
    }

    /**
     * Persists between [MIN_SECURITY_QUESTIONS] and [MAX_SECURITY_QUESTIONS] distinct non-blank
     * security questions and salted PBKDF2 hashes of their normalized answers.
     */
    fun setSecurityQuestions(questions: List<SecurityQuestion>) {
        require(questions.size in MIN_SECURITY_QUESTIONS..MAX_SECURITY_QUESTIONS) {
            "Security question count must be between $MIN_SECURITY_QUESTIONS and $MAX_SECURITY_QUESTIONS"
        }
        val cleanedPrompts = questions.map { cleanPrompt(it.prompt) }
        require(cleanedPrompts.all { it.isNotEmpty() }) {
            "Security questions must not be blank"
        }
        require(cleanedPrompts.mapTo(HashSet()) { normalizeText(it) }.size == cleanedPrompts.size) {
            "Security questions must be distinct"
        }
        val normalizedAnswers = questions.map { normalizeAnswer(it.answer) }
        require(normalizedAnswers.all { it.length >= MIN_SECURITY_ANSWER_LENGTH }) {
            "Security answers must be at least $MIN_SECURITY_ANSWER_LENGTH characters"
        }

        val records = cleanedPrompts.indices.map { index ->
            val hashed = createSaltedPbkdf2Hash(normalizedAnswers[index])
            StoredSecurityQuestion(
                prompt = cleanedPrompts[index],
                saltHex = hashed.saltHex,
                hashHex = hashed.hashHex,
                kdfVersion = CURRENT_KDF_VERSION,
            )
        }
        preferences.edit()
            .putString(SECURITY_RECORDS_KEY, encodeSecurityQuestionRecords(records))
            .remove(SECURITY_Q1_PROMPT_KEY)
            .remove(SECURITY_Q1_ID_KEY)
            .remove(SECURITY_Q1_SALT_KEY)
            .remove(SECURITY_Q1_HASH_KEY)
            .remove(SECURITY_Q2_PROMPT_KEY)
            .remove(SECURITY_Q2_ID_KEY)
            .remove(SECURITY_Q2_SALT_KEY)
            .remove(SECURITY_Q2_HASH_KEY)
            .remove(SECURITY_KDF_KEY)
            .apply()
    }

    /**
     * Convenience overload persisting a pair of distinct non-blank security questions.
     */
    fun setSecurityQuestions(
        firstQuestion: String,
        firstAnswer: String,
        secondQuestion: String,
        secondAnswer: String,
    ) {
        setSecurityQuestions(
            listOf(
                SecurityQuestion(prompt = firstQuestion, answer = firstAnswer),
                SecurityQuestion(prompt = secondQuestion, answer = secondAnswer),
            ),
        )
    }

    /**
     * Verifies all normalized [answers] against the stored hashes in order without
     * short-circuiting.
     */
    fun verifySecurityAnswers(answers: List<String>): Boolean {
        val records = readSecurityQuestionRecords()
        if (records.isEmpty() || answers.size != records.size) return false
        val normalizedAnswers = answers.map(::normalizeAnswer)
        if (normalizedAnswers.any { it.length < MIN_SECURITY_ANSWER_LENGTH }) {
            return false
        }
        var allMatched = true
        for (i in records.indices) {
            val record = records[i]
            val match = verifySaltedHash(
                secret = normalizedAnswers[i],
                saltHex = record.saltHex,
                storedHash = record.hashHex,
                kdfVersion = record.kdfVersion,
            )
            // Keep verification non-short-circuiting so all slots execute PBKDF2 checks.
            allMatched = match && allMatched
        }
        return allMatched
    }

    /**
     * Convenience overload verifying a pair of answers against a 2-question configuration.
     */
    fun verifySecurityAnswers(firstAnswer: String, secondAnswer: String): Boolean =
        verifySecurityAnswers(listOf(firstAnswer, secondAnswer))

    /** Removes all persisted security-question records, legacy prompts/IDs, salts, and hashes. */
    fun clearSecurityQuestions() {
        preferences.edit()
            .remove(SECURITY_RECORDS_KEY)
            .remove(SECURITY_Q1_PROMPT_KEY)
            .remove(SECURITY_Q1_ID_KEY)
            .remove(SECURITY_Q1_SALT_KEY)
            .remove(SECURITY_Q1_HASH_KEY)
            .remove(SECURITY_Q2_PROMPT_KEY)
            .remove(SECURITY_Q2_ID_KEY)
            .remove(SECURITY_Q2_SALT_KEY)
            .remove(SECURITY_Q2_HASH_KEY)
            .remove(SECURITY_KDF_KEY)
            .apply()
    }

    private fun createSaltedPbkdf2Hash(secret: String): SaltedPbkdf2Hash {
        val salt = ByteArray(SALT_LENGTH).also { SecureRandom().nextBytes(it) }
        return SaltedPbkdf2Hash(
            saltHex = salt.toHex(),
            hashHex = computeHash(secret, salt, CURRENT_KDF_VERSION),
        )
    }

    private fun verifySaltedHash(
        secret: String,
        saltHex: String?,
        storedHash: String?,
        kdfVersion: Int,
    ): Boolean {
        if (saltHex == null || storedHash == null) return false
        // A malformed stored salt must fail verification, not crash the lock screen (E-01).
        val salt = runCatching { saltHex.hexToBytes() }.getOrNull() ?: return false
        // An explicitly stored version we do not understand must fail closed. Falling back to
        // a weaker algorithm would silently downgrade the verifier after preference damage.
        val computedHash = runCatching { computeHash(secret, salt, kdfVersion) }.getOrNull()
            ?: return false
        return MessageDigest.isEqual(
            computedHash.toByteArray(Charsets.US_ASCII),
            storedHash.toByteArray(Charsets.US_ASCII),
        )
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray =
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    companion object {
        private const val PIN_RECORD_KEY = "pref_key_app_lock_pin_record"
        private const val PIN_HASH_KEY = "pref_key_app_lock_pin_hash"
        private const val PIN_SALT_KEY = "pref_key_app_lock_pin_salt"
        private const val PIN_LENGTH_KEY = "pref_key_app_lock_pin_length"
        private const val PIN_KDF_KEY = "pref_key_app_lock_pin_kdf"

        private const val JSON_KEY_KDF = "kdf"
        private const val JSON_KEY_SALT = "salt"
        private const val JSON_KEY_HASH = "hash"
        private const val JSON_KEY_LENGTH = "length"
        private const val JSON_KEY_PROMPT = "prompt"

        private const val SECURITY_RECORDS_KEY = "pref_key_app_lock_sq_records"

        private const val SECURITY_Q1_PROMPT_KEY = "pref_key_app_lock_sq_q1_prompt"
        private const val SECURITY_Q1_ID_KEY = "pref_key_app_lock_sq_q1_id"
        private const val SECURITY_Q1_SALT_KEY = "pref_key_app_lock_sq_q1_salt"
        private const val SECURITY_Q1_HASH_KEY = "pref_key_app_lock_sq_q1_hash"
        private const val SECURITY_Q2_PROMPT_KEY = "pref_key_app_lock_sq_q2_prompt"
        private const val SECURITY_Q2_ID_KEY = "pref_key_app_lock_sq_q2_id"
        private const val SECURITY_Q2_SALT_KEY = "pref_key_app_lock_sq_q2_salt"
        private const val SECURITY_Q2_HASH_KEY = "pref_key_app_lock_sq_q2_hash"
        private const val SECURITY_KDF_KEY = "pref_key_app_lock_sq_kdf"

        private const val SALT_LENGTH = 16
        private val WHITESPACE_REGEX = Regex("\\s+")

        /** Stored before the hash format was versioned: a single-round salted SHA-256. */
        private const val KDF_VERSION_LEGACY_SHA256 = 1

        /** PBKDF2-HMAC-SHA256, the current format written by [setPin] and [setSecurityQuestions]. */
        private const val KDF_VERSION_PBKDF2 = 2
        private const val CURRENT_KDF_VERSION = KDF_VERSION_PBKDF2

        private const val PBKDF2_ITERATIONS = 30_000
        private const val PBKDF2_KEY_BITS = 256

        /** The shortest PIN the keypad accepts. */
        const val MIN_PIN_LENGTH = 4

        /** The longest PIN the keypad accepts. */
        const val MAX_PIN_LENGTH = 8

        /** Minimum trimmed/collapsed character count required for each security answer. */
        const val MIN_SECURITY_ANSWER_LENGTH = 3

        /** Minimum number of recovery security questions that can be configured. */
        const val MIN_SECURITY_QUESTIONS = 1

        /** Maximum number of recovery security questions that can be configured. */
        const val MAX_SECURITY_QUESTIONS = 5

        /** Default question count offered when setting up security questions for the first time. */
        const val DEFAULT_SECURITY_QUESTION_COUNT = 2

        /** Trims edges and collapses internal whitespace runs for displayable prompts/text. */
        internal fun cleanPrompt(raw: String): String =
            raw.trim().replace(WHITESPACE_REGEX, " ")

        /** Trims edges, collapses internal whitespace runs, and folds case for matching. */
        internal fun normalizeText(raw: String): String =
            cleanPrompt(raw).lowercase(Locale.ROOT)

        /** Trims edges, collapses internal whitespace runs, and folds case for answer matching. */
        internal fun normalizeAnswer(raw: String): String = normalizeText(raw)

        /** Hashes [pin] with [salt] using the given stored format version. */
        internal fun computeHash(pin: String, salt: ByteArray, kdfVersion: Int): String =
            when (kdfVersion) {
                KDF_VERSION_PBKDF2 -> pbkdf2Hash(pin, salt)
                KDF_VERSION_LEGACY_SHA256 -> legacySha256Hash(pin, salt)
                else -> throw IllegalArgumentException("Unsupported PIN hash version")
            }

        private fun legacySha256Hash(pin: String, salt: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            digest.update(pin.toByteArray(Charsets.UTF_8))
            return digest.digest().toHexCompat()
        }

        private fun pbkdf2Hash(pin: String, salt: ByteArray): String {
            val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
            return try {
                val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                factory.generateSecret(spec).encoded.toHexCompat()
            } finally {
                spec.clearPassword()
            }
        }

        private fun ByteArray.toHexCompat(): String = joinToString("") { "%02x".format(it) }
    }
}
