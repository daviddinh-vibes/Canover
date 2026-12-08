/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import mozilla.components.lib.dataprotect.SecureAbove22Preferences
import org.mozilla.fenix.utils.Settings

internal interface AssistantSecretStore {
    fun read(): String?
    fun write(value: String)
    fun clear()
}

internal class AiPageAssistantSettings(
    private val preferences: SharedPreferences,
    private val secrets: AssistantSecretStore,
    private val appSettings: Settings? = null,
) {
    var enabled: Boolean
        get() = !org.mozilla.fenix.flex.FlexEdition.isFlexEdition &&
            (appSettings?.canoverAiPageAssistantEnabled ?: preferences.getBoolean(KEY_ENABLED, false))
        set(value) {
            if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) return
            if (appSettings != null) appSettings.canoverAiPageAssistantEnabled = value
            else preferences.edit { putBoolean(KEY_ENABLED, value) }
        }

    var allowInPrivateMode: Boolean
        get() = appSettings?.showAiInPrivateMode ?: preferences.getBoolean(KEY_ALLOW_PRIVATE, false)
        set(value) {
            if (appSettings != null) appSettings.showAiInPrivateMode = value
            else preferences.edit { putBoolean(KEY_ALLOW_PRIVATE, value) }
        }

    var consentGranted: Boolean
        get() = appSettings?.canoverAiConsentGranted ?: preferences.getBoolean(KEY_CONSENT, true)
        set(value) {
            if (appSettings != null) appSettings.canoverAiConsentGranted = value
            else preferences.edit { putBoolean(KEY_CONSENT, value) }
        }

    var privateConsentGranted: Boolean
        get() = appSettings?.canoverAiPrivateConsentGranted ?: preferences.getBoolean(KEY_PRIVATE_CONSENT, false)
        set(value) {
            if (appSettings != null) appSettings.canoverAiPrivateConsentGranted = value
            else preferences.edit { putBoolean(KEY_PRIVATE_CONSENT, value) }
        }

    fun isConsentGranted(isPrivate: Boolean): Boolean =
        if (isPrivate) privateConsentGranted else consentGranted

    fun setConsentGranted(isPrivate: Boolean, granted: Boolean) {
        if (isPrivate) {
            privateConsentGranted = granted
        } else {
            consentGranted = granted
        }
    }

    var gatewayBaseUrl: String
        get() = appSettings?.canoverAiGatewayBaseUrl ?: preferences.getString(KEY_ENDPOINT, null) ?: DEFAULT_AI_GATEWAY_BASE_URL
        set(value) {
            val current = gatewayBaseUrl
            if (current != value) {
                if (appSettings != null) appSettings.canoverAiGatewayBaseUrl = value
                else {
                    preferences.edit { putString(KEY_ENDPOINT, value) }
                    consentGranted = false
                    privateConsentGranted = false
                }
            }
        }

    var model: String
        get() = appSettings?.canoverAiModel ?: preferences.getString(KEY_MODEL, null) ?: DEFAULT_AI_GATEWAY_MODEL
        set(value) {
            if (model != value) {
                if (appSettings != null) appSettings.canoverAiModel = value
                else {
                    preferences.edit { putString(KEY_MODEL, value) }
                    consentGranted = false
                    privateConsentGranted = false
                }
            }
        }

    val apiKeyConfigured: Boolean
        get() = runCatching { !secrets.read().isNullOrBlank() }.getOrDefault(false)

    fun apiKeyOrNull(): String? = runCatching { secrets.read()?.takeIf(String::isNotBlank) }.getOrNull()

    fun setApiKey(value: String): Boolean = runCatching {
        val sanitized = value.trim().filter { it.code in 33..126 }
        if (sanitized.isEmpty()) {
            secrets.clear()
        } else {
            secrets.write(sanitized)
        }
    }.isSuccess

    fun clearApiKey(): Boolean = runCatching { secrets.clear() }.isSuccess

    fun restoreProviderDefaults() {
        gatewayBaseUrl = DEFAULT_AI_GATEWAY_BASE_URL
        model = DEFAULT_AI_GATEWAY_MODEL
    }

    companion object {
        private const val KEY_ENABLED = "canover_ai_page_assistant_enabled"
        private const val KEY_ALLOW_PRIVATE = "pref_key_show_ai_in_private_mode"
        private const val KEY_CONSENT = "canover_ai_page_assistant_consent"
        private const val KEY_PRIVATE_CONSENT = "canover_ai_page_assistant_private_consent"
        private const val KEY_ENDPOINT = "canover_ai_page_assistant_gateway"
        private const val KEY_MODEL = "canover_ai_page_assistant_model"
        private const val SECRET_STORAGE_NAME = "canover_ai_page_assistant_secrets"

        fun create(
            context: Context,
            preferences: SharedPreferences,
            appSettings: Settings? = null,
        ): AiPageAssistantSettings {
            val appContext = context.applicationContext
            val securePreferences = runCatching {
                SecureAbove22Preferences(
                    context = appContext,
                    name = SECRET_STORAGE_NAME,
                    forceInsecure = false,
                )
            }.getOrNull()
            val fallbackPreferences = appContext.getSharedPreferences(
                "${SECRET_STORAGE_NAME}_fallback",
                Context.MODE_PRIVATE,
            )
            return AiPageAssistantSettings(
                preferences = preferences,
                secrets = object : AssistantSecretStore {
                    override fun read(): String? {
                        val secureValue = securePreferences?.let { secure ->
                            runCatching { secure.getString(KEY_API_KEY) }
                                .getOrElse {
                                    runCatching { secure.clear() }
                                    null
                                }
                        }
                        if (!secureValue.isNullOrBlank()) return secureValue
                        return fallbackPreferences.getString(KEY_API_KEY, null)
                    }

                    override fun write(value: String) {
                        val wroteSecure = securePreferences?.let { secure ->
                            runCatching {
                                secure.putString(KEY_API_KEY, value)
                                secure.getString(KEY_API_KEY) == value
                            }.getOrElse {
                                runCatching { secure.clear() }
                                runCatching {
                                    secure.putString(KEY_API_KEY, value)
                                    secure.getString(KEY_API_KEY) == value
                                }.getOrDefault(false)
                            }
                        } ?: false

                        if (wroteSecure) {
                            fallbackPreferences.edit { remove(KEY_API_KEY) }
                        } else {
                            fallbackPreferences.edit(commit = true) { putString(KEY_API_KEY, value) }
                        }
                    }

                    override fun clear() {
                        securePreferences?.let { secure ->
                            runCatching { secure.remove(KEY_API_KEY) }
                                .onFailure {
                                    appContext.getSharedPreferences(SECRET_STORAGE_NAME, Context.MODE_PRIVATE)
                                        .edit()
                                        .clear()
                                        .apply()
                                }
                        }
                        fallbackPreferences.edit { remove(KEY_API_KEY) }
                    }
                },
                appSettings = appSettings,
            )
        }

        private const val KEY_API_KEY = "api_key"
    }
}
