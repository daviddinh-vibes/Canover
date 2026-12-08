/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.onboarding

import org.mozilla.fenix.onboarding.view.OnboardingPageUiData
import org.mozilla.fenix.termsofuse.store.Surface

/**
 * Onboarding Glean telemetry recorder stubbed to no-ops in Canover.
 */
@Suppress("UnusedPrivateProperty", "UNUSED_PARAMETER", "TooManyFunctions")
class OnboardingTelemetryRecorder(
    private val onboardingReason: OnboardingReason,
    private val installSource: String,
) {
    fun onOnboardingComplete(
        sequenceId: String,
        sequencePosition: String,
        dismissedMethod: DismissedMethod = DismissedMethod.COMPLETED,
    ) = Unit

    fun onOnboardingStarted() = Unit

    fun onImpression(
        sequenceId: String,
        pageType: OnboardingPageUiData.Type,
        sequencePosition: String,
    ) = Unit

    fun onSetToDefaultClick(sequenceId: String, sequencePosition: String) = Unit

    fun onNotificationCardImpression(sequenceId: String, sequencePosition: String) = Unit

    fun onNotificationPermissionClick(sequenceId: String, sequencePosition: String) = Unit

    fun onSkipSetToDefaultClick(sequenceId: String, sequencePosition: String) = Unit


    fun onSkipTurnOnNotificationsClick(
        sequenceId: String,
        sequencePosition: String,
        elementType: String = ET_SECONDARY_BUTTON,
    ) = Unit

    fun onTermsOfServiceLinkClick() = Unit

    fun onTermsOfServicePrivacyNoticeLinkClick() = Unit

    fun onTermsOfServiceManagePrivacyPreferencesLinkClick() = Unit

    fun onTermsOfServiceManagerAcceptTermsButtonClick() = Unit

    fun onMarketingDataContinueClicked(optIn: Boolean) = Unit

    fun onMarketingDataSkipClicked() = Unit

    fun onMarketingDataLearnMoreClick() = Unit

    fun onMarketingDataOptInToggled(optIn: Boolean) = Unit

    fun onNavigatedToNextPage() = Unit

    companion object {
        const val ET_CARD_CLOSE_BUTTON = "card_close_button"
        private const val ET_SECONDARY_BUTTON = "secondary_button"
    }
}

/**
 * Enum representing the method used to dismiss the onboarding flow.
 *
 * @property telemetryId The telemetry identifier.
 */
enum class DismissedMethod(val telemetryId: String) {
    COMPLETED("completed"),
    SKIPPED("skipped"),
}
