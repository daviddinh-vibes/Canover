/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.feature.search.telemetry.ads

import androidx.annotation.VisibleForTesting
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.Engine
import mozilla.components.feature.search.telemetry.BaseSearchTelemetry
import mozilla.components.feature.search.telemetry.ExtensionInfo
import mozilla.components.feature.search.telemetry.SearchProviderModel
import mozilla.components.feature.search.telemetry.getTrackKey
import mozilla.components.support.base.facts.Fact
import mozilla.components.support.ktx.android.org.json.toList
import org.json.JSONObject

/**
 * Telemetry for knowing how often users see/click ads in search and from which provider.
 *
 * Implemented as a browser extension based on the WebExtension API:
 * https://developer.mozilla.org/en-US/docs/Mozilla/Add-ons/WebExtensions
 */
class AdsTelemetry(mainDispatcher: CoroutineDispatcher = Dispatchers.Main) : BaseSearchTelemetry(mainDispatcher) {

    // SERP cached cookies used to check whether an ad was clicked.
    @VisibleForTesting internal var cachedCookies = listOf<JSONObject>()

    override suspend fun install(
        engine: Engine,
        store: BrowserStore,
        providerList: List<SearchProviderModel>,
    ) = Unit

    override fun processMessage(message: JSONObject) = Unit

    /**
     * Telemetry disabled in Canover; retains method signature for shared component compatibility.
     */
    fun checkIfAddWasClicked(url: String?, urlPath: List<String>) = Unit

    companion object {
        /**
         * [Fact] property indicating the user open a Search Engine Result Page of one of our search providers which
         * contains ads.
         */
        const val SERP_SHOWN_WITH_ADDS = "SERP shown with adds"

        /** [Fact] property indicating that an ad was clicked in a Search Engine Result Page. */
        const val SERP_ADD_CLICKED = "SERP add clicked"

        @VisibleForTesting internal const val ADS_EXTENSION_ID = "ads@mozac.org"

        @VisibleForTesting internal const val ADS_EXTENSION_RESOURCE_URL = "resource://android/assets/extensions/ads/"

        @VisibleForTesting internal const val ADS_MESSAGE_SESSION_URL_KEY = "url"

        @VisibleForTesting internal const val ADS_MESSAGE_DOCUMENT_URLS_KEY = "urls"

        @VisibleForTesting internal const val ADS_MESSAGE_COOKIES_KEY = "cookies"

        @VisibleForTesting internal const val ADS_MESSAGE_ID = "MozacBrowserAdsMessage"
    }
}
