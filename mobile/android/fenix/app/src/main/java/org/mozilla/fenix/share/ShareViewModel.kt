/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.share

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mozilla.components.feature.share.RecentAppsStorage
import org.mozilla.fenix.share.listadapters.AppShareOption

/**
 * [androidx.lifecycle.ViewModel] responsible for managing the data required for the Share functionality.
 *
 * This class handles the logic for:
 * - Fetching and filtering the list of installed applications that can handle share intents.
 * - Managing "recent apps" storage to provide quick-access share targets.
 *
 * @param recentAppsStorage Storage for keeping track of frequently used share targets.
 * @param ioDispatcher The [CoroutineDispatcher] used for background operations.
 * @param packageManager The Android [PackageManager] used to load application labels and icons.
 * @param packageName The package name of the current application to filter it out from share targets.
 * @param getCopyApp A lambda that provides the "Copy" action as an [AppShareOption].
 * @param queryIntentActivitiesCompat A lambda that handles querying for activities that can resolve a given intent.
 */
class ShareViewModel(
    private val recentAppsStorage: RecentAppsStorage,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val packageManager: PackageManager,
    private val packageName: String,
    private val getCopyApp: () -> AppShareOption? = { null },
    private val queryIntentActivitiesCompat: (Intent) -> List<ResolveInfo> = { emptyList() },
) : ViewModel() {
    companion object {
        internal const val RECENT_APPS_LIMIT = 6
    }

    /**
     * Represents the state of the Share UI, containing the data to be displayed in the share sheet.
     *
     * @property recentApps The list of frequently used applications for sharing.
     * @property otherApps The list of all other available applications and system actions (e.g., Copy Link).
     * @property isLoading Whether the initial data load for the share sheet is in progress.
     */
    data class ShareUiState(
        val recentApps: List<AppShareOption> = emptyList(),
        val otherApps: List<AppShareOption> = emptyList(),
        val isLoading: Boolean = false,
    )

    private val _uiState = MutableStateFlow(ShareUiState(isLoading = true))
    val uiState: StateFlow<ShareUiState> = _uiState.asStateFlow()

    /**
     * Initializes the data loading process for the share sheet.
     *
     * Once the data is retrieved, it updates the [_uiState] with the recent apps, other available apps, and
     * synchronized devices, and sets the loading state to false.
     */
    internal fun initDataLoad() {
        viewModelScope.launch {
            val (recent, apps) = loadAppsWorkflow()
            _uiState.update {
                it.copy(
                    recentApps = recent,
                    otherApps = apps,
                    isLoading = false,
                )
            }
        }
    }

    private suspend fun loadAppsWorkflow(): Pair<List<AppShareOption>, List<AppShareOption>> {
        val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
            }

        val resolveInfos = getIntentActivities(shareIntent)
        val allApps = buildAppsList(resolveInfos)

        updateRecentAppsStorage(allApps)

        val recentApps = fetchRecentApps(allApps)
        val recentNames = recentApps.map { it.activityName }.toSet()

        // Filter out recents and prepend Copy action
        val otherApps =
            mutableListOf<AppShareOption>().apply {
                getCopyApp()?.let { add(it) }
                addAll(allApps.filterNot { it.activityName in recentNames })
            }

        return Pair(recentApps, otherApps)
    }

    private suspend fun updateRecentAppsStorage(apps: List<AppShareOption>) {
        recentAppsStorage.updateDatabaseWithNewApps(apps.map { it.activityName })
    }

    private suspend fun fetchRecentApps(allApps: List<AppShareOption>): List<AppShareOption> {
        val recentActivityNames = recentAppsStorage.getRecentAppsUpTo(RECENT_APPS_LIMIT).map { it.activityName }

        return allApps.filter { it.activityName in recentActivityNames }
    }

    internal suspend fun getIntentActivities(shareIntent: Intent): List<ResolveInfo> =
        withContext(ioDispatcher) {
            queryIntentActivitiesCompat(shareIntent)
        }

    /**
     * Returns a list of apps that can be shared to.
     *
     * @param intentActivities List of activities from [getIntentActivities].
     */
    @VisibleForTesting
    internal suspend fun buildAppsList(intentActivities: List<ResolveInfo>): List<AppShareOption> =
        withContext(ioDispatcher) {
            intentActivities
                .filter { it.activityInfo.packageName != packageName }
                .map { resolveInfo ->
                    AppShareOption(
                        resolveInfo.loadLabel(packageManager).toString(),
                        resolveInfo.loadIcon(packageManager),
                        resolveInfo.activityInfo.packageName,
                        resolveInfo.activityInfo.name,
                    )
                }
        }

}
