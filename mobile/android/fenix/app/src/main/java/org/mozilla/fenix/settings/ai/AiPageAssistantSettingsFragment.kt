/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.ai

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.mozilla.fenix.R
import org.mozilla.fenix.aipageassistant.AiPageAssistantRepository
import org.mozilla.fenix.aipageassistant.AiPageAssistantSettings
import org.mozilla.fenix.aipageassistant.DEFAULT_AI_GATEWAY_BASE_URL
import org.mozilla.fenix.aipageassistant.DEFAULT_AI_GATEWAY_MODEL
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.showToolbar
import org.mozilla.fenix.theme.FirefoxTheme

internal class AiPageAssistantSettingsFragment : Fragment(), SystemInsetsPaddedFragment {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val settings = remember {
            AiPageAssistantSettings.create(
                requireContext(),
                requireComponents.settings.preferences,
                requireComponents.settings,
            )
        }
        var enabled by remember { mutableStateOf(settings.enabled) }
        var endpoint by remember { mutableStateOf(settings.gatewayBaseUrl) }
        var model by remember { mutableStateOf(settings.model) }
        var apiKeyInput by remember { mutableStateOf("") }
        var apiKeyConfigured by remember { mutableStateOf(settings.apiKeyConfigured) }
        var consentGranted by remember { mutableStateOf(settings.consentGranted) }
        var message by remember { mutableStateOf("") }

        FirefoxTheme {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(stringResource(R.string.canover_ai_settings_intro), style = MaterialTheme.typography.bodyLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.canover_ai_settings_enable))
                        Switch(checked = enabled, onCheckedChange = { value ->
                            enabled = value
                            settings.enabled = value
                        })
                    }
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it.take(256) },
                        label = { Text(stringResource(R.string.canover_ai_settings_endpoint)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it.take(100) },
                        label = { Text(stringResource(R.string.canover_ai_settings_model)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it.take(512) },
                        label = { Text(stringResource(R.string.canover_ai_settings_api_key)) },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    Text(
                        if (apiKeyConfigured) stringResource(R.string.canover_ai_settings_key_configured)
                        else stringResource(R.string.canover_ai_settings_key_missing),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            val normalizedEndpoint = runCatching {
                                AiPageAssistantRepository.normalizeBaseUrl(endpoint)
                            }.getOrNull()
                            val trimmedModel = model.trim()
                            if (normalizedEndpoint == null || trimmedModel.isBlank()) {
                                message = getString(R.string.canover_ai_settings_invalid_provider)
                            } else {
                                settings.gatewayBaseUrl = normalizedEndpoint
                                settings.model = trimmedModel
                                endpoint = normalizedEndpoint
                                model = trimmedModel
                                message = getString(R.string.canover_ai_settings_saved)
                                consentGranted = settings.consentGranted
                            }
                        }) { Text(stringResource(R.string.canover_ai_settings_save_provider)) }
                        OutlinedButton(onClick = {
                            settings.restoreProviderDefaults()
                            endpoint = DEFAULT_AI_GATEWAY_BASE_URL
                            model = DEFAULT_AI_GATEWAY_MODEL
                            consentGranted = settings.consentGranted
                            message = getString(R.string.canover_ai_settings_defaults_restored)
                        }) { Text(stringResource(R.string.canover_ai_settings_restore_defaults)) }
                    }
                    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            val cleanedKey = apiKeyInput.trim().filter { it.code in 33..126 }
                            if (cleanedKey.isNotEmpty() && settings.setApiKey(cleanedKey) && settings.apiKeyConfigured) {
                                apiKeyInput = ""
                                apiKeyConfigured = true
                                message = getString(R.string.canover_ai_settings_key_saved)
                            } else {
                                message = getString(R.string.canover_ai_settings_key_failed)
                            }
                        }) { Text(stringResource(R.string.canover_ai_settings_save_key)) }
                        OutlinedButton(onClick = {
                            val cleared = settings.clearApiKey()
                            apiKeyInput = ""
                            apiKeyConfigured = settings.apiKeyConfigured
                            message = getString(if (cleared) R.string.canover_ai_settings_key_cleared else R.string.canover_ai_settings_key_failed)
                        }) { Text(stringResource(R.string.canover_ai_settings_clear_key)) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (consentGranted) {
                                stringResource(R.string.canover_ai_settings_consent_granted)
                            } else {
                                stringResource(R.string.canover_ai_settings_consent_not_granted)
                            },
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                        )
                        Switch(
                            checked = consentGranted,
                            onCheckedChange = { value ->
                                settings.consentGranted = value
                                if (!value) {
                                    settings.privateConsentGranted = false
                                }
                                consentGranted = value
                                message = getString(
                                    if (value) {
                                        R.string.canover_ai_settings_consent_granted
                                    } else {
                                        R.string.canover_ai_settings_consent_revoked
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        showToolbar(getString(R.string.canover_ai_settings_title))
    }
}
