/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import android.app.Activity
import androidx.annotation.VisibleForTesting
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import mozilla.components.support.base.log.logger.Logger

val logger = Logger("PlayStoreReviewPromptController")

/** Play Store review prompt is disabled in this build. */
class PlayStoreReviewPromptController(
    private val numberOfAppLaunches: () -> Int,
) {

    /** Review prompt is not available in this build. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun tryPromptReview(activity: Activity): ReviewPromptAttemptResult {
        logger.info("Play Store review prompt disabled in this build.")
        return ReviewPromptAttemptResult.NotDisplayed
    }

    /** Play Store review flow is not available in this build. */
    @Suppress("UNUSED_PARAMETER")
    fun tryLaunchPlayStoreReview(
        activity: Activity,
        openInNewTab: (url: String) -> Unit,
    ) {
        logger.info("Play Store review flow disabled in this build.")
    }

    /**
     * Checks whether we have hit our internal launch count quota.
     */
    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    fun recordReviewPromptEvent(
        onQuotaHit: () -> Unit,
        onQuotaNotHit: () -> Unit,
        launchesSinceLastPrompt: Int = 0,
        promptAbandonedMonths: Int = 0,
        maxNumberOfReviewPromptLaunches: Int = MAX_NUMBER_OF_REVIEW_PROMPT_LAUNCHES,
        reviewPromptLaunchInterval: Int = REVIEW_PROMPT_LAUNCH_INTERVAL,
        maxNumberOfReviewAbandonMonths: Int = MAX_NUMBER_OF_REVIEW_ABANDONED_MONTHS,
    ) {
        if (
            launchesSinceLastPrompt == 0 ||
            launchesSinceLastPrompt % reviewPromptLaunchInterval == 0 ||
            promptAbandonedMonths >= maxNumberOfReviewAbandonMonths
        ) {
            if (numberOfAppLaunches() < maxNumberOfReviewPromptLaunches) {
                onQuotaHit()
                return
            }
        }
        onQuotaNotHit()
    }

    companion object {
        /** Max number of times the review prompt has been shown. */
        const val MAX_NUMBER_OF_REVIEW_PROMPT_LAUNCHES = 10

        /** Max interval of months for the user to be in the abandoned bucket before we try to show the prompt. */
        const val MAX_NUMBER_OF_REVIEW_ABANDONED_MONTHS = 4

        /** Interval of launches after the first prompt. */
        const val REVIEW_PROMPT_LAUNCH_INTERVAL = 5

        /**
         * Checks whether the user has abandoned the "Review prompt" dialog.
         */
        fun shouldTiggerPrompt(
            promptWasAbandonedThisMonth: Boolean,
            createdAt: Long?,
            now: Date = Date(),
        ): Boolean {
            if (promptWasAbandonedThisMonth) {
                return false
            }
            if (createdAt == null) {
                return true
            }

            val abandonMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(createdAt)
            val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(now)

            return abandonMonth != currentMonth
        }
    }
}

/** Result of trying to show the Play Store review prompt. */
sealed class ReviewPromptAttemptResult {
    /** The prompt was shown. */
    data object Displayed : ReviewPromptAttemptResult()

    /** The prompt was not shown. */
    data object NotDisplayed : ReviewPromptAttemptResult()

    /** The prompt was not shown due to an error. */
    data class Error(val throwable: Throwable) : ReviewPromptAttemptResult()

    /** The prompt was shown, but the result is unknown. */
    data class Unknown(val result: String) : ReviewPromptAttemptResult()

    companion object {
        /**
         * Maps the Play Store review flow result string to a [ReviewPromptAttemptResult].
         */
        fun from(result: String): ReviewPromptAttemptResult {
            return when (result) {
                "1" -> Displayed
                "0" -> NotDisplayed
                else -> Unknown(result)
            }
        }
    }
}
