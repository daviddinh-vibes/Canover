/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import androidx.test.core.app.launchActivity
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlin.test.assertIs
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.components.ReviewPromptAttemptResult.Displayed
import org.mozilla.fenix.components.ReviewPromptAttemptResult.NotDisplayed
import org.mozilla.fenix.components.ReviewPromptAttemptResult.Unknown
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlayStoreReviewPromptControllerTest {

    @Test
    fun `WHEN tryPromptReview is called THEN returns not displayed`() = runTest {
        val controller = PlayStoreReviewPromptController(numberOfAppLaunches = { 5 })
        launchActivity<ComponentActivity>().use { scenario ->
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                activity.lifecycleScope.launch {
                    val result = controller.tryPromptReview(activity)
                    assertIs<NotDisplayed>(result)
                }
            }
        }
    }

    @Test
    fun `WHEN review result is 1 THEN prompt was displayed`() {
        val displayState = ReviewPromptAttemptResult.from("1")
        assertEquals(Displayed, displayState)
    }

    @Test
    fun `WHEN review result is 0 THEN prompt was not displayed`() {
        val displayState = ReviewPromptAttemptResult.from("0")
        assertEquals(NotDisplayed, displayState)
    }

    @Test
    fun `WHEN review result is unknown THEN prompt display state is unknown`() {
        val displayState = ReviewPromptAttemptResult.from("unexpected")
        assertEquals(Unknown("unexpected"), displayState)
    }

    @Test
    fun `recordReviewPromptEvent calls onQuotaHit when launch count is below max`() {
        val controller = PlayStoreReviewPromptController(numberOfAppLaunches = { 1 })
        var quotaHit = false
        controller.recordReviewPromptEvent(onQuotaHit = { quotaHit = true }, onQuotaNotHit = {})
        assertTrue(quotaHit)
    }

    @Test
    fun `recordReviewPromptEvent calls onQuotaNotHit when launch count is at max`() {
        val controller = PlayStoreReviewPromptController(numberOfAppLaunches = { 10 })
        var quotaHit = false
        controller.recordReviewPromptEvent(onQuotaHit = { quotaHit = true }, onQuotaNotHit = {})
        assertFalse(quotaHit)
    }

}
