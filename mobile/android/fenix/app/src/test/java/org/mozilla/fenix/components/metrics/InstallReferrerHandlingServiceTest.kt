/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.metrics

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mozilla.components.support.test.robolectric.testContext
import mozilla.components.support.utils.ext.packageManagerWrapper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.components.fake.FakeMetricController
import org.mozilla.fenix.distributions.DistributionBrowserStoreProvider
import org.mozilla.fenix.distributions.DistributionIdManager
import org.mozilla.fenix.distributions.DistributionProviderChecker
import org.mozilla.fenix.distributions.DistributionSettings
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.nimbus.FxNimbus
import org.mozilla.fenix.nimbus.MarketingOnboardingCard
import org.mozilla.fenix.utils.Settings

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
internal class InstallReferrerHandlingServiceTest {

    private var providerValue: String? = null
    private var storedId: String? = null
    private var savedId: String = ""

    private val testDistributionProviderChecker =
        object : DistributionProviderChecker {
            override suspend fun queryProvider(): String? = providerValue
        }

    private val testBrowserStoreProvider =
        object : DistributionBrowserStoreProvider {
            override fun getDistributionId(): String? = storedId

            override fun updateDistributionId(id: String) {
                storedId = id
            }
        }

    private val testDistributionSettings =
        object : DistributionSettings {
            override fun getDistributionId(): String = savedId

            override fun saveDistributionId(id: String) {
                savedId = id
            }

            override fun setMarketingTelemetryPreferences() = Unit
        }

    val distributionIdManager =
        DistributionIdManager(
            packageManager = testContext.packageManagerWrapper,
            testBrowserStoreProvider,
            distributionProviderChecker = testDistributionProviderChecker,
            distributionSettings = testDistributionSettings,
            metricController = FakeMetricController(),
            appPreinstalledOnVivoDevice = { true },
        )

    @Before
    fun setUp() {
        every { testContext.components.settings } returns Settings(testContext)
        InstallReferrerHandlingService.response = null
        testContext.components.settings.shouldShowMarketingOnboarding = true
        FxNimbus.features.marketingOnboardingCard.withCachedValue(MarketingOnboardingCard(enabled = true))
    }

    @After
    fun tearDown() {
    }

    @Test
    fun `GIVEN a null referrer on OK response WHEN start is called THEN response is not stored and shouldShowMarketingOnboarding is false`() =
        runTest {
            val service =
                fakeService(
                    responseCode = InstallReferrerClient.InstallReferrerResponse.OK,
                    referrerResponse = null,
                    scope = this,
                )

            service.start()
            advanceUntilIdle()

            assertNull(InstallReferrerHandlingService.response)
            assertFalse(testContext.components.settings.shouldShowMarketingOnboarding)
        }

    @Test
    fun `GIVEN a non-null referrer on OK response WHEN start is called THEN clientFactory is not invoked and response stays null`() = runTest {
        var clientCreated = false
        val service =
            InstallReferrerHandlingService(testContext, scope = this).apply {
                clientFactory = {
                    clientCreated = true
                    FakeReferrerClient(
                        responseCode = InstallReferrerClient.InstallReferrerResponse.OK,
                        referrerResponse = "utm_source=addons.mozilla.org&utm_medium=referral&utm_content=rta%3Atest",
                    )
                }
            }

        service.start()
        advanceUntilIdle()

        assertFalse(clientCreated)
        assertNull(InstallReferrerHandlingService.response)
        assertFalse(testContext.components.settings.shouldShowMarketingOnboarding)
    }

    @Test
    fun `GIVEN attributed referrers WHEN start is called THEN attribution settings remain disabled`() = runTest {
        val attributedReferrers = listOf(
            """utm_source=apps.facebook.com&utm_medium=paid&utm_content={"app":12345,"t":1234567890,"source":{"data":"DATA","nonce":"NONCE"}}""",
            "adjust_external_click_id=E.C.P.C.04.AAA&utm_medium=paid",
            "adjust_external_click_id=reddit_abc123&utm_medium=paid",
            "utm_source=x&utm_medium=paid",
            "adjust_external_click_id=moloco_9b1deb4d-3b7d-4bad-9bdd-2b0d7b3d41a6&utm_medium=paid",
            "utm_source=Rakuten&utm_medium=paid",
            "utm_source=skyflag&utm_medium=paid",
            "utm_source=quora&utm_medium=paid",
        )

        attributedReferrers.forEach { referrer ->
            val service =
                fakeService(
                    responseCode = InstallReferrerClient.InstallReferrerResponse.OK,
                    referrerResponse = referrer,
                    scope = this,
                )

            service.start()
            advanceUntilIdle()
        }

        val settings = testContext.components.settings
        assertFalse(settings.isUserMetaAttributed)
        assertFalse(settings.isUserTikTokAttributed)
        assertFalse(settings.isUserRedditAttributed)
        assertFalse(settings.isUserXTwitterAttributed)
        assertFalse(settings.isUserMolocoAttributed)
        assertFalse(settings.isUserRakutenAttributed)
        assertFalse(settings.isUserSkyflagAttributed)
        assertFalse(settings.isUserQuoraAttributed)
    }

    @Test
    fun `GIVEN FEATURE_NOT_SUPPORTED WHEN start is called THEN shouldShowMarketingOnboarding is false`() = runTest {
        val service =
            fakeService(
                responseCode = InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED,
                scope = this,
            )

        service.start()
        advanceUntilIdle()

        assertNull(InstallReferrerHandlingService.response)
        assertFalse(testContext.components.settings.shouldShowMarketingOnboarding)
    }

    @Test
    fun `GIVEN DEVELOPER_ERROR WHEN start is called THEN shouldShowMarketingOnboarding is false`() = runTest {
        val service =
            fakeService(
                responseCode = InstallReferrerClient.InstallReferrerResponse.DEVELOPER_ERROR,
                scope = this,
            )

        service.start()
        advanceUntilIdle()

        assertFalse(testContext.components.settings.shouldShowMarketingOnboarding)
    }

    @Test
    fun `GIVEN SERVICE_UNAVAILABLE WHEN start is called THEN shouldShowMarketingOnboarding is false`() = runTest {
        val service =
            fakeService(
                responseCode = InstallReferrerClient.InstallReferrerResponse.SERVICE_UNAVAILABLE,
                scope = this,
            )

        service.start()
        advanceUntilIdle()

        assertFalse(testContext.components.settings.shouldShowMarketingOnboarding)
    }

    @Test
    fun `GIVEN PERMISSION_ERROR WHEN start is called THEN shouldShowMarketingOnboarding is false`() = runTest {
        val service =
            fakeService(
                responseCode = InstallReferrerClient.InstallReferrerResponse.PERMISSION_ERROR,
                scope = this,
            )

        service.start()
        advanceUntilIdle()

        assertFalse(testContext.components.settings.shouldShowMarketingOnboarding)
    }

    @Test
    fun `GIVEN a service disconnect WHEN start is called THEN shouldShowMarketingOnboarding is false`() = runTest {
        val service = fakeService(simulateDisconnect = true, scope = this)

        service.start()
        advanceUntilIdle()

        assertFalse(testContext.components.settings.shouldShowMarketingOnboarding)
    }

    private fun fakeService(
        responseCode: Int = InstallReferrerClient.InstallReferrerResponse.OK,
        referrerResponse: String? = null,
        simulateDisconnect: Boolean = false,
        scope: CoroutineScope,
    ) =
        InstallReferrerHandlingService(testContext, scope = scope).apply {
            clientFactory = {
                FakeReferrerClient(
                    responseCode = responseCode,
                    referrerResponse = referrerResponse,
                    simulateDisconnect = simulateDisconnect,
                )
            }
        }

    @Test
    fun `WHEN the marketing onboarding Nimbus flag is disabled THEN we should not show marketing onboarding`() =
        runBlocking {
            FxNimbus.features.marketingOnboardingCard.withCachedValue(MarketingOnboardingCard(enabled = false))
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", distributionIdManager)
            )
        }

    @Test
    fun `WHEN attributed referrers or marketing prefixes are checked THEN shouldShowMarketingOnboarding always returns false`() =
        runBlocking {
            val candidates = listOf(
                "gclid=",
                "gclid=12345",
                "adjust_reftag=",
                "adjust_reftag=test",
                """utm_source=apps.facebook.com&utm_medium=paid&utm_content={"app":12345,"t":1234567890,"source":{"data":"DATA","nonce":"NONCE"}}""",
                "adjust_external_click_id=E.C.P.C.04.AAA&utm_medium=paid",
                "adjust_external_click_id=reddit_abc123&utm_medium=paid",
                "utm_source=x&utm_medium=paid",
                "adjust_external_click_id=moloco_9b1deb4d-3b7d-4bad-9bdd-2b0d7b3d41a6&utm_medium=paid",
                "utm_source=Rakuten&utm_medium=paid",
                "utm_source=skyflag&utm_medium=paid",
                "utm_source=quora&utm_medium=paid",
            )
            candidates.forEach { referrer ->
                assertFalse(InstallReferrerHandlingService.shouldShowMarketingOnboarding(referrer, distributionIdManager))
            }
        }

    @Test
    fun `WHEN installReferrerResponse is empty or null THEN we should not show marketing onboarding`() = runBlocking {
        assertFalse(InstallReferrerHandlingService.shouldShowMarketingOnboarding(null, distributionIdManager))
        assertFalse(InstallReferrerHandlingService.shouldShowMarketingOnboarding("", distributionIdManager))
        assertFalse(InstallReferrerHandlingService.shouldShowMarketingOnboarding(" ", distributionIdManager))
    }

    @Test
    fun `WHEN installReferrerResponse is not in the marketing prefixes THEN we should not show marketing onboarding`() =
        runBlocking {
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding(" gclid=12345", distributionIdManager)
            )
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding(
                    "utm_source=google&utm_medium=cpc&utm_campaign=brand&utm_content=gclid%3D12345&utm_term=",
                    distributionIdManager,
                )
            )
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding(
                    "utm_source=google-play&utm_medium=organic",
                    distributionIdManager,
                )
            )
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding(
                    "utm_source=(not%20set)&utm_medium=(not%20set)",
                    distributionIdManager,
                )
            )
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding(
                    "utm_source=eea-browser-choice&utm_medium=preload",
                    distributionIdManager,
                )
            )
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding(
                    "utm_source=addons.mozilla.org&utm_medium=referral&utm_campaign=amo-fx-cta-869140&utm_content=rta%3AezU4YzMyYWM0LTBkNmMtNGQ2Zi1hZTJjLTk2YWFmOGZmY2I2Nn0&utm_term=",
                    distributionIdManager,
                )
            )
            assertFalse(InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclida=", distributionIdManager))
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding(
                    "adjust_reftag_test",
                    distributionIdManager,
                )
            )
            assertFalse(InstallReferrerHandlingService.shouldShowMarketingOnboarding("test", distributionIdManager))
        }

    @Test
    fun `GIVEN a partnership distribution that skips the consent screen WHEN referrer is present THEN we should not show marketing onboarding`() =
        runBlocking {
            distributionIdManager.setDistribution(DistributionIdManager.Distribution.VIVO_001)
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", distributionIdManager)
            )

            distributionIdManager.setDistribution(DistributionIdManager.Distribution.DT_001)
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", distributionIdManager)
            )

            distributionIdManager.setDistribution(DistributionIdManager.Distribution.DT_002)
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", distributionIdManager)
            )

            distributionIdManager.setDistribution(DistributionIdManager.Distribution.DT_003)
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", distributionIdManager)
            )

            distributionIdManager.setDistribution(DistributionIdManager.Distribution.XIAOMI_001)
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", distributionIdManager)
            )

            distributionIdManager.setDistribution(DistributionIdManager.Distribution.AURA_001)
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", distributionIdManager)
            )
        }

    @Test
    fun `GIVEN a partnership distribution that would show the consent screen THEN shouldShowMarketingOnboarding returns false`() =
        runBlocking {
            val mockedDistributionIdManager =
                mockk<DistributionIdManager> {
                    coEvery { isPartnershipDistribution() } returns true
                    coEvery { shouldSkipMarketingConsentScreen() } returns false
                }
            assertFalse(InstallReferrerHandlingService.shouldShowMarketingOnboarding(null, mockedDistributionIdManager))
            assertFalse(
                InstallReferrerHandlingService.shouldShowMarketingOnboarding("gclid=12345", mockedDistributionIdManager)
            )
        }

    @Test
    fun `WHEN installReferrerResponse is null or blank or malformed THEN isMetaAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isMetaAttribution(null))
        assertFalse(InstallReferrerHandlingService.isMetaAttribution(""))
        assertFalse(InstallReferrerHandlingService.isMetaAttribution(" "))

        val malformedReferrer = """utm_content={"app":12345,"t":1234567890,"source":{"data":"DATA","nonce":"NONCE"}"""
        assertFalse(InstallReferrerHandlingService.isMetaAttribution(malformedReferrer))
    }

    @Test
    fun `WHEN installReferrerResponse contains Meta utm_content params THEN isMetaAttribution returns true`() {
        val metaReferrer = """utm_content={"app":12345,"t":1234567890,"source":{"data":"DATA","nonce":"NONCE"}}"""
        assertTrue(InstallReferrerHandlingService.isMetaAttribution(metaReferrer))
    }

    @Test
    fun `WHEN installReferrerResponse missing Meta data or nonce THEN isMetaAttribution returns false`() {
        var metaReferrer = """utm_content={"app":12345,"t":1234567890,"source":{"nonce":"NONCE"}}"""
        assertFalse(InstallReferrerHandlingService.isMetaAttribution(metaReferrer))

        metaReferrer = """utm_content={"app":12345,"t":1234567890,"source":{"data":"DATA"}}"""
        assertFalse(InstallReferrerHandlingService.isMetaAttribution(metaReferrer))
    }

    @Test
    fun `WHEN installReferrerResponse does not contain Meta params THEN isMetaAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isMetaAttribution("utm_source=google&utm_medium=cpc"))
        assertFalse(InstallReferrerHandlingService.isMetaAttribution("gclid=12345"))
        assertFalse(InstallReferrerHandlingService.isMetaAttribution("adjust_reftag=test"))
    }

    @Test
    fun `WHEN installReferrerResponse is null or blank THEN isTikTokAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isTikTokAttribution(null))
        assertFalse(InstallReferrerHandlingService.isTikTokAttribution(""))
        assertFalse(InstallReferrerHandlingService.isTikTokAttribution(" "))
    }

    @Test
    fun `WHEN installReferrerResponse has a dotted TikTok adjust_external_click_id THEN isTikTokAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isTikTokAttribution("adjust_external_click_id=E.C.P.C.04.AAAQzv8mYx"))
    }

    @Test
    fun `WHEN installReferrerResponse has an underscored TikTok adjust_external_click_id THEN isTikTokAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isTikTokAttribution("adjust_external_click_id=E_C_P_C_12_AAAQzv8mYx"))
    }

    @Test
    fun `WHEN installReferrerResponse has a lowercase TikTok adjust_external_click_id THEN isTikTokAttribution returns true`() {
        assertTrue(
            InstallReferrerHandlingService.isTikTokAttribution("adjust_external_click_id=e_c_p_c_abc_aaaqzv8myx")
        )
        assertTrue(
            InstallReferrerHandlingService.isTikTokAttribution("adjust_external_click_id%3De_c_p_c_08aaaBBB8myx")
        )
        assertTrue(InstallReferrerHandlingService.isTikTokAttribution("adjust_external_click_id%3DE_c_p_c_14a"))
        assertTrue(InstallReferrerHandlingService.isTikTokAttribution("adjust_external_click_id%3DE.c.P.c_24bbbCCc"))
    }

    @Test
    fun `WHEN installReferrerResponse has a malformed percent escape THEN isTikTokAttribution falls back to raw parsing`() {
        // The lone trailing % causes URLDecoder to throw IllegalArgumentException
        assertTrue(
            InstallReferrerHandlingService.isTikTokAttribution("adjust_external_click_id=E_C_P_C_04_AAA&malformed=%")
        )
    }

    @Test
    fun `WHEN installReferrerResponse has a non-TikTok adjust_external_click_id THEN isTikTokAttribution returns false`() {
        assertFalse(
            InstallReferrerHandlingService.isTikTokAttribution(
                "adjust_external_click_id=EAIaIQobChMI4t7Y8KOM_wIVDpRoCR1RAQ7t"
            )
        )
    }

    @Test
    fun `WHEN installReferrerResponse has no adjust_external_click_id THEN isTikTokAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isTikTokAttribution("utm_source=google&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse is null or blank THEN isRedditAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isRedditAttribution(null))
        assertFalse(InstallReferrerHandlingService.isRedditAttribution(""))
        assertFalse(InstallReferrerHandlingService.isRedditAttribution(" "))
    }

    @Test
    fun `WHEN installReferrerResponse has a Reddit adjust_external_click_id THEN isRedditAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("adjust_external_click_id=reddit_abc123XYZ"))
    }

    @Test
    fun `WHEN installReferrerResponse has a mixed-case Reddit adjust_external_click_id THEN isRedditAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("adjust_external_click_id=Reddit_abc"))
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("adjust_external_click_id=REDDIT_abc"))
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("adjust_external_click_id%3Dreddit_abc"))
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("adjust_external_click_id%3DReDdIt_abc"))
    }

    @Test
    fun `WHEN installReferrerResponse has utm_source reddit THEN isRedditAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("utm_source=reddit&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a mixed-case utm_source reddit THEN isRedditAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("utm_source=Reddit&utm_medium=paid"))
        assertTrue(InstallReferrerHandlingService.isRedditAttribution("utm_source%3Dreddit&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a utm_source that merely starts with reddit THEN isRedditAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isRedditAttribution("utm_source=reddities&utm_medium=cpc"))
        assertFalse(InstallReferrerHandlingService.isRedditAttribution("utm_source=reddit_news&utm_medium=cpc"))
        assertFalse(InstallReferrerHandlingService.isRedditAttribution("utm_source=reddit news&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has a malformed percent escape THEN isRedditAttribution falls back to raw parsing`() {
        assertTrue(
            InstallReferrerHandlingService.isRedditAttribution("adjust_external_click_id=reddit_abc123&malformed=%")
        )
    }

    @Test
    fun `WHEN installReferrerResponse has a non-Reddit adjust_external_click_id THEN isRedditAttribution returns false`() {
        assertFalse(
            InstallReferrerHandlingService.isRedditAttribution("adjust_external_click_id=E.C.P.C.04.AAAQzv8mYx")
        )
    }

    @Test
    fun `WHEN installReferrerResponse has no adjust_external_click_id THEN isRedditAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isRedditAttribution("utm_source=google&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse is null or blank THEN isXTwitterAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution(null))
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution(""))
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution(" "))
    }

    @Test
    fun `WHEN installReferrerResponse has utm_source x THEN isXTwitterAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isXTwitterAttribution("utm_source=x&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a mixed-case utm_source x THEN isXTwitterAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isXTwitterAttribution("utm_source=X&utm_medium=paid"))
        assertTrue(InstallReferrerHandlingService.isXTwitterAttribution("utm_source%3Dx&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a malformed percent escape THEN isXTwitterAttribution falls back to raw parsing`() {
        assertTrue(InstallReferrerHandlingService.isXTwitterAttribution("utm_source=x&malformed=%"))
    }

    @Test
    fun `WHEN installReferrerResponse has a non-X utm_source THEN isXTwitterAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution("utm_source=google&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has a utm_source that merely starts with x THEN isXTwitterAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution("utm_source=xyz&utm_medium=cpc"))
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution("utm_source=x_yz&utm_medium=cpc"))
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution("utm_source=x yz&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has no utm_source THEN isXTwitterAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isXTwitterAttribution("adjust_external_click_id=reddit_abc"))
    }

    @Test
    fun `WHEN installReferrerResponse is null or blank THEN isMolocoAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isMolocoAttribution(null))
        assertFalse(InstallReferrerHandlingService.isMolocoAttribution(""))
        assertFalse(InstallReferrerHandlingService.isMolocoAttribution(" "))
    }

    @Test
    fun `WHEN installReferrerResponse has a Moloco adjust_external_click_id THEN isMolocoAttribution returns true`() {
        assertTrue(
            InstallReferrerHandlingService.isMolocoAttribution(
                "adjust_external_click_id=moloco_9b1deb4d-3b7d-4bad-9bdd-2b0d7b3d41a6"
            )
        )
    }

    @Test
    fun `WHEN installReferrerResponse has a mixed-case Moloco adjust_external_click_id THEN isMolocoAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isMolocoAttribution("adjust_external_click_id=Moloco_abc"))
        assertTrue(InstallReferrerHandlingService.isMolocoAttribution("adjust_external_click_id=MOLOCO_abc"))
        assertTrue(InstallReferrerHandlingService.isMolocoAttribution("adjust_external_click_id%3Dmoloco_abc"))
        assertTrue(InstallReferrerHandlingService.isMolocoAttribution("adjust_external_click_id%3DMoLoCo_abc"))
    }

    @Test
    fun `WHEN installReferrerResponse has a malformed percent escape THEN isMolocoAttribution falls back to raw parsing`() {
        assertTrue(
            InstallReferrerHandlingService.isMolocoAttribution("adjust_external_click_id=moloco_abc123&malformed=%")
        )
    }

    @Test
    fun `WHEN installReferrerResponse has a non-Moloco adjust_external_click_id THEN isMolocoAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isMolocoAttribution("adjust_external_click_id=reddit_abc123"))
    }

    @Test
    fun `WHEN installReferrerResponse has no adjust_external_click_id THEN isMolocoAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isMolocoAttribution("utm_source=google&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse is null or blank THEN isRakutenAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isRakutenAttribution(null))
        assertFalse(InstallReferrerHandlingService.isRakutenAttribution(""))
        assertFalse(InstallReferrerHandlingService.isRakutenAttribution(" "))
    }

    @Test
    fun `WHEN installReferrerResponse has utm_source Rakuten THEN isRakutenAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isRakutenAttribution("utm_source=Rakuten&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a mixed-case utm_source Rakuten THEN isRakutenAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isRakutenAttribution("utm_source=rakuten&utm_medium=paid"))
        assertTrue(InstallReferrerHandlingService.isRakutenAttribution("utm_source%3DRAKUTEN&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a malformed percent escape THEN isRakutenAttribution falls back to raw parsing`() {
        assertTrue(InstallReferrerHandlingService.isRakutenAttribution("utm_source=Rakuten&malformed=%"))
    }

    @Test
    fun `WHEN installReferrerResponse has a non-Rakuten utm_source THEN isRakutenAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isRakutenAttribution("utm_source=google&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has a utm_source that merely starts with Rakuten THEN isRakutenAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isRakutenAttribution("utm_source=Rakutens&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has no utm_source THEN isRakutenAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isRakutenAttribution("adjust_external_click_id=reddit_abc"))
    }

    @Test
    fun `WHEN installReferrerResponse is null or blank THEN isSkyflagAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isSkyflagAttribution(null))
        assertFalse(InstallReferrerHandlingService.isSkyflagAttribution(""))
        assertFalse(InstallReferrerHandlingService.isSkyflagAttribution(" "))
    }

    @Test
    fun `WHEN installReferrerResponse has utm_source skyflag THEN isSkyflagAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isSkyflagAttribution("utm_source=skyflag&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a mixed-case utm_source skyflag THEN isSkyflagAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isSkyflagAttribution("utm_source=Skyflag&utm_medium=paid"))
        assertTrue(InstallReferrerHandlingService.isSkyflagAttribution("utm_source%3Dskyflag&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a non-Skyflag utm_source THEN isSkyflagAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isSkyflagAttribution("utm_source=google&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has a utm_source that merely starts with skyflag THEN isSkyflagAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isSkyflagAttribution("utm_source=skyflagged&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse is null or blank THEN isQuoraAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isQuoraAttribution(null))
        assertFalse(InstallReferrerHandlingService.isQuoraAttribution(""))
        assertFalse(InstallReferrerHandlingService.isQuoraAttribution(" "))
    }

    @Test
    fun `WHEN installReferrerResponse has utm_source quora THEN isQuoraAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isQuoraAttribution("utm_source=quora&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a mixed-case utm_source quora THEN isQuoraAttribution returns true`() {
        assertTrue(InstallReferrerHandlingService.isQuoraAttribution("utm_source=Quora&utm_medium=paid"))
        assertTrue(InstallReferrerHandlingService.isQuoraAttribution("utm_source%3DQUORA&utm_medium=paid"))
    }

    @Test
    fun `WHEN installReferrerResponse has a malformed percent escape THEN isQuoraAttribution falls back to raw parsing`() {
        assertTrue(InstallReferrerHandlingService.isQuoraAttribution("utm_source=quora&malformed=%"))
    }

    @Test
    fun `WHEN installReferrerResponse has a non-Quora utm_source THEN isQuoraAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isQuoraAttribution("utm_source=google&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has a utm_source that merely starts with quora THEN isQuoraAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isQuoraAttribution("utm_source=quorable&utm_medium=cpc"))
    }

    @Test
    fun `WHEN installReferrerResponse has no utm_source THEN isQuoraAttribution returns false`() {
        assertFalse(InstallReferrerHandlingService.isQuoraAttribution("adjust_external_click_id=reddit_abc"))
    }


}

private class FakeReferrerClient(
    private val responseCode: Int = InstallReferrerClient.InstallReferrerResponse.OK,
    private val referrerResponse: String? = null,
    private val simulateDisconnect: Boolean = false,
) : InstallReferrerClientWrapper {

    override fun startConnection(listener: InstallReferrerStateListener) {
        if (simulateDisconnect) {
            listener.onInstallReferrerServiceDisconnected()
        } else {
            listener.onInstallReferrerSetupFinished(responseCode)
        }
    }

    override fun getInstallReferrer(): String? = referrerResponse

    override fun endConnection() = Unit
}
