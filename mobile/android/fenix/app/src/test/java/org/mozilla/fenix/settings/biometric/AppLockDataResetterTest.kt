/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import mozilla.appservices.places.BookmarkRoot
import mozilla.components.concept.storage.BookmarkNode
import mozilla.components.concept.storage.BookmarkNodeType
import mozilla.components.concept.storage.BookmarksStorage
import mozilla.components.feature.top.sites.TopSite
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.settings.deletebrowsingdata.DeleteBrowsingDataController
import org.mozilla.fenix.utils.AppPinManager
import org.mozilla.fenix.utils.Settings
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppLockDataResetterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var settings: Settings
    private lateinit var pinManager: AppPinManager
    private lateinit var rateLimiter: AppLockRateLimiter
    private lateinit var session: AppLockSession

    @Before
    fun setUp() {
        settings = Settings(context)
        settings.preferences.edit { clear() }
        pinManager = AppPinManager(context, settings.preferences)
        rateLimiter = AppLockRateLimiter(context, settings.preferences)
        session = AppLockSession()
    }

    @Test
    fun `wipeAll erases every browser store and clears App lock credentials`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val browsingController = mockk<DeleteBrowsingDataController>(relaxed = true)
        val bookmarksStorage = mockk<BookmarksStorage>(relaxed = true)
        val wipePasswords = mockk<suspend () -> Unit>(relaxed = true)
        val removePinnedSite = mockk<suspend (TopSite) -> Unit>(relaxed = true)
        val clearCrashLogs = mockk<() -> Unit>(relaxed = true)

        val mobileBookmark = BookmarkNode(
            type = BookmarkNodeType.ITEM,
            guid = "bm-1",
            parentGuid = BookmarkRoot.Mobile.id,
            position = 0u,
            title = "Example",
            url = "https://example.com",
            dateAdded = 0L,
            lastModified = 0L,
            children = null,
        )
        coEvery { bookmarksStorage.getTree(BookmarkRoot.Mobile.id, false) } returns
            Result.success(
                BookmarkNode(
                    type = BookmarkNodeType.FOLDER,
                    guid = BookmarkRoot.Mobile.id,
                    parentGuid = null,
                    position = 0u,
                    title = "Mobile",
                    url = null,
                    dateAdded = 0L,
                    lastModified = 0L,
                    children = listOf(mobileBookmark),
                ),
            )
        coEvery { bookmarksStorage.getTree(BookmarkRoot.Menu.id, false) } returns Result.success(null)
        coEvery { bookmarksStorage.getTree(BookmarkRoot.Toolbar.id, false) } returns Result.success(null)
        coEvery { bookmarksStorage.getTree(BookmarkRoot.Unfiled.id, false) } returns Result.success(null)

        val pinnedSite = TopSite.Pinned(
            id = 7L,
            title = "Pinned",
            url = "https://example.org",
            createdAt = 0L,
        )

        pinManager.setPin("2580")
        pinManager.setSecurityQuestions(
            "What was your first school?",
            "Oakwood",
            "What was your first pet?",
            "Biscuit",
        )
        settings.appLockEnabled = true
        settings.appLockSecurityQuestionsEnabled = true
        repeat(4) { rateLimiter.registerFailure() }

        val resetter = AppLockDataResetter(
            deleteBrowsingDataControllerProvider = { browsingController },
            bookmarksStorageProvider = { bookmarksStorage },
            wipePasswords = wipePasswords,
            getPinnedSites = { listOf(pinnedSite) },
            removePinnedSite = removePinnedSite,
            clearCrashLogs = clearCrashLogs,
            pinManager = pinManager,
            rateLimiter = rateLimiter,
            settings = settings,
            session = session,
            ioDispatcher = dispatcher,
        )

        resetter.wipeAll()

        coVerify(exactly = 1) { browsingController.deleteTabs() }
        coVerify(exactly = 1) { browsingController.deleteBrowsingHistory() }
        coVerify(exactly = 1) { browsingController.deleteCookiesAndSiteData() }
        coVerify(exactly = 1) { browsingController.deleteCachedFiles() }
        coVerify(exactly = 1) { browsingController.deleteSitePermissions() }
        coVerify(exactly = 1) { browsingController.deleteDownloads() }
        coVerify(exactly = 1) { bookmarksStorage.deleteNode("bm-1") }
        coVerify(exactly = 1) { wipePasswords() }
        coVerify(exactly = 1) { removePinnedSite(pinnedSite) }
        verify(exactly = 1) { clearCrashLogs() }

        assertFalse(pinManager.hasPin())
        assertFalse(pinManager.hasSecurityQuestions())
        assertFalse(settings.appLockEnabled)
        assertFalse(settings.appLockSecurityQuestionsEnabled)
        assertTrue(rateLimiter.remainingLockoutSeconds() == 0)
        assertFalse(session.isLocked)
    }

    @Test
    fun `wipeAll still clears local lock state when a storage layer throws`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val bookmarksStorage = mockk<BookmarksStorage>()
        coEvery { bookmarksStorage.getTree(any(), any()) } throws IllegalStateException("uninitialized")

        pinManager.setPin("2580")
        settings.appLockEnabled = true
        settings.appLockSecurityQuestionsEnabled = true

        val resetter = AppLockDataResetter(
            deleteBrowsingDataControllerProvider = { error("gecko not ready") },
            bookmarksStorageProvider = { bookmarksStorage },
            wipePasswords = { error("db locked") },
            getPinnedSites = { error("top sites unavailable") },
            removePinnedSite = { },
            clearCrashLogs = { error("io error") },
            pinManager = pinManager,
            rateLimiter = rateLimiter,
            settings = settings,
            session = session,
            ioDispatcher = dispatcher,
        )

        resetter.wipeAll()

        assertFalse(pinManager.hasPin())
        assertFalse(settings.appLockEnabled)
        assertFalse(settings.appLockSecurityQuestionsEnabled)
        assertFalse(session.isLocked)
    }
}
