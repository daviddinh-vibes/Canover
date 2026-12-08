/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components.metrics

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import mozilla.components.lib.installation.blockstore.InstallBlockStore

/** Telemetry installation worker is permanently disabled in Canover. */
class InstallationWorker
@JvmOverloads
constructor(
    context: Context,
    workerParameters: WorkerParameters,
    private val blockStore: InstallBlockStore = InstallBlockStore.create(context),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CoroutineWorker(context, workerParameters) {
    override suspend fun doWork(): Result = Result.success()
}
