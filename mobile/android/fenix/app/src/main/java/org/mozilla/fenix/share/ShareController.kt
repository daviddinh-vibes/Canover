/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.share

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.Intent.ACTION_SEND
import android.content.Intent.EXTRA_SUBJECT
import android.content.Intent.EXTRA_TEXT
import android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK
import android.content.Intent.FLAG_ACTIVITY_NEW_DOCUMENT
import android.os.Build
import android.os.PersistableBundle
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.feature.session.SessionUseCases
import mozilla.components.feature.share.RecentAppsStorage
import mozilla.components.support.ktx.kotlin.isExtensionUrl
import org.mozilla.fenix.R
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppAction.ShareAction
import org.mozilla.fenix.share.listadapters.AppShareOption

/**
 * [ShareFragment] controller.
 *
 * Delegated by View Interactors, handles container business logic and operates changes on it.
 */
interface ShareController {
    fun handleShareClosed()

    fun handleShareToApp(app: AppShareOption)

    /** Handles when a save to PDF action was requested. */
    fun handleSaveToPDF(tabId: String?)

    /** Handles when a print action was requested. */
    fun handlePrint(tabId: String?)

    enum class Result {
        DISMISSED,
        SHARE_ERROR,
        SUCCESS,
    }
}

/**
 * Default behavior of [ShareController]. Other implementations are possible.
 *
 * @param context [Context] used for various Android interactions.
 * @param appStore Instance of [AppStore] for interacting with application wide state.
 * @param shareSubject Desired message subject used when sharing through 3rd party apps, like email clients.
 * @param shareData The list of [ShareData]s that can be shared.
 * @param saveToPdfUseCase Instance of [SessionUseCases.SaveToPdfUseCase] to generate a PDF of a given tab.
 * @param printUseCase Instance of [SessionUseCases.PrintContentUseCase] to print content of a given tab.
 * @param sentFromFirefoxManager Instance of [SentFromFirefoxManager] to facilitate "Sent from" nimbus experiment.
 * @param recentAppsStorage Instance of [RecentAppsStorage] for storing and retrieving the most recent apps.
 * @param scope [CoroutineScope] used for retrieving the most recent apps in the background.
 * @param dismiss Callback signalling sharing can be closed.
 */
@Suppress("TooManyFunctions", "LongParameterList")
class DefaultShareController(
    private val context: Context,
    private val appStore: AppStore,
    private val shareSubject: String?,
    private val shareData: List<ShareData>,
    private val saveToPdfUseCase: SessionUseCases.SaveToPdfUseCase,
    private val printUseCase: SessionUseCases.PrintContentUseCase,
    private val sentFromFirefoxManager: SentFromFirefoxManager,
    private val recentAppsStorage: RecentAppsStorage,
    private val scope: CoroutineScope,
    private val dismiss: (ShareController.Result) -> Unit,
) : ShareController {

    override fun handleShareClosed() {
        dismiss(ShareController.Result.DISMISSED)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun handleShareToApp(app: AppShareOption) {
        if (app.packageName == ACTION_COPY_LINK_TO_CLIPBOARD) {
            copyClipboard()
            dismiss(ShareController.Result.SUCCESS)

            return
        }

        scope.launch {
            recentAppsStorage.updateRecentApp(app.activityName)
        }

        val intent =
            Intent(ACTION_SEND).apply {
                val sharedText =
                    sentFromFirefoxManager.maybeAppendShareText(
                        packageName = app.packageName,
                        shareText = getShareText(),
                    )
                putExtra(EXTRA_TEXT, sharedText)
                putExtra(EXTRA_SUBJECT, getShareSubject())
                type = "text/plain"
                flags = FLAG_ACTIVITY_NEW_DOCUMENT + FLAG_ACTIVITY_MULTIPLE_TASK
                setClassName(app.packageName, app.activityName)
            }

        @Suppress("TooGenericExceptionCaught")
        val result =
            try {
                context.startActivity(intent)
                ShareController.Result.SUCCESS
            } catch (e: Exception) {
                when (e) {
                    is SecurityException,
                    is ActivityNotFoundException -> {
                        appStore.dispatch(ShareAction.ShareToAppFailed)

                        ShareController.Result.SHARE_ERROR
                    }
                    else -> throw e
                }
            }
        dismiss(result)
    }

    override fun handleSaveToPDF(tabId: String?) {
        handleShareClosed()
        saveToPdfUseCase.invoke(tabId)
    }

    override fun handlePrint(tabId: String?) {
        handleShareClosed()
        printUseCase.invoke(tabId)
    }

    @VisibleForTesting
    fun getShareText() =
        shareData.joinToString("\n\n") { data ->
            val url = data.url.orEmpty()
            val text = data.text.orEmpty()
            val shareUrl =
                if (url.isExtensionUrl()) {
                    // Sharing moz-extension:// URLs is not practical in general, as
                    // they will only work on the current device.

                    // We solve this for URLs from our reader extension as they contain
                    // the original URL as a query parameter. This is a workaround for
                    // now and needs a clean fix once we have a reader specific protocol
                    // e.g. ext+reader://
                    // https://github.com/mozilla-mobile/android-components/issues/2879
                    url.toUri().getQueryParameter("url") ?: url
                } else {
                    url
                }
            listOfNotNull(text, shareUrl).filter { it.isNotEmpty() }.joinToString("\n")
        }

    @VisibleForTesting
    internal fun getShareSubject() =
        shareSubject ?: shareData.filterNot { it.title.isNullOrEmpty() }.joinToString(", ") { it.title.toString() }

    @SuppressLint("InlinedApi")
    private fun copyClipboard() {
        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clipData = ClipData.newPlainText(getShareSubject(), getShareText())

        val isPrivate = shareData.any { it.private }

        if (isPrivate) {
            clipData.description.extras =
                PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
        }

        clipboardManager.setPrimaryClip(clipData)
    }

    companion object {
        const val ACTION_COPY_LINK_TO_CLIPBOARD = "org.mozilla.fenix.COPY_LINK_TO_CLIPBOARD"
    }
}
