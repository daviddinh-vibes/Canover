/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.summarization.onboarding

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import mozilla.components.lib.shake.ShakeSensitivity
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.summarization.SummarizationSettingsBinding
import org.mozilla.fenix.utils.Settings

@RunWith(AndroidJUnit4::class)
class FenixSummarizationFeatureConfigurationTest {
    private lateinit var testSettings: Settings
    private lateinit var discoverySettings: FenixSummarizationFeatureConfiguration
    private lateinit var settingsBinding: FakeSummarizationSettingsBinding

    private class FakeSummarizationSettingsBinding : SummarizationSettingsBinding {
        val isFeatureEnabledFlow = MutableStateFlow(false)
        val isGestureEnabledFlow = MutableStateFlow(false)
        val shakeSensitivityFlow = MutableStateFlow(ShakeSensitivity.Medium)

        override val isFeatureEnabled: StateFlow<Boolean> = isFeatureEnabledFlow
        override val isGestureEnabled: StateFlow<Boolean> = isGestureEnabledFlow
        override val shakeSensitivity: StateFlow<ShakeSensitivity> = shakeSensitivityFlow
    }

    @Before
    fun setUp() {
        testSettings =
            Settings(
                appContext = testContext,
                packageName = "package-name",
                isBenchmarkBuild = false,
            )
        settingsBinding = FakeSummarizationSettingsBinding()
        discoverySettings =
            FenixSummarizationFeatureConfiguration(
                settings = testSettings,
                summarizationSettingsBinding = settingsBinding,
            )
    }

    @Test
    fun `summarization discovery stays disabled in Canover even when callers toggle flags`() {
        testSettings.shakeToSummarizeFeatureFlagEnabled = true
        settingsBinding.isFeatureEnabledFlow.value = true
        settingsBinding.isGestureEnabledFlow.value = true

        assertFalse(testSettings.shakeToSummarizeFeatureFlagEnabled)
        assertFalse(discoverySettings.showMenuItem)
        assertFalse(discoverySettings.shouldHighlightMenuItem)
        assertFalse(discoverySettings.shouldHighlightOverflowMenuItem)
        assertFalse(discoverySettings.shouldToolbarShowCfr)
        assertFalse(discoverySettings.canShowFeature)
    }
}
