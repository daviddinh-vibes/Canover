/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import mozilla.components.lib.crash.CrashReporter
import mozilla.components.lib.crash.store.CrashReportOption
import mozilla.components.lib.crash.runtimetagproviders.BuildRuntimeTagProvider
import mozilla.components.lib.crash.runtimetagproviders.EnvironmentRuntimeProvider
import mozilla.components.lib.crash.runtimetagproviders.ExperimentDataRuntimeTagProvider
import mozilla.components.lib.crash.runtimetagproviders.VersionInfoProvider
import mozilla.components.lib.crash.service.CrashReporterService
import mozilla.components.support.utils.Browsers
import mozilla.components.support.utils.BuildMetadata
import mozilla.components.support.utils.RunWhenReadyQueue
import mozilla.components.support.utils.ext.packageManagerCompatHelper
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.components.metrics.DefaultMetricsStorage
import org.mozilla.fenix.components.metrics.MetricController
import org.mozilla.fenix.components.metrics.MetricsStorage
import org.mozilla.fenix.crashes.CrashFactCollector
import org.mozilla.fenix.crashes.CrashLogStore
import org.mozilla.fenix.crashes.NimbusExperimentDataProvider
import org.mozilla.fenix.crashes.ReleaseRuntimeTagProvider
import org.mozilla.fenix.crashes.crashReportOption
import org.mozilla.fenix.utils.Settings

/** Component group for all functionality related to analytics e.g. crash reporting and telemetry. */
class Analytics(
    private val context: Context,
    private val settings: Settings,
    private val nimbusComponents: NimbusComponents,
    private val runWhenReadyQueue: RunWhenReadyQueue,
    val buildMetadata: BuildMetadata,
) {
    val crashReporter: CrashReporter by lazy {
        // Canover B-lite crash reporting (audit decision S-07): the only service is the local
        // CrashLogStore; upstream's Socorro, Sentry and Glean services are removed so nothing
        // uploads anywhere. No crash prompt either - crashes are recorded silently and stay
        // export-only via Extra settings.
        val services =
            listOf<CrashReporterService>(
                CrashLogStore(
                    context = context,
                    isEnabled = {
                        settings.isCrashReportingEnabled && settings.crashReportOption() != CrashReportOption.Never
                    },
                ),
            )

        val intent =
            Intent(context, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val crashReportingIntentFlags =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0 // No flags. Default behavior.
            }
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                intent,
                crashReportingIntentFlags,
            )

        CrashReporter(
            context = context,
            services = services,
            telemetryServices = emptyList(),
            shouldPrompt = CrashReporter.Prompt.NEVER,
            promptConfiguration =
                CrashReporter.PromptConfiguration(
                    appName = context.getString(R.string.app_name),
                    organizationName = context.getString(R.string.app_name),
                ),
            // Debug builds always intercept crashes so the owner's Mac receives the minimal
            // developer report (DeveloperCrashReport) for every fatal; on-device file logging
            // below still follows the user's opt-in choice. Release builds: opt-in only.
            enabled =
                org.mozilla.fenix.BuildConfig.DEBUG ||
                    (settings.isCrashReportingEnabled && settings.crashReportOption() != CrashReportOption.Never),
            nonFatalCrashIntent = pendingIntent,
            // Always route fatal/non-fatal reports directly to local CrashLogStore regardless
            // of any legacy CrashReportOption preference value.
            useLegacyReporting = true,
            runtimeTagProviders =
                listOf(
                    ReleaseRuntimeTagProvider(),
                    BuildRuntimeTagProvider(context.versionInfoProvider),
                    EnvironmentRuntimeProvider(),
                    ExperimentDataRuntimeTagProvider(
                        NimbusExperimentDataProvider(getEnrollments = nimbusComponents::getEnrollmentsForCrashReporter)
                    ),
                ),
        )
    }

    val crashFactCollector: CrashFactCollector by lazy {
        CrashFactCollector(crashReporter)
    }

    val metricsStorage: MetricsStorage by lazy {
        DefaultMetricsStorage(
            context = context,
            settings = settings,
            checkDefaultBrowser = { Browsers.isDefaultBrowser(context) },
        )
    }

    val metrics: MetricController by lazy {
        MetricController.create(
            emptyList(),
            isDataTelemetryEnabled = { false },
            isMarketingDataTelemetryEnabled = { false },
            isUsageTelemetryEnabled = { false },
            settings,
        )
    }
}

private val Context.versionInfoProvider: VersionInfoProvider
    get() {
        val packageInfo =
            applicationContext.packageManagerCompatHelper.getPackageInfoCompat(
                applicationContext.packageName,
                0,
            )
        return VersionInfoProvider.fromPackageInfo(packageInfo)
    }
