/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history

import io.mockk.Called
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import mozilla.components.concept.storage.HistoryStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.historymetadata.HistoryMetadataService

class CanoverHistoryRetentionTest {

    @Test
    fun `fromPrefValue falls back to FOREVER for unknown values`() {
        assertEquals(HistoryRetentionPeriod.SEVEN_DAYS, HistoryRetentionPeriod.fromPrefValue("7"))
        assertEquals(HistoryRetentionPeriod.THIRTY_DAYS, HistoryRetentionPeriod.fromPrefValue("30"))
        assertEquals(HistoryRetentionPeriod.NINETY_DAYS, HistoryRetentionPeriod.fromPrefValue("90"))
        assertEquals(HistoryRetentionPeriod.FOREVER, HistoryRetentionPeriod.fromPrefValue("0"))
        assertEquals(HistoryRetentionPeriod.FOREVER, HistoryRetentionPeriod.fromPrefValue(null))
        assertEquals(HistoryRetentionPeriod.FOREVER, HistoryRetentionPeriod.fromPrefValue("invalid"))
    }

    @Test
    fun `cutoffTimestampMillis computes expected epoch boundary`() {
        val now = TimeUnit.DAYS.toMillis(100)
        assertNull(CanoverHistoryRetention.cutoffTimestampMillis(HistoryRetentionPeriod.FOREVER, now))
        assertEquals(
            TimeUnit.DAYS.toMillis(93),
            CanoverHistoryRetention.cutoffTimestampMillis(HistoryRetentionPeriod.SEVEN_DAYS, now),
        )
        assertEquals(
            TimeUnit.DAYS.toMillis(70),
            CanoverHistoryRetention.cutoffTimestampMillis(HistoryRetentionPeriod.THIRTY_DAYS, now),
        )
        assertEquals(
            0L,
            CanoverHistoryRetention.cutoffTimestampMillis(
                HistoryRetentionPeriod.NINETY_DAYS,
                TimeUnit.DAYS.toMillis(5),
            ),
        )
    }

    @Test
    fun `enforce skips storage deletion when FOREVER is selected`() = runTest {
        val historyStorage = mockk<HistoryStorage>(relaxed = true)
        val metadataService = mockk<HistoryMetadataService>(relaxed = true)

        val pruned =
            CanoverHistoryRetention.enforce(
                historyStorage = historyStorage,
                metadataService = metadataService,
                period = HistoryRetentionPeriod.FOREVER,
                nowMillis = 1_000_000_000L,
            )

        assertFalse(pruned)
        coVerify(exactly = 0) { historyStorage.deleteVisitsBetween(any(), any()) }
        verify { metadataService wasNot Called }
    }

    @Test
    fun `enforce deletes visits and metadata older than configured retention window`() = runTest {
        val historyStorage = mockk<HistoryStorage>(relaxed = true)
        val metadataService = mockk<HistoryMetadataService>(relaxed = true)
        val now = TimeUnit.DAYS.toMillis(120)
        val expectedCutoff = TimeUnit.DAYS.toMillis(90)

        val pruned =
            CanoverHistoryRetention.enforce(
                historyStorage = historyStorage,
                metadataService = metadataService,
                period = HistoryRetentionPeriod.THIRTY_DAYS,
                nowMillis = now,
            )

        assertTrue(pruned)
        coVerify(exactly = 1) { historyStorage.deleteVisitsBetween(0L, expectedCutoff) }
        verify(exactly = 1) { metadataService.cleanup(expectedCutoff) }
    }
}
