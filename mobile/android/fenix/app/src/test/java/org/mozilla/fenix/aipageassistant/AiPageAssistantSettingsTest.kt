/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.utils.Settings
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiPageAssistantSettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `defaults are opt in with chat-dependent consent on and selected gateway`() {
        val settings = createSettings()

        assertFalse(settings.enabled)
        assertFalse(settings.allowInPrivateMode)
        assertTrue(settings.consentGranted)
        assertFalse(settings.privateConsentGranted)
        assertTrue(settings.isConsentGranted(isPrivate = false))
        assertFalse(settings.isConsentGranted(isPrivate = true))
        assertEquals(DEFAULT_AI_GATEWAY_BASE_URL, settings.gatewayBaseUrl)
        assertEquals(DEFAULT_AI_GATEWAY_MODEL, settings.model)
        assertFalse(settings.apiKeyConfigured)
        assertNull(settings.apiKeyOrNull())
    }

    @Test
    fun `production settings accessors share assistant enablement provider and consent`() {
        val appSettings = Settings(testContext)
        val assistant = AiPageAssistantSettings.create(
            context = testContext,
            preferences = appSettings.preferences,
            appSettings = appSettings,
        )

        assertEquals(DEFAULT_AI_GATEWAY_BASE_URL, assistant.gatewayBaseUrl)
        assertEquals(DEFAULT_AI_GATEWAY_MODEL, assistant.model)
        assertFalse(assistant.enabled)
        assistant.enabled = true
        appSettings.canoverAiConsentGranted = true
        assistant.gatewayBaseUrl = "https://gateway.example/api/v1"

        assertTrue(appSettings.canoverAiPageAssistantEnabled)
        assertEquals("https://gateway.example/api/v1", appSettings.canoverAiGatewayBaseUrl)
        assertFalse(appSettings.canoverAiConsentGranted)
    }

    @Test
    fun `gateway or model changes revoke consent and defaults can be restored`() {
        val settings = createSettings()
        settings.consentGranted = true
        settings.gatewayBaseUrl = "https://gateway.example/v1"
        assertFalse(settings.consentGranted)

        settings.consentGranted = true
        settings.model = "another-model"
        assertFalse(settings.consentGranted)

        settings.consentGranted = true
        settings.restoreProviderDefaults()
        assertEquals(DEFAULT_AI_GATEWAY_BASE_URL, settings.gatewayBaseUrl)
        assertEquals(DEFAULT_AI_GATEWAY_MODEL, settings.model)
        assertFalse(settings.consentGranted)
    }

    @Test
    fun `api key can be set queried as configured and cleared without exposing it`() {
        val secrets = MemorySecretStore()
        val settings = createSettings(secrets)

        assertTrue(settings.setApiKey("  test-secret  "))
        assertTrue(settings.apiKeyConfigured)
        assertEquals("test-secret", settings.apiKeyOrNull())
        assertFalse(settings.apiKeyConfigured.toString().contains("test-secret"))
        assertTrue(settings.clearApiKey())
        assertFalse(settings.apiKeyConfigured)
        assertNull(settings.apiKeyOrNull())
    }

    @Test
    fun `secure storage failure reports unavailable and does not fall back`() {
        val settings = createSettings(object : AssistantSecretStore {
            override fun read(): String? = error("keystore unavailable")
            override fun write(value: String) = error("keystore unavailable")
            override fun clear() = error("keystore unavailable")
        })

        assertFalse(settings.apiKeyConfigured)
        assertNull(settings.apiKeyOrNull())
        assertFalse(settings.setApiKey("secret"))
        assertFalse(settings.clearApiKey())
    }

    @Test
    fun `unreadable saved key can be replaced by explicit re-entry`() {
        val secrets = object : AssistantSecretStore {
            private var storedValue: String? = "unreadable-ciphertext"

            override fun read(): String? {
                if (storedValue == "unreadable-ciphertext") {
                    error("saved key cannot be decrypted")
                }
                return storedValue
            }

            override fun write(value: String) {
                storedValue = value
            }

            override fun clear() {
                storedValue = null
            }
        }
        val settings = createSettings(secrets)

        assertFalse(settings.apiKeyConfigured)
        assertNull(settings.apiKeyOrNull())
        assertTrue(settings.setApiKey("replacement-test-secret"))
        assertTrue(settings.apiKeyConfigured)
        assertEquals("replacement-test-secret", settings.apiKeyOrNull())
    }

    private fun createSettings(secrets: AssistantSecretStore = MemorySecretStore()) = AiPageAssistantSettings(
        preferences = context.getSharedPreferences("ai-settings-test-${System.nanoTime()}", Context.MODE_PRIVATE),
        secrets = secrets,
    )

    private class MemorySecretStore : AssistantSecretStore {
        private var secret: String? = null
        override fun read() = secret
        override fun write(value: String) { secret = value }
        override fun clear() { secret = null }
    }
}
