/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import mozilla.appservices.places.BookmarkRoot
import mozilla.components.concept.storage.BookmarksStorage
import mozilla.components.feature.top.sites.TopSite
import org.mozilla.fenix.crashes.CrashLogStore
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.settings.deletebrowsingdata.DefaultDeleteBrowsingDataController
import org.mozilla.fenix.settings.deletebrowsingdata.DefaultDeleteBrowsingDataController.DataStorage
import org.mozilla.fenix.settings.deletebrowsingdata.DefaultDeleteBrowsingDataController.DeleteDataUseCases
import org.mozilla.fenix.settings.deletebrowsingdata.DefaultDeleteBrowsingDataController.Stores
import org.mozilla.fenix.settings.deletebrowsingdata.DeleteBrowsingDataController
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings

/**
 * Erases all user browser data and disables App lock when the user resets a forgotten PIN via
 * the destructive recovery path (Option 2 / D-03).
 *
 * Each storage wipe runs independently so a subsystem that is uninitialized (for example during
 * a cold Autofill PIN gate launch before Gecko starts) never prevents the PIN or remaining local
 * data from being cleared.
 */
internal class AppLockDataResetter internal constructor(
    private val deleteBrowsingDataControllerProvider: () -> DeleteBrowsingDataController,
    private val bookmarksStorageProvider: () -> BookmarksStorage,
    private val wipePasswords: suspend () -> Unit,
    private val getPinnedSites: suspend () -> List<TopSite>,
    private val removePinnedSite: suspend (TopSite) -> Unit,
    private val clearCrashLogs: () -> Unit,
    private val pinManager: AppPinManager,
    private val rateLimiter: AppLockRateLimiter,
    private val settings: Settings,
    private val session: AppLockSession,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    constructor(context: Context) : this(
        deleteBrowsingDataControllerProvider = {
            val components = context.components
            DefaultDeleteBrowsingDataController(
                deleteDataUseCases = DeleteDataUseCases(
                    removeAllTabs = components.useCases.tabsUseCases.removeAllTabs,
                    removeAllDownloads = components.useCases.downloadUseCases.removeAllDownloads,
                ),
                dataStorage = DataStorage(
                    history = components.core.historyStorage,
                    permissions = components.core.permissionStorage,
                ),
                stores = Stores(
                    appStore = components.appStore,
                    browserStore = components.core.store,
                ),
                engine = components.core.engine,
                settings = components.settings,
            )
        },
        bookmarksStorageProvider = { context.components.core.bookmarksStorage },
        wipePasswords = { context.components.core.passwordsStorage.wipeLocal() },
        getPinnedSites = { context.components.core.pinnedSiteStorage.getPinnedSites() },
        removePinnedSite = { site -> context.components.core.pinnedSiteStorage.removePinnedSite(site) },
        clearCrashLogs = { CrashLogStore(context).clear() },
        pinManager = AppPinManager(context),
        rateLimiter = AppLockRateLimiter(context, context.components.settings.preferences),
        settings = context.components.settings,
        session = AppLockSession.shared,
    )

    /**
     * Clears tabs, history, cookies/site data, cache, site permissions, downloads, bookmarks,
     * saved logins, pinned shortcuts, crash logs, the PIN, security questions, and lockout state.
     */
    suspend fun wipeAll() {
        withContext(kotlinx.coroutines.NonCancellable) {
            supervisorScope {
                runStepSafely {
                    val controller = deleteBrowsingDataControllerProvider()
                    runStepSafely { controller.deleteTabs() }
                    runStepSafely { controller.deleteBrowsingHistory() }
                    runStepSafely { controller.deleteCookiesAndSiteData() }
                    runStepSafely { controller.deleteCachedFiles() }
                    runStepSafely { controller.deleteSitePermissions() }
                    runStepSafely { controller.deleteDownloads() }
                }
                withContext(ioDispatcher) {
                    runStepSafely { clearAllBookmarks(bookmarksStorageProvider()) }
                    runStepSafely { wipePasswords() }
                    runStepSafely {
                        getPinnedSites().forEach { site ->
                            runStepSafely { removePinnedSite(site) }
                        }
                    }
                    runStepSafely { clearCrashLogs() }
                }
            }
            pinManager.clearPin()
            rateLimiter.registerSuccess()
            settings.appLockEnabled = false
            settings.appLockSecurityQuestionsEnabled = false
            session.onDisabled()
        }
    }

    private suspend fun clearAllBookmarks(storage: BookmarksStorage) {
        for (rootId in BOOKMARK_ROOT_IDS) {
            runStepSafely {
                val children = storage.getTree(rootId, recursive = false).getOrNull()?.children.orEmpty()
                children.forEach { child ->
                    storage.deleteNode(child.guid)
                }
            }
        }
    }

    private suspend inline fun runStepSafely(block: () -> Unit) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Best-effort isolation per storage layer so one failure never leaves the PIN locked.
        }
    }

    companion object {
        private val BOOKMARK_ROOT_IDS = listOf(
            BookmarkRoot.Mobile.id,
            BookmarkRoot.Menu.id,
            BookmarkRoot.Toolbar.id,
            BookmarkRoot.Unfiled.id,
        )
    }
}
