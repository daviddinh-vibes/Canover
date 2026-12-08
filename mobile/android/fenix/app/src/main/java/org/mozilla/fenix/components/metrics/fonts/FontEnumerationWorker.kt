/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components.metrics.fonts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Telemetry font enumeration worker is permanently disabled in Canover. */
class FontEnumerationWorker(
    context: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(context, workerParameters) {
    override suspend fun doWork(): Result = Result.success()

    companion object {
        fun sendActivatedSignalIfNeeded(context: Context) = Unit

        const val DESIRED_SUBMISSIONS_NUMBER: Int = 4
    }
}
