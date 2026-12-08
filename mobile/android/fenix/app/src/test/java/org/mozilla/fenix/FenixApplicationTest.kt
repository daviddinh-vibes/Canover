/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import kotlin.test.assertNotNull
import kotlinx.coroutines.runBlocking
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.SearchState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.ai.controls.AIFeatureBlock
import mozilla.components.concept.ai.controls.AIFeatureRegistry
import mozilla.components.concept.engine.Engine.HttpsOnlyMode
import mozilla.components.concept.engine.webextension.DisabledFlags
import mozilla.components.concept.engine.webextension.Metadata
import mozilla.components.concept.engine.webextension.WebExtension
import mozilla.components.feature.addons.migration.DefaultSupportedAddonsChecker
import mozilla.components.support.base.android.PowerManagerInfoProvider
import mozilla.components.support.test.robolectric.DefaultBrowserUtils
import mozilla.components.support.test.robolectric.testContext
import mozilla.components.support.utils.BrowsersCache
import mozilla.components.support.utils.ext.packageManagerWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.components.fake.FakeMetricController
import org.mozilla.fenix.components.metrics.MozillaProductDetector
import org.mozilla.fenix.components.toolbar.ToolbarPosition
import org.mozilla.fenix.distributions.DefaultDistributionBrowserStoreProvider
import org.mozilla.fenix.distributions.DistributionIdManager
import org.mozilla.fenix.distributions.DistributionProviderChecker
import org.mozilla.fenix.distributions.DistributionSettings
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.settings.ShortcutType
import org.mozilla.fenix.settings.doh.DohSettingsProvider
import org.mozilla.fenix.settings.doh.ProtectionLevel
import org.mozilla.fenix.utils.Settings
import org.mozilla.gecko.search.SearchWidgetProvider
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class FenixApplicationTest {


    private lateinit var application: FenixApplication
    private lateinit var browsersCache: BrowsersCache
    private lateinit var mozillaProductDetector: MozillaProductDetector
    private lateinit var browserStore: BrowserStore

    private val testDistributionProviderChecker =
        object : DistributionProviderChecker {
            override suspend fun queryProvider(): String? = null
        }

    private val testDistributionSettings =
        object : DistributionSettings {
            override fun getDistributionId(): String = ""

            override fun saveDistributionId(id: String) = Unit

            override fun setMarketingTelemetryPreferences() = Unit
        }

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        browsersCache = mockk(relaxed = true)
        mozillaProductDetector = mockk(relaxed = true)
        browserStore = BrowserStore()

        every { testContext.components.core } returns mockk(relaxed = true)
        every { testContext.components.nimbus } returns mockk(relaxed = true)
        every { testContext.components.aiControlsFeatureBlock } returns AIFeatureBlock.inMemory()
        every { testContext.components.aiFeatureRegistry } returns AIFeatureRegistry.inMemory()
        every { testContext.components.distributionIdManager } returns
            DistributionIdManager(
                packageManager = testContext.packageManagerWrapper,
                browserStoreProvider = DefaultDistributionBrowserStoreProvider(browserStore),
                distributionProviderChecker = testDistributionProviderChecker,
                distributionSettings = testDistributionSettings,
                metricController = FakeMetricController(),
            )
    }

    @Test
    fun `GIVEN there are unsupported addons installed WHEN subscribing for new add-ons checks THEN register for checks`() {
        val checker = mockk<DefaultSupportedAddonsChecker>(relaxed = true)
        val unSupportedExtension: WebExtension = mockk()
        val metadata: Metadata = mockk()

        every { unSupportedExtension.getMetadata() } returns metadata
        every { metadata.disabledFlags } returns DisabledFlags.select(DisabledFlags.APP_SUPPORT)

        application.subscribeForNewAddonsIfNeeded(checker, listOf(unSupportedExtension))

        verify { checker.registerForChecks() }
    }

    @Test
    fun `GIVEN there are no unsupported addons installed WHEN subscribing for new add-ons checks THEN unregister for checks`() {
        val checker = mockk<DefaultSupportedAddonsChecker>(relaxed = true)
        val unSupportedExtension: WebExtension = mockk()
        val metadata: Metadata = mockk()

        every { unSupportedExtension.getMetadata() } returns metadata
        every { metadata.disabledFlags } returns DisabledFlags.select(DisabledFlags.USER)

        application.subscribeForNewAddonsIfNeeded(checker, listOf(unSupportedExtension))

        verify { checker.unregisterForChecks() }
    }

    @Test
    fun `WHEN the search configuration is updated in remote settings THEN set a new search configuration being available`() {
        val browserStore = BrowserStore(BrowserState(search = SearchState(isNewSearchConfigurationAvailable = false)))

        application.setupRefreshingSearchEngines(listOf("search-config-v2"), browserStore)

        assertTrue(browserStore.state.search.isNewSearchConfigurationAvailable)
    }

    @Test
    fun `WHEN the search configuration overrides are updated in remote settings THEN set a new search configuration being available`() {
        val browserStore = BrowserStore(BrowserState(search = SearchState(isNewSearchConfigurationAvailable = false)))

        application.setupRefreshingSearchEngines(listOf("search-config-overrides-v2"), browserStore)

        assertTrue(browserStore.state.search.isNewSearchConfigurationAvailable)
    }

    @Test
    fun `WHEN the search engine icons are updated in remote settings THEN set a new search configuration being available`() {
        val browserStore = BrowserStore(BrowserState(search = SearchState(isNewSearchConfigurationAvailable = false)))

        application.setupRefreshingSearchEngines(listOf("search-config-icons"), browserStore)

        assertTrue(browserStore.state.search.isNewSearchConfigurationAvailable)
    }

    @Test
    fun `GIVEN the user is locked WHEN WorkManager initializes THEN it does not throw`() {
        shadowOf(testContext.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        WorkManagerTestInitHelper.closeWorkDatabase()

        WorkManagerTestInitHelper.initializeTestWorkManager(testContext, application.workManagerConfiguration)
    }

    @Test
    fun `GIVEN the user is unlocked WHEN WorkManager fails to initialize THEN the error is rethrown`() {
        val handler = application.workManagerConfiguration.initializationExceptionHandler!!

        assertThrows(IllegalStateException::class.java) { handler.accept(IllegalStateException()) }
    }
}
