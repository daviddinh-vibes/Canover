/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.backup

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CanoverBackupCryptoTest {

    private fun samplePayload(): CanoverBackupPayload = CanoverBackupPayload(
        createdAtMillis = 1_760_000_000_000L,
        appVersion = "1.0",
        bookmarks = listOf(
            BackupBookmarkRootTree(
                rootGuid = "mobile______",
                children = listOf(
                    BackupBookmarkNode(type = "item", title = "Example", url = "https://example.com"),
                ),
            ),
        ),
        bookmarkTags = mapOf("https://example.com" to listOf("docs", "reading")),
        preferences = BackupPreferences(
            booleans = mapOf("pref_key_astro_stardust_theme" to true),
            strings = mapOf("pref_key_accent_color" to "violet"),
        ),
    )

    @Test
    fun `encrypted encode and decode round-trips payload and inspects header safely`() {
        val payload = samplePayload()
        val encodedA = CanoverBackupCrypto.encode(payload, "correct horse battery".toCharArray(), iterations = 100_000)
        val encodedB = CanoverBackupCrypto.encode(payload, "correct horse battery".toCharArray(), iterations = 100_000)

        assertNotEquals(encodedA.toString(Charsets.UTF_8), encodedB.toString(Charsets.UTF_8))
        val metadata = CanoverBackupCrypto.inspect(encodedA)
        assertTrue(metadata.encrypted)
        assertEquals(BACKUP_ENVELOPE_VERSION, metadata.version)

        val decoded = CanoverBackupCrypto.decode(encodedA, "correct horse battery".toCharArray())
        assertEquals(payload, decoded)
    }

    @Test
    fun `unencrypted encode and decode works without passphrase when explicitly chosen`() {
        val payload = samplePayload()
        val encoded = CanoverBackupCrypto.encode(payload, passphrase = null)

        val metadata = CanoverBackupCrypto.inspect(encoded)
        assertFalse(metadata.encrypted)

        val decoded = CanoverBackupCrypto.decode(encoded, passphrase = null)
        assertEquals(payload, decoded)
    }

    @Test(expected = WrongBackupPassphraseException::class)
    fun `wrong passphrase throws WrongBackupPassphraseException`() {
        val encoded = CanoverBackupCrypto.encode(samplePayload(), "right-secret".toCharArray(), iterations = 100_000)
        CanoverBackupCrypto.decode(encoded, "wrong-secret".toCharArray())
    }

    @Test(expected = WrongBackupPassphraseException::class)
    fun `empty passphrase on encrypted backup throws WrongBackupPassphraseException`() {
        val encoded = CanoverBackupCrypto.encode(samplePayload(), "right-secret".toCharArray(), iterations = 100_000)
        CanoverBackupCrypto.decode(encoded, CharArray(0))
    }

    @Test(expected = InvalidBackupFileException::class)
    fun `tampered envelope JSON fails closed as InvalidBackupFileException`() {
        CanoverBackupCrypto.decode("not valid json".toByteArray(Charsets.UTF_8), null)
    }

    @Test(expected = UnsupportedBackupVersionException::class)
    fun `future envelope version fails closed as UnsupportedBackupVersionException`() {
        val envelope = CanoverBackupEnvelope(
            version = BACKUP_ENVELOPE_VERSION + 1,
            encrypted = false,
            payloadBase64 = Base64.encodeToString("{}".toByteArray(), Base64.NO_WRAP),
        )
        CanoverBackupCrypto.inspect(Json.encodeToString(envelope).toByteArray(Charsets.UTF_8))
    }
}
