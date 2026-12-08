/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.backup

import android.util.Base64
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
private const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
private const val KEY_ALGORITHM = "AES"
private const val DEFAULT_PBKDF2_ITERATIONS = 210_000
private const val MIN_PBKDF2_ITERATIONS = 100_000
private const val MAX_PBKDF2_ITERATIONS = 1_000_000
private const val KEY_LENGTH_BITS = 256
private const val SALT_BYTES = 16
private const val GCM_NONCE_BYTES = 12
private const val GCM_TAG_BITS = 128
private const val COPY_BUFFER_BYTES = 8 * 1024
private const val MAX_ENVELOPE_BYTES = 128 * 1024 * 1024
private const val MAX_DECOMPRESSED_BYTES = 64 * 1024 * 1024

/**
 * Encodes, inspects, and decodes `.canoverbackup` envelopes with GZIP compression and optional
 * PBKDF2-HMAC-SHA256 + AES-256-GCM authenticated encryption.
 */
internal object CanoverBackupCrypto {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    private val secureRandom = SecureRandom()

    /** Serializes [payload] into a compressed `.canoverbackup` JSON envelope. */
    fun encode(
        payload: CanoverBackupPayload,
        passphrase: CharArray?,
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS,
    ): ByteArray {
        val compressed = gzip(json.encodeToString(payload).toByteArray(Charsets.UTF_8))
        val envelope =
            if (passphrase != null && passphrase.isNotEmpty()) {
                val boundedIterations = iterations.coerceIn(MIN_PBKDF2_ITERATIONS, MAX_PBKDF2_ITERATIONS)
                val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
                val nonce = ByteArray(GCM_NONCE_BYTES).also(secureRandom::nextBytes)
                val key = deriveKey(passphrase, salt, boundedIterations)
                try {
                    val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
                    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
                    val ciphertext = cipher.doFinal(compressed)
                    CanoverBackupEnvelope(
                        encrypted = true,
                        kdf = KDF_ALGORITHM,
                        iterations = boundedIterations,
                        saltBase64 = encodeBase64(salt),
                        nonceBase64 = encodeBase64(nonce),
                        payloadBase64 = encodeBase64(ciphertext),
                    )
                } finally {
                    key.encoded.fill(0)
                }
            } else {
                CanoverBackupEnvelope(
                    encrypted = false,
                    payloadBase64 = encodeBase64(compressed),
                )
            }
        return json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
    }

    /** Inspects an encoded backup header without decrypting or decompressing the payload. */
    fun inspect(envelopeBytes: ByteArray): CanoverBackupMetadata {
        val envelope = parseEnvelope(envelopeBytes)
        return CanoverBackupMetadata(
            version = envelope.version,
            encrypted = envelope.encrypted,
        )
    }

    /** Validates, optionally decrypts, decompresses, and deserializes a `.canoverbackup` payload. */
    fun decode(
        envelopeBytes: ByteArray,
        passphrase: CharArray?,
    ): CanoverBackupPayload {
        val envelope = parseEnvelope(envelopeBytes)
        val encodedPayload = decodeBase64(envelope.payloadBase64)
            ?: throw InvalidBackupFileException("Malformed backup payload encoding")

        val compressed =
            if (envelope.encrypted) {
                decryptPayload(envelope, encodedPayload, passphrase)
            } else {
                encodedPayload
            }

        val jsonBytes = gunzipBounded(compressed)
        return try {
            val payload = json.decodeFromString<CanoverBackupPayload>(jsonBytes.toString(Charsets.UTF_8))
            if (payload.schemaVersion > BACKUP_PAYLOAD_SCHEMA_VERSION || payload.schemaVersion < 1) {
                throw UnsupportedBackupVersionException(payload.schemaVersion)
            }
            payload
        } catch (e: SerializationException) {
            throw InvalidBackupFileException("Malformed backup payload JSON", e)
        } catch (e: IllegalArgumentException) {
            if (e is UnsupportedBackupVersionException || e is InvalidBackupFileException) throw e
            throw InvalidBackupFileException("Malformed backup payload JSON", e)
        }
    }

    /** Reads [input] up to [MAX_ENVELOPE_BYTES], failing closed on oversized streams. */
    fun readBounded(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_ENVELOPE_BYTES) {
                throw InvalidBackupFileException("Backup file exceeds maximum supported size")
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun parseEnvelope(bytes: ByteArray): CanoverBackupEnvelope {
        if (bytes.isEmpty() || bytes.size > MAX_ENVELOPE_BYTES) {
            throw InvalidBackupFileException("Invalid backup file size")
        }
        val envelope =
            try {
                json.decodeFromString<CanoverBackupEnvelope>(bytes.toString(Charsets.UTF_8))
            } catch (e: SerializationException) {
                throw InvalidBackupFileException("Selected file is not a Canover backup", e)
            } catch (e: IllegalArgumentException) {
                throw InvalidBackupFileException("Selected file is not a Canover backup", e)
            }

        if (envelope.format != BACKUP_FORMAT_MAGIC) {
            throw InvalidBackupFileException("Selected file is not a Canover backup")
        }
        if (envelope.version !in 1..BACKUP_ENVELOPE_VERSION) {
            throw UnsupportedBackupVersionException(envelope.version)
        }
        return envelope
    }

    private fun decryptPayload(
        envelope: CanoverBackupEnvelope,
        ciphertext: ByteArray,
        passphrase: CharArray?,
    ): ByteArray {
        if (passphrase == null || passphrase.isEmpty()) {
            throw WrongBackupPassphraseException("Passphrase is required for encrypted backup")
        }
        if (envelope.kdf != KDF_ALGORITHM) {
            throw InvalidBackupFileException("Unsupported key derivation algorithm")
        }
        val iterations = envelope.iterations
            ?.takeIf { it in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS }
            ?: throw InvalidBackupFileException("Invalid KDF iteration count")
        val salt = envelope.saltBase64?.let(::decodeBase64)
            ?.takeIf { it.size == SALT_BYTES }
            ?: throw InvalidBackupFileException("Invalid salt")
        val nonce = envelope.nonceBase64?.let(::decodeBase64)
            ?.takeIf { it.size == GCM_NONCE_BYTES }
            ?: throw InvalidBackupFileException("Invalid nonce")

        val key = deriveKey(passphrase, salt, iterations)
        return try {
            val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw WrongBackupPassphraseException("Wrong backup passphrase or tampered data", e)
        } catch (e: GeneralSecurityException) {
            throw InvalidBackupFileException("Failed to decrypt backup payload", e)
        } finally {
            key.encoded.fill(0)
        }
    }

    private fun deriveKey(
        passphrase: CharArray,
        salt: ByteArray,
        iterations: Int,
    ): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            val raw = factory.generateSecret(spec).encoded
            try {
                SecretKeySpec(raw, KEY_ALGORITHM)
            } finally {
                raw.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }

    private fun gzip(raw: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(raw) }
        return output.toByteArray()
    }

    private fun gunzipBounded(compressed: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var total = 0
        try {
            GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
                while (true) {
                    val count = gzip.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_DECOMPRESSED_BYTES) {
                        throw InvalidBackupFileException("Backup payload exceeds decompressed size limit")
                    }
                    output.write(buffer, 0, count)
                }
            }
        } catch (e: InvalidBackupFileException) {
            throw e
        } catch (e: Exception) {
            throw InvalidBackupFileException("Corrupt compressed backup payload", e)
        }
        return output.toByteArray()
    }

    private fun encodeBase64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decodeBase64(encoded: String): ByteArray? =
        try {
            Base64.decode(encoded, Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            null
        }
}
