/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import android.content.Context
import android.os.Build
import androidx.annotation.VisibleForTesting
import androidx.annotation.VisibleForTesting.Companion.PRIVATE
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import mozilla.components.concept.sync.AccountObserver
import mozilla.components.concept.sync.DeviceConfig
import mozilla.components.concept.sync.DeviceType
import mozilla.components.concept.sync.OAuthAccount
import mozilla.components.feature.accounts.FxaCapability
import mozilla.components.lib.crash.CrashReporter
import mozilla.components.service.fxa.ServerConfig
import mozilla.components.service.fxa.manager.FxaAccountManager
import mozilla.components.support.utils.RunWhenReadyQueue
import org.mozilla.fenix.Config
import org.mozilla.fenix.R
import org.mozilla.fenix.perf.StrictModeManager

/**
 * Component group for background services. These are the components that need to be accessed from within a background
 * worker.
 */
@Suppress("LongParameterList")
class BackgroundServices(
    private val context: Context,
    crashReporter: CrashReporter,
    strictMode: StrictModeManager,
) {
    // Allows executing tasks which depend on the account manager, but do not need to eagerly initialize it.
    val accountManagerAvailableQueue = RunWhenReadyQueue()

    fun defaultDeviceName(context: Context): String =
        context.getString(
            R.string.default_device_name_2,
            context.getString(R.string.app_name),
            Build.MANUFACTURER,
            Build.MODEL,
        )

    val serverConfig = FxaServer.config(context)
    private val deviceConfig =
        DeviceConfig(
            name = defaultDeviceName(context),
            type = DeviceType.MOBILE,
            // NB: flipping this flag back and worth is currently not well supported and may need hand-holding.
            // Consult with the android-components peers before changing.
            // See https://github.com/mozilla/application-services/issues/1308
            capabilities = emptySet(),
            // Enable encryption for account state on supported API levels (23+).
            // Just on Nightly and local builds for now.
            // Enabling this for all channels is tracked in https://github.com/mozilla-mobile/fenix/issues/6704
            secureStateAtRest = Config.channel.isNightlyOrDebug,
        )

    val accountAbnormalities = AccountAbnormalities(context, crashReporter, strictMode)

    val fxaCapabilities: Set<FxaCapability> = emptySet()

    val accountManager by lazy {
        makeAccountManager(context, serverConfig, deviceConfig, crashReporter)
    }

    @VisibleForTesting(otherwise = PRIVATE)
    fun makeAccountManager(
        context: Context,
        serverConfig: ServerConfig,
        deviceConfig: DeviceConfig,
        crashReporter: CrashReporter?,
    ) =
        FxaAccountManager(
                context,
                serverConfig,
                deviceConfig,
                null,
                emptySet(),
                crashReporter,
            )
            .also { accountManager ->
                // Register an "abnormal fxa behaviour" middleware to keep track of events such as
                // unexpected logouts.
                accountManager.register(accountAbnormalities)

                accountManager.register(AccountManagerReadyObserver(accountManagerAvailableQueue))

                MainScope().launch {
                    accountManager.start()
                }
            }

}

private class AccountManagerReadyObserver(private val accountManagerAvailableQueue: RunWhenReadyQueue) :
    AccountObserver {
    override fun onReady(authenticatedAccount: OAuthAccount?) {
        accountManagerAvailableQueue.ready()
    }
}
