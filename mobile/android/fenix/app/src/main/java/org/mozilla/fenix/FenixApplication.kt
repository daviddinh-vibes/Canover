/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Build.VERSION.SDK_INT
import android.os.StrictMode
import android.os.SystemClock
import android.util.Log.INFO
import androidx.annotation.VisibleForTesting
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.content.getSystemService
import androidx.core.os.UserManagerCompat
import androidx.emoji2.text.DefaultEmojiCompatConfig
import androidx.emoji2.text.EmojiCompat
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration.Builder
import androidx.work.Configuration.Provider
import androidx.work.DelegatingWorkerFactory
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mozilla.appservices.autofill.AutofillApiException
import mozilla.components.ExperimentalAndroidComponentsApi
import mozilla.components.browser.state.action.SearchAction.SearchConfigurationAvailabilityChanged
import mozilla.components.browser.state.action.SystemAction
import mozilla.components.browser.state.state.selectedOrDefaultPrivateSearchEngine
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.browser.storage.sync.GlobalPlacesDependencyProvider
import mozilla.components.compose.base.theme.Theme
import mozilla.components.compose.base.theme.Theme.Private
import mozilla.components.concept.ai.controls.isEnabled
import mozilla.components.concept.base.crash.Breadcrumb
import mozilla.components.concept.engine.webextension.WebExtension
import mozilla.components.concept.engine.webextension.isUnsupported
import mozilla.components.concept.push.PushProcessor
import mozilla.components.feature.addons.migration.DefaultSupportedAddonsChecker
import mozilla.components.feature.addons.update.GlobalAddonDependencyProvider
import mozilla.components.feature.autofill.AutofillUseCases
import mozilla.components.feature.automotive.isAndroidAutomotiveAvailable
import mozilla.components.feature.search.ext.buildSearchUrl
import mozilla.components.feature.search.ext.waitForSelectedOrDefaultSearchEngine
import mozilla.components.lib.crash.CrashReporter
import mozilla.components.service.sync.autofill.GlobalAutofillDependencyProvider
import mozilla.components.service.sync.logins.GlobalLoginsDependencyProvider
import mozilla.components.service.sync.logins.LoginsApiException
import mozilla.components.support.AppServicesInitializer
import mozilla.components.support.AppServicesInitializer.Config as AppServicesConfig
import mozilla.components.support.base.android.DefaultPowerManagerInfoProvider
import mozilla.components.support.base.android.PowerManagerInfoProvider
import mozilla.components.support.base.ext.areNotificationsEnabledSafe
import mozilla.components.support.base.ext.isNotificationChannelEnabled
import mozilla.components.support.base.facts.register
import mozilla.components.support.base.log.Log
import mozilla.components.support.base.log.logger.Logger
import mozilla.components.support.base.log.sink.AndroidLogSink
import mozilla.components.support.ktx.android.arch.lifecycle.addObservers
import mozilla.components.support.ktx.android.content.isMainProcess
import mozilla.components.support.ktx.android.content.runOnlyInMainProcess
import mozilla.components.support.locale.LocaleManager
import mozilla.components.support.rusthttp.RustHttpConfig
import mozilla.components.support.utils.Browsers
import mozilla.components.support.utils.RunWhenReadyQueue
import mozilla.components.support.utils.logElapsedTime
import mozilla.components.support.webextensions.WebExtensionSupport
import org.mozilla.experiments.nimbus.NullVariables
import org.mozilla.fenix.autofill.AutofillService
import org.mozilla.fenix.crashes.DeveloperCrashReport
import org.mozilla.fenix.components.Components
import org.mozilla.fenix.components.Core
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.ext.application
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.isCustomEngine
import org.mozilla.fenix.ext.isKnownSearchDomain
import org.mozilla.fenix.home.collections.migration.CollectionsToTabGroupsMigrationWorker
import org.mozilla.fenix.home.topsites.getTopSitesConfig
import org.mozilla.fenix.library.history.CanoverHistoryRetention
import org.mozilla.fenix.library.history.CanoverHistoryRetentionWorker
import org.mozilla.fenix.lifecycle.PowerSaveModeFeature
import org.mozilla.fenix.lifecycle.StoreLifecycleObserver
import org.mozilla.fenix.lifecycle.VisibilityLifecycleObserver
import org.mozilla.fenix.nimbus.FxNimbus
import org.mozilla.fenix.onboarding.MARKETING_CHANNEL_ID
import org.mozilla.fenix.onboarding.reconcileOnboardingCompletionState
import org.mozilla.fenix.perf.MarkersActivityLifecycleCallbacks
import org.mozilla.fenix.perf.ProfilerMarkerFactProcessor
import org.mozilla.fenix.perf.StartupTimeline
import org.mozilla.fenix.perf.runBlockingIncrement
import org.mozilla.fenix.privacyreport.PrivacyReportWorkerFactory
import org.mozilla.fenix.push.WebPushEngineIntegration
import org.mozilla.fenix.session.VisibilityLifecycleCallback
import org.mozilla.fenix.settings.doh.DefaultDohSettingsProvider
import org.mozilla.fenix.settings.doh.DohSettingsProvider
import org.mozilla.fenix.startupCrash.StartupCrashActivity
import org.mozilla.fenix.theme.ThemeProvider
import org.mozilla.fenix.utils.Settings
import org.mozilla.fenix.utils.isLargeScreenSize
import org.mozilla.fenix.wallpapers.Wallpaper
import org.mozilla.fenix.widget.SearchWidgets
import org.mozilla.fenix.widget.glance.SearchBarWidgetPreviews

private const val RAM_THRESHOLD_MEGABYTES = 1024
private const val BYTES_TO_MEGABYTES_CONVERSION = 1024.0 * 1024.0

/**
 * The main application class for Fenix. Records data to measure initialization performance. Installs [CrashReporter],
 * initializes [Glean] in fenix builds and setup [Megazord] in the main process.
 */
@Suppress("Registered", "TooManyFunctions", "LargeClass")
open class FenixApplication : Application(), Provider, ThemeProvider {
    init {
        // [TIMER] Record startup timestamp as early as reasonable with some degree of consistency.
        //
        // Measured after:
        //  - Static class initializers
        //  - Kotlin companion-object-init blocks
        //
        // but before:
        //  - ContentProvider initialization
        //  - Application.onCreate
        //
        StartupTimeline.onApplicationInit()
    }

    private val logger = Logger("FenixApplication")

    /**
     * A [CoroutineScope] tied to the application's lifecycle.
     *
     * This scope is used for launching long-running or global asynchronous tasks that should survive the destruction of
     * individual activities. It uses [Dispatchers.Main] as the default dispatcher and a [SupervisorJob] to ensure that
     * a failure in one child coroutine does not cancel others.
     */
    private val applicationScope: CoroutineScope =
        CoroutineScope(
            SupervisorJob() +
                Dispatchers.Main +
                CoroutineExceptionHandler { _, throwable ->
                    logger.error("ApplicationScope: Unhandled error: ${throwable.message}", throwable)
                }
        )

    open val components by lazy { Components(this, applicationScope) }

    /** Whether [FirefoxTheme] should resolve Canover runtime theme preferences from [components]. */
    internal open val useRuntimeThemeSettings: Boolean
        get() = true

    var visibilityLifecycleCallback: VisibilityLifecycleCallback? = null
        private set

    protected val ioDispatcher = Dispatchers.IO

    override fun onCreate() {
        super.onCreate()
        initializeFenixProcess()
    }

    override fun attachBaseContext(base: Context) {
        // Sets the locale information. Other threads do not have locale aware needs
        if (base.isMainProcess()) {
            val localeAwareContext = LocaleManager.onAttachBaseContext(base)
            super.attachBaseContext(localeAwareContext)
        } else {
            super.attachBaseContext(base)
        }
    }

    /**
     * Process-level initialization for Fenix and its services. Sets up required native subsystems such as Nimbus, Glean
     * and Gecko. Note that Robolectric tests override this with an empty implementation that skips this initialization.
     */
    protected open fun initializeFenixProcess() {
        Log.addSink(FenixLogSink(logsDebug = Config.channel.isDebug, AndroidLogSink()))

        CrashReporter.registerDeferredInitializer(::setupCrashReporting)

        runOnlyInMainProcess {
            // Start loading the SharedPreferences file from disk on a background thread immediately.
            applicationScope.launch(IO) {
                applicationContext.getSharedPreferences(Settings.FENIX_PREFERENCES, MODE_PRIVATE)
            }

            // Allow overriding secret settings with values specified in `local.properties` at build time.
            // This allows developers to opt-in to a set of features for their own workflow.
            // Only debug build variants populate this BuildConfig value.
            if (BuildConfig.SECRET_SETTINGS_OVERRIDES.isNotBlank()) {
                applySecretSettingsOverrides(applicationContext)
            }

            // Initialization is split into two phases based on if libmegazord is fully initialized.
            setupEarlyMain()
            setupPostMegazord()
        }
    }

    /**
     * Applies the secret-settings overrides from [BuildConfig.SECRET_SETTINGS_OVERRIDES]. Each entry is a `<preference
     * key>=<true|false>` pair joined by `;` that forces a secret setting to a fixed value on startup so it does not
     * have to be toggled manually in the UI.
     */
    private fun applySecretSettingsOverrides(context: Context) {
        context.getSharedPreferences(Settings.FENIX_PREFERENCES, MODE_PRIVATE).edit {
            BuildConfig.SECRET_SETTINGS_OVERRIDES.split(";").forEach { entry ->
                val parts = entry.split("=").map { it.trim() }
                if (parts.size != 2) {
                    logger.warn("Ignoring malformed secret setting override: $entry")
                    return@forEach
                }

                val (rawKey, rawValue) = parts
                val value =
                    rawValue.toBooleanStrictOrNull()
                        ?: run {
                            logger.warn("Ignoring secret setting override with non-boolean value: $entry")
                            return@forEach
                        }
                putBoolean(rawKey, value)
            }
        }
    }

    private fun setupEarlyMain() {
        setupCrashReporting()

        // Debug builds: notify the owner's Mac over adb for every fatal crash, wrapping the normal
        // handler chain so the lib/crash flow (recording, startup-crash dialog) is unchanged.
        DeveloperCrashReport.installGlobalHandler()

        setupMegazordInitial()

        initializeNimbus()

        ProfilerMarkerFactProcessor.create { components.core.engine.profiler }.register()

        applicationScope.launch {
            initializeEmojiCompat()
        }

        components.core.engine
        components.core.store

        val megazordDeferred = setupMegazordNetwork()

        setDayNightTheme()
        // Violations stay detected and logged, but a debug StrictMode policy must not kill the app:
        // intentional disk reads in startup paths (Flex prefs, profiler time) are legitimate and
        // several Android versions flag them, which crash-looped debug builds during verification.
        components.strictMode.enableStrictMode(false)

        initializeWebExtensionSupport()

        // Make sure to call this function before registering a storage worker
        // (e.g. components.core.historyStorage.registerStorageMaintenanceWorker())
        // as the storage maintenance worker needs a places storage globally when
        // it is needed while the app is not running and WorkManager wakes up the app
        // for the periodic task.
        GlobalPlacesDependencyProvider.initialize(components.core.historyStorage)
        GlobalLoginsDependencyProvider.initialize(lazy { components.core.passwordsStorage })
        GlobalAutofillDependencyProvider.initialize(lazy { components.core.autofillStorage })

        // Cancel scheduled downloads left by older installs; Canover does not fetch Remote Settings.
        components.remoteSettingsSyncScheduler.unregisterForSync()

        restoreBrowserState()
        restoreDownloads()
        restoreMessaging()

        maybeReconcileOnboardingCompletionState()

        // [IMPORTANT] Don't progress further until application-services is actually ready to go.
        // This makes it easier to reason about behaviour and avoids issues in the Rust code.
        runBlockingIncrement { megazordDeferred.await() }
    }

    /**
     * The remainder of main-process initialization happens here now that we have ensured the application-services
     * initialization is completed. This also queues a bunch of follow-up work to the visualCompletenessQueue that will
     * be run after the Activity has started rendering.
     */
    private fun setupPostMegazord() {
        setupLeakCanary()

        setupPush()

        maybeSetupIPProtection()


        visibilityLifecycleCallback = VisibilityLifecycleCallback(getSystemService())
        registerActivityLifecycleCallbacks(visibilityLifecycleCallback)
        registerActivityLifecycleCallbacks(MarkersActivityLifecycleCallbacks(components.core.engine))

        components.appStartReasonProvider.registerInAppOnCreate(this)
        components.startupActivityLog.registerInAppOnCreate(this)
        components.appLinkIntentLaunchTypeProvider.registerInAppOnCreate(this)

        initVisualCompletenessQueueAndQueueTasks()

        ProcessLifecycleOwner.get()
            .lifecycle
            .addObservers(
                StoreLifecycleObserver(
                    appStore = components.appStore,
                    browserStore = components.core.store,
                ),
                VisibilityLifecycleObserver(),
                PowerSaveModeFeature(
                    context = applicationContext,
                    appStore = components.appStore,
                    settings = components.settings,
                ),
            )

        CoroutineScope(IO).launch {
            components.useCases.wallpaperUseCases.fetchCurrentWallpaperUseCase.invoke()
        }

        components.tabDataCoordinator.initialize()
    }

    private fun restoreBrowserState() = applicationScope.launch {
        val store = components.core.store
        val sessionStorage = components.core.sessionStorage

        components.useCases.tabsUseCases.restore(sessionStorage, components.settings.getTabTimeout())

        // Now that we have restored our previous state (if there's one) let's setup auto saving the state while
        // the app is used.
        sessionStorage
            .autoSave(store)
            .periodicallyInForeground(interval = 30, unit = TimeUnit.SECONDS)
            .whenGoingToBackground()
            .whenSessionsChange()
    }

    private fun restoreDownloads() {
        components.useCases.downloadUseCases.restoreDownloads()
    }

    private fun initVisualCompletenessQueueAndQueueTasks() {
        val queue = components.performance.visualCompletenessQueue

        // We init these items in the visual completeness queue to avoid them initing in the critical
        // startup path, before the UI finishes drawing (i.e. visual completeness).
        queueInitStorageAndServices(queue)
        queueMenuCustomizationWarmUp(queue)
        queueEngineWarmup(queue)
        queueIncrementNumberOfAppLaunches(queue)
        queueRestoreLocale(queue)
        queueStorageMaintenance(queue)
        queueIntegrityClientWarmUp(queue)
        queueDownloadWallpapers(queue)
        queueUpdateAutofillServiceState(queue)
        queuePublishSearchBarWidgetPreviews(queue)

    }

    private inline fun runOnVisualCompleteness(
        queue: RunWhenReadyQueue,
        crossinline block: () -> Unit,
    ) {
        queue.runIfReadyOrQueue { block() }
    }

    private fun queueInitStorageAndServices(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            applicationScope.launch(ioDispatcher) {
                logger.info("Running post-visual completeness tasks...")
                logElapsedTime(logger, "Storage initialization") {
                    components.core.historyStorage.warmUp()
                    components.core.bookmarksStorage.warmUp()
                    components.core.passwordsStorage.warmUp()
                    components.core.autofillStorage.warmUp()

                    // Populate the top site cache to improve initial load experience
                    // of the home fragment when the app is launched to a tab. The actual
                    // database call is not expensive. However, the additional context
                    // switches delay rendering top sites when the cache is empty, which
                    // we can prevent with this.
                    val topSitesConfig =
                        getTopSitesConfig(settings = components.settings, store = components.core.store).invoke()
                    components.core.topSitesStorage.getTopSites(
                        targetSitesCount = topSitesConfig.targetSitesCount,
                        frecencyConfig = topSitesConfig.frecencyConfig,
                        providerConfig = topSitesConfig.providerConfig,
                    )

                    // This service uses `historyStorage`, and so we can only touch it when we know
                    // it's safe to touch `historyStorage. By 'safe', we mainly mean that underlying
                    // places library will be able to load, which requires first running Megazord.init().
                    // The visual completeness tasks are scheduled after the Megazord.init() call.
                    components.core.historyMetadataService.cleanup(historyMetadataCleanupCutoff())
                    CanoverHistoryRetention.enforce(
                        historyStorage = components.core.historyStorage,
                        metadataService = components.core.historyMetadataService,
                        period = components.settings.historyRetentionPeriod,
                    )

                }

                components.core.fileUploadsDirCleaner.cleanUploadsDirectory()
                components.settings.deletePocketDatabaseIfNeeded()
                components.settings.deleteReportSiteDomainsDataStoreIfNeeded()

                CollectionsToTabGroupsMigrationWorker.enqueueIfNeeded(
                    context = this@FenixApplication,
                    collectionsMigrationRepository = components.collectionsMigrationRepository,
                )
            }
            // Account manager initialization needs to happen on the main thread.
            applicationScope.launch {
                logElapsedTime(logger, "Kicking-off account manager") {
                    components.backgroundServices.accountManager
                }

                // Start Relay feature to monitor account state throughout the app lifecycle.
                // Note: This feature monitors FxA account changes and runs regardless of user
                // settings; UI components check settings before actually using Relay functionality.
                logElapsedTime(logger, "Starting Relay feature integration") {
                    components.relayFeatureIntegration.start()
                }
            }
        }

    private fun queueEngineWarmup(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            applicationScope.launch {
                components.core.engine.warmUp()
            }
        }

    private fun queueIncrementNumberOfAppLaunches(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            applicationScope.launch(ioDispatcher) {
                components.settings.numberOfAppLaunches += 1
            }
        }

    private fun queueRestoreLocale(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            applicationScope.launch(ioDispatcher) {
                components.useCases.localeUseCases.restore()
            }
        }

    private fun queueUpdateAutofillServiceState(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            applicationScope.launch(ioDispatcher) {
                updateAutofillServiceState()
            }
        }

    private fun queuePublishSearchBarWidgetPreviews(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            applicationScope.launch(ioDispatcher) {
                SearchBarWidgetPreviews.publishIfNeeded(this@FenixApplication)
            }
        }

    private fun queueStorageMaintenance(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            // Make sure GlobalPlacesDependencyProvider.initialize(components.core.historyStorage)
            // is called before this call. When app is not running and WorkManager wakes up
            // the app for the periodic task, it will require a globally provided places storage
            // to run the maintenance on.
            components.core.historyStorage.registerStorageMaintenanceWorker()
            CanoverHistoryRetentionWorker.enqueue(applicationContext)
            components.core.passwordsStorage.registerStorageMaintenanceWorker()
            components.core.autofillStorage.registerStorageMaintenanceWorker()
        }

    private fun queueIntegrityClientWarmUp(queue: RunWhenReadyQueue) {
        // We want to avoid shipping this warmup into UI test builds to reduce quota impact, especially given
        // that the Integrity verdicts will always fail anyway.
        if (!BuildConfig.TELEMETRY) {
            return
        }
        runOnVisualCompleteness(queue) {
            applicationScope.launch(ioDispatcher) {
                components.integrityClient.warmUp()
            }
        }
    }

    private fun queueDownloadWallpapers(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            downloadWallpapers()
        }

    private fun queueMenuCustomizationWarmUp(queue: RunWhenReadyQueue) =
        runOnVisualCompleteness(queue) {
            if (components.settings.isMenuCustomizationScreenEnabled) {
                components.menuCustomizationRepository.warmUp()
            }
        }

    /**
     * Sets up LeakCanary based on different build variant implementations.
     *
     * Only [ReleaseChannel.Debug] activates LeakCanary. Other variants are no-op.
     */
    protected open fun setupLeakCanary() {
        // The specific LeakCanarySetup implementation used will be determined based on build variant.
        (LeakCanarySetup as LeakCanarySetupInterface).setup(application = application, components = components)
    }

    /**
     * Updates LeakCanary based on different build variant implementations.
     *
     * Only [ReleaseChannel.Debug] updates LeakCanary. Other variants are no-op.
     */
    open fun updateLeakCanaryState(isEnabled: Boolean) {
        // The specific LeakCanarySetup implementation used will be determined based on build variant.
        (LeakCanarySetup as LeakCanarySetupInterface).updateState(isEnabled = isEnabled, components = components)
    }

    private fun setupPush() {
        // Sets the PushFeature as the singleton instance for push messages to go to.
        // We need the push feature setup here to deliver messages in the case where the service
        // starts up the app first.
        components.push.feature?.let {
            logger.info("AutoPushFeature is configured, initializing it...")

            // Install the AutoPush singleton to receive messages.
            PushProcessor.install(it)

            WebPushEngineIntegration(components.core.engine, it).start()

            // Initialize the service. This could potentially be done in a coroutine in the future.
            it.initialize()
        }
    }

    private fun maybeSetupIPProtection() {
        components.ipProtection.initialize()
    }

    /**
     * Registers or unregisters [AutofillService] so the application is only offered as an Android autofill service on
     * devices where autofill is supported. The component enabled state is persisted by the system across application
     * updates, so it has to be restored when autofill becomes supported again. Third party autofill services are
     * unaffected.
     */
    private fun updateAutofillServiceState() {
        val service = ComponentName(this, AutofillService::class.java)
        val state =
            if (components.settings.isAutofillSupported) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }

        if (packageManager.getComponentEnabledSetting(service) != state) {
            packageManager.setComponentEnabledSetting(service, state, PackageManager.DONT_KILL_APP)
        }
    }

    private fun setupCrashReporting(): CrashReporter {
        return components.analytics.crashReporter.install(this, ::handleCaughtException)
    }

    private fun handleCaughtException() {
        if (isMainProcess() && !components.performance.visualCompletenessQueue.isReady()) {
            val intent = Intent(applicationContext, StartupCrashActivity::class.java)

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            applicationContext.startActivity(intent)
        }
    }

    private fun initializeNimbus() {
        // Canover disables the Nimbus SDK (NimbusDisabled), so nothing in the SDK setup path initializes the context
        // used by the FML-generated feature accessors. Set it here so string-holding accessors (in-app messaging,
        // SentFromFirefox share text, …) resolve against the app context and return FML defaults instead of crashing.
        NullVariables.instance.setContext(this)
        // This lazily constructs the Nimbus object…
        val nimbus = components.nimbus.sdk
        // … which we then can populate the feature configuration.
        FxNimbus.initialize { nimbus }
    }

    /**
     * Initiate Megazord sequence! Megazord Battle Mode!
     *
     * The application-services combined libraries are known as the "megazord". We use the default `full` megazord - it
     * contains everything that fenix needs, and (currently) nothing more.
     *
     * Documentation on what megazords are, and why they're needed:
     * - https://github.com/mozilla/application-services/blob/main/docs/design/megazords.md
     * - https://mozilla.github.io/application-services/book/design/megazords.html
     *
     * This is the initialization of the megazord without setting up networking, i.e. needing the engine for networking.
     * This should do the minimum work necessary as it is done on the main thread, early in the app startup sequence.
     */
    private fun setupMegazordInitial() {
        // Rust components must be initialized at the very beginning, before any other Rust call, ...
        AppServicesInitializer.init(AppServicesConfig(components.analytics.crashReporter))
    }

    private fun setupMegazordNetwork(): Deferred<Unit> {
        return applicationScope.async(ioDispatcher) {
            if (Config.channel.isDebug) {
                RustHttpConfig.allowEmulatorLoopback()
            }
            RustHttpConfig.setClient(lazy { components.core.client })
        }
    }

    @VisibleForTesting
    internal fun restoreMessaging() {
        if (components.settings.isExperimentationEnabled) {
            components.appStore.dispatch(AppAction.MessagingAction.Restore)
        }
    }

    /**
     * Reconciles onboarding completion state for users who have already completed initial onboarding.
     *
     * The userHasBeenOnboarded check remains outside [reconcileOnboardingCompletionState] for now. Follow-up work will
     * consolidate onboarding-completion checks into a single API.
     *
     * This must run on the main thread to preserve deterministic ordering. Dispatching it to `ioDispatcher` could race
     * with timestamp reads and writes performed by `ContinuousOnboardingFeature` and the review prompt's
     * `continuousOnboardingInProgress` gate. See
     * [the Phabricator discussion](https://phabricator.services.mozilla.com/D326554#inline-1746839) for details.
     */
    fun maybeReconcileOnboardingCompletionState() {
        if (
            components.settings.migrateOnboardingStateFeatureEnabled &&
                components.fenixOnboarding.userHasBeenOnboarded()
        ) {
            components.settings.reconcileOnboardingCompletionState()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)

        // Additional logging and breadcrumb to debug memory issues:
        // https://github.com/mozilla-mobile/fenix/issues/12731

        logger.info("onTrimMemory(), level=$level, main=${isMainProcess()}")

        runOnlyInMainProcess {
            components.analytics.crashReporter.recordCrashBreadcrumb(
                Breadcrumb(
                    category = "Memory",
                    message = "onTrimMemory()",
                    data =
                        mapOf(
                            "level" to level.toString(),
                            "main" to isMainProcess().toString(),
                        ),
                    level = Breadcrumb.Level.INFO,
                )
            )

            components.core.icons.onTrimMemory(level)
            components.core.store.dispatch(SystemAction.LowMemoryAction(level))
        }
    }

    private fun setDayNightTheme() {
        val settings = components.settings
        when {
            settings.shouldUseSepiaDarkerTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            settings.shouldUseSepiaTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            settings.shouldUseAquaTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            settings.shouldUseAstroStardustTheme ||
                settings.shouldUseSilverPurpleTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            settings.shouldUseLightTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            settings.shouldUseAquaDarkTheme ||
                settings.shouldUseMidnightTheme ||
                settings.shouldUseVelvetTheme ||
                settings.shouldUseMossTheme ||
                settings.shouldUseDarkTheme ||
                settings.shouldUseOledTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            }
            SDK_INT < Build.VERSION_CODES.P && settings.shouldUseAutoBatteryTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY)
            }
            SDK_INT >= Build.VERSION_CODES.P && settings.shouldFollowDeviceTheme -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
            // First run of app no default set, set the default to Follow System for 28+ and Normal Mode otherwise
            else -> {
                if (SDK_INT >= Build.VERSION_CODES.P) {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                    settings.shouldFollowDeviceTheme = true
                } else {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                    settings.shouldUseLightTheme = true
                }
            }
        }
    }

    @VisibleForTesting
    internal fun setupRefreshingSearchEngines(
        updatedCollections: List<String>,
        browserStore: BrowserStore = components.core.store,
    ) {
        val searchRelatedCollections =
            listOf("search-config-v2", "search-config-overrides-v2", "search-config-icons")
        if (searchRelatedCollections.any { it in updatedCollections }) {
            browserStore.dispatch(SearchConfigurationAvailabilityChanged(true))
        }
    }

    private fun initializeWebExtensionSupport() {
        try {
            GlobalAddonDependencyProvider.initialize(
                components.addonManager,
                components.addonUpdater,
                onCrash = { exception ->
                    components.analytics.crashReporter.submitCaughtException(exception)
                },
            )
            WebExtensionSupport.initialize(
                components.core.engine,
                components.core.store,
                isInPrivateBrowsingMode = { components.appStore.state.mode.isPrivate },
                onNewTabOverride = { _, engineSession, url, selected, isPrivate ->
                    components.useCases.tabsUseCases.addTab(
                        url = url,
                        selectTab = selected,
                        engineSession = engineSession,
                        private = isPrivate,
                    )
                },
                onCloseTabOverride = { _, sessionId ->
                    components.useCases.tabsUseCases.removeTab(sessionId)
                },
                onSelectTabOverride = { _, sessionId ->
                    components.useCases.tabsUseCases.selectTab(sessionId)
                },
                onExtensionsLoaded = { extensions ->
                    components.addonUpdater.registerForFutureUpdates(extensions)
                    subscribeForNewAddonsIfNeeded(components.supportedAddonsChecker, extensions)
                },
                onUpdatePermissionRequest = components.addonUpdater::onUpdatePermissionRequest,
            )
        } catch (e: UnsupportedOperationException) {
            logger.error("Failed to initialize web extension support", e)
        }
    }

    @VisibleForTesting
    internal fun subscribeForNewAddonsIfNeeded(
        checker: DefaultSupportedAddonsChecker,
        installedExtensions: List<WebExtension>,
    ) {
        val hasUnsupportedAddons = installedExtensions.any { it.isUnsupported() }
        if (hasUnsupportedAddons) {
            checker.registerForChecks()
        } else {
            // As checks are a persistent subscriptions, we have to make sure
            // we remove any previous subscriptions.
            checker.unregisterForChecks()
        }
    }

    @VisibleForTesting
    internal val deviceTotalRAM: Long by lazy {
        ActivityManager.MemoryInfo().let { info ->
            (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
            if (SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) info.advertisedMem else info.totalMem
        }
    }

    private fun deviceRamApproxMegabytes(): Long = deviceTotalRAM.toRoundedMegabytes()

    private fun Long.toRoundedMegabytes(): Long = (this / BYTES_TO_MEGABYTES_CONVERSION).roundToLong()

    internal val isDeviceRamAboveThreshold by lazy {
        deviceRamApproxMegabytes() > RAM_THRESHOLD_MEGABYTES
    }

    override fun onConfigurationChanged(config: android.content.res.Configuration) {
        if (isMainProcess()) {
            // We can only do this on the main process as resetAfter will access components.core, which
            // will initialize the engine and create an additional GeckoRuntime from the Gecko
            // child process, causing a crash.

            // There's a strict mode violation in A-Cs LocaleManager which
            // reads from shared prefs: Bug 1793169
            components.strictMode.allowViolation(StrictMode::allowThreadDiskReads) {
                super.onConfigurationChanged(config)
                // Update locale on main process
                LocaleManager.onConfigurationChanged(this)
            }
        } else {
            super.onConfigurationChanged(config)
        }
    }

    override val workManagerConfiguration
        get() =
            Builder()
                .setMinimumLoggingLevel(INFO)
                .setInitializationExceptionHandler { throwable ->
                    if (UserManagerCompat.isUserUnlocked(this)) {
                        throw throwable
                    }
                }
                .setWorkerFactory(
                    DelegatingWorkerFactory().apply {
                        addFactory(
                            PrivacyReportWorkerFactory(
                                settings = components.settings,
                                trackingProtectionUseCases = components.useCases.trackingProtectionUseCases,
                                notificationsDelegate = components.notificationsDelegate,
                            )
                        )
                    }
                )
                .build()

    /**
     * Triggers the initialization of wallpapers by downloading any necessary assets. This is typically called during
     * the application startup sequence once visual completeness is reached.
     */
    open fun downloadWallpapers() {
        applicationScope.launch {
            components.useCases.wallpaperUseCases.initialize()
        }
    }

    @Composable
    override fun provideTheme(): Theme {
        return if (components.appStore.state.mode.isPrivate) {
            Private
        } else {
            components.settings.baseTheme.acornTheme
        }
    }

    /**
     * Initializes EmojiCompat manually on a background thread.
     *
     * By initializing manually, we avoid the startup penalty associated with the default EmojiCompat initializer's
     * ContentProvider. [DefaultEmojiCompatConfig] is used to automatically find a compatible font provider (such as
     * Google Play Services).
     *
     * @param dispatcher The [CoroutineDispatcher] on which the initialization will occur. Defaults to [ioDispatcher].
     */
    private suspend fun initializeEmojiCompat(dispatcher: CoroutineDispatcher = ioDispatcher) {
        if (SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) return

        withContext(dispatcher) {
            // If the device has no compatible provider (e.g. no Play Services), config will be null.
            val config = DefaultEmojiCompatConfig.create(applicationContext) ?: return@withContext

            config.setReplaceAll(true)

            config.registerInitCallback(
                object : EmojiCompat.InitCallback() {
                    override fun onInitialized() {
                        Log.log(
                            tag = "EmojiCompat",
                            message = "EmojiCompat initialization completed",
                        )
                    }

                    override fun onFailed(throwable: Throwable?) {
                        Log.log(
                            tag = "EmojiCompat",
                            throwable = throwable,
                            message = "EmojiCompat initialization failed",
                        )
                    }
                }
            )

            EmojiCompat.init(config)
        }
    }
}

/** Returns the cutoff timestamp (in milliseconds) before which history metadata should be cleaned up. */
internal fun historyMetadataCleanupCutoff(now: Long = System.currentTimeMillis()): Long =
    now - Core.HISTORY_METADATA_MAX_AGE_IN_MS
