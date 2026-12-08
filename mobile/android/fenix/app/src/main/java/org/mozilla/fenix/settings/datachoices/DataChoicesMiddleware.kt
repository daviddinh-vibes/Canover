/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.datachoices

import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mozilla.components.concept.engine.Engine
import mozilla.components.lib.crash.CrashReporter
import mozilla.components.lib.crash.store.CrashReportOption
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import mozilla.components.service.nimbus.NimbusApi
import org.mozilla.fenix.R
import org.mozilla.fenix.components.metrics.MetricController
import org.mozilla.fenix.components.metrics.MetricServiceType
import org.mozilla.fenix.crashes.SettingsCrashReportCache
import org.mozilla.fenix.debugsettings.gleandebugtools.DefaultGleanDebugToolsStorage
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.settings.SupportUtils
import org.mozilla.fenix.utils.Settings

internal class DataChoicesMiddleware(
    private val settings: Settings,
    private val nimbusSdk: NimbusApi,
    private val engine: Engine,
    private val metrics: MetricController,
    private val crashReporter: CrashReporter,
    private val learnMoreClicked: (sumoTopic: SupportUtils.SumoTopic) -> Unit,
    private val navController: NavController?,
    private val crashReportCache: SettingsCrashReportCache = SettingsCrashReportCache(settings),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
) : Middleware<DataChoicesState, DataChoicesAction> {

    override fun invoke(
        store: Store<DataChoicesState, DataChoicesAction>,
        next: (DataChoicesAction) -> Unit,
        action: DataChoicesAction,
    ) {
        when (action) {
            is ViewCreated -> {
                next(action)
                scope.launch {
                    store.dispatch(
                        SettingsLoaded(
                            telemetryEnabled = settings.isTelemetryEnabled,
                            usagePingEnabled = settings.isDailyUsagePingEnabled,
                            studiesEnabled = settings.isExperimentationEnabled,
                            showMeasurementDataSection = settings.hasMadeMarketingTelemetrySelection,
                            measurementDataEnabled = settings.isMarketingTelemetryEnabled,
                            crashReportOption = crashReportCache.getReportOption(),
                        )
                    )
                }
            }
            is ChoiceAction.TelemetryClicked -> {
                if (updateTelemetryChoice()) {
                    next(action)
                    store.dispatch(StudiesLoaded(settings.isExperimentationEnabled))
                }
            }
            is ChoiceAction.MeasurementDataClicked -> {
                if (updateMarketingDataChoice()) {
                    next(action)
                }
            }
            is ChoiceAction.UsagePingClicked -> {
                if (updateUsageChoice()) {
                    next(action)
                }
            }
            is ChoiceAction.StudiesClicked -> {
                next(action)
                val navAction = DataChoicesFragmentDirections.actionDataChoicesFragmentToStudiesFragment()
                navController?.nav(R.id.dataChoicesFragment, navAction)
            }
            is ChoiceAction.ReportOptionClicked -> {
                next(action)
                scope.launch {
                    updateCrashChoice(action.reportOption)
                }
            }

            LearnMore.MeasurementDataLearnMoreClicked -> {
                next(action)
                learnMoreClicked(SupportUtils.SumoTopic.MARKETING_DATA)
            }
            LearnMore.CrashLearnMoreClicked -> {
                next(action)
                learnMoreClicked(SupportUtils.SumoTopic.CRASH_REPORTS)
            }
            LearnMore.TelemetryLearnMoreClicked -> {
                next(action)
                learnMoreClicked(SupportUtils.SumoTopic.TECHNICAL_AND_INTERACTION_DATA)
            }
            LearnMore.UsagePingLearnMoreClicked -> {
                next(action)
                learnMoreClicked(SupportUtils.SumoTopic.USAGE_PING_SETTINGS)
            }
            is StudiesLoaded,
            is SettingsLoaded,
            is ChoiceAction.ScrolledToItem -> {
                next(action)
            }
        }
    }

    private fun updateMarketingDataChoice(): Boolean {
        val newValue = !settings.isMarketingTelemetryEnabled
        if (!settings.trySetMarketingTelemetryEnabled(newValue)) {
            return false
        }
        if (newValue) {
            metrics.start(MetricServiceType.Marketing)
        } else {
            metrics.stop(MetricServiceType.Marketing)
        }
        return true
    }

    private fun updateTelemetryChoice(): Boolean {
        val newValue = !settings.isTelemetryEnabled
        if (!settings.trySetTelemetryEnabled(newValue)) {
            return false
        }
        if (newValue) {
            metrics.start(MetricServiceType.Data)
            crashReporter.setTelemetryEnabled(true)
            if (!settings.hasUserDisabledExperimentation &&
                settings.trySetExperimentationEnabled(true)
            ) {
                nimbusSdk.experimentParticipation = true
            }
            engine.notifyTelemetryPrefChanged(false)
        } else {
            metrics.stop(MetricServiceType.Data)
            crashReporter.setTelemetryEnabled(false)
            settings.trySetExperimentationEnabled(false)
            nimbusSdk.experimentParticipation = false
            engine.notifyTelemetryPrefChanged(false)
        }
        // Reset experiment identifiers on both opt-in and opt-out; it's likely
        // that in future we will need to pass in the new telemetry client_id
        // to this method when the user opts back in.
        nimbusSdk.resetTelemetryIdentifiers()
        return true
    }

    private fun updateUsageChoice(): Boolean {
        val newValue = !settings.isDailyUsagePingEnabled
        if (!settings.trySetDailyUsagePingEnabled(newValue)) {
            return false
        }
        with(metrics) {
            if (newValue) {
                start(MetricServiceType.UsageReporting)
            } else {
                stop(MetricServiceType.UsageReporting)
            }
        }
        return true
    }

    private suspend fun updateCrashChoice(newValue: CrashReportOption) {
        crashReportCache.setReportOption(newValue)
        crashReporter.enabled = settings.isCrashReportingEnabled && newValue != CrashReportOption.Never
    }
}
