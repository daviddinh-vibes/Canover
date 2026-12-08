/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.onboarding.view

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mozilla.fenix.R

class OnboardingPageUiDataTest {

    @Test
    fun `GIVEN first page in the list WHEN sequencePosition called THEN returns the index plus 1`() {
        val expected = "1"
        val actual = allKnownPages.sequencePosition(defaultBrowserPageUiData.type)

        assertEquals(expected, actual)
    }

    @Test
    fun `GIVEN last page in the list WHEN sequencePosition called THEN returns the index plus 1`() {
        val expected = "3"
        val actual = allKnownPages.sequencePosition(termsOfServicePageUiData.type)

        assertEquals(expected, actual)
    }

    @Test
    fun `GIVEN all known pages of WHEN sequenceId() called THEN should map to the correct sequence id`() {
        val expected = "default_marketing_data_terms_of_service"
        val actual = allKnownPages.telemetrySequenceId()

        assertEquals(expected, actual)
    }

    @Test
    fun `GIVEN some of the known pages WHEN sequenceId() called THEN should map to the correct sequence id`() {
        val expected = "default_marketing_data"
        val actual = listOf(defaultBrowserPageUiData, marketingPageUiData).telemetrySequenceId()

        assertEquals(expected, actual)
    }

    @Test
    fun `GIVEN a single known page WHEN sequenceId() called THEN should map to the correct sequence id`() {
        val expected = "default"
        val actual = listOf(defaultBrowserPageUiData).telemetrySequenceId()

        assertEquals(expected, actual)
    }
}

val defaultBrowserPageUiData =
    OnboardingPageUiData(
        type = OnboardingPageUiData.Type.DEFAULT_BROWSER,
        imageRes = R.drawable.ic_onboarding_welcome,
        title = "default browser title",
        description = "default browser body with link text",
        primaryButtonLabel = "default browser primary button text",
        secondaryButtonLabel = "default browser secondary button text",
    )

val marketingPageUiData =
    OnboardingPageUiData(
        type = OnboardingPageUiData.Type.MARKETING_DATA,
        imageRes = R.drawable.ic_high_five,
        title = "marketing title",
        description = "marketing body",
        primaryButtonLabel = "marketing primary button text",
        secondaryButtonLabel = "marketing secondary button text",
    )

val termsOfServicePageUiData =
    OnboardingPageUiData(
        type = OnboardingPageUiData.Type.TERMS_OF_SERVICE,
        imageRes = R.drawable.nova_onboarding_tou,
        title = "terms of service title",
        description = "terms of service body",
        primaryButtonLabel = "terms of service primary button text",
    )

private val allKnownPages =
    listOf(
        defaultBrowserPageUiData,
        marketingPageUiData,
        termsOfServicePageUiData,
    )
