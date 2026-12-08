/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import mozilla.components.concept.storage.HistoryStorage
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.historymetadata.HistoryMetadataService

/**
 * Supported automatic history retention windows configured in Canover privacy settings.
 *
 * @property prefValue Serialized string value persisted in SharedPreferences.
 * @property days Number of days to retain visits and metadata, or `null` to retain indefinitely.
 */
enum class HistoryRetentionPeriod(val prefValue: String, val days: Int?) {
    SEVEN_DAYS("7", 7),
    THIRTY_DAYS("30", 30),
    NINETY_DAYS("90", 90),
    FOREVER("0", null),
    ;

    companion object {
        /** Resolves a persisted preference string into a [HistoryRetentionPeriod], defaulting to [FOREVER]. */
        fun fromPrefValue(value: String?): HistoryRetentionPeriod =
            entries.firstOrNull { it.prefValue == value } ?: FOREVER
    }
}

/**
 * Enforces Canover's configured history retention period across Places visits and search metadata.
 */
object CanoverHistoryRetention {
    /** Returns the exclusive upper timestamp (epoch millis) to prune, or `null` when [period] is [HistoryRetentionPeriod.FOREVER]. */
    fun cutoffTimestampMillis(
        period: HistoryRetentionPeriod,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long? =
        period.days?.let { days ->
            (nowMillis - TimeUnit.DAYS.toMillis(days.toLong())).coerceAtLeast(0L)
        }

    /** Deletes history visits and history metadata older than [period], returning `true` when pruning ran. */
    suspend fun enforce(
        historyStorage: HistoryStorage,
        metadataService: HistoryMetadataService? = null,
        period: HistoryRetentionPeriod,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val cutoff = cutoffTimestampMillis(period, nowMillis) ?: return false
        historyStorage.deleteVisitsBetween(startTime = 0L, endTime = cutoff)
        metadataService?.cleanup(olderThan = cutoff)
        return true
    }
}

/** Periodic background worker enforcing Canover's configured history retention window. */
class CanoverHistoryRetentionWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val components = applicationContext.components
        CanoverHistoryRetention.enforce(
            historyStorage = components.core.historyStorage,
            metadataService = components.core.historyMetadataService,
            period = components.settings.historyRetentionPeriod,
        )
        return Result.success()
    }

    companion object {
        internal const val UNIQUE_NAME = "org.mozilla.fenix.library.history.CanoverHistoryRetentionWorker"
        private const val REPEAT_INTERVAL_HOURS = 24L

        /** Registers the daily retention cleanup job with WorkManager if not already scheduled. */
        fun enqueue(context: Context) {
            val constraints =
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            val request =
                PeriodicWorkRequestBuilder<CanoverHistoryRetentionWorker>(
                    REPEAT_INTERVAL_HOURS,
                    TimeUnit.HOURS,
                )
                    .setConstraints(constraints)
                    .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
