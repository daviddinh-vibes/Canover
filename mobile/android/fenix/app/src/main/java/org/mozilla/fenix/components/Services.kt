/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import android.content.Context
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.feature.app.links.AppLinksInterceptor
import mozilla.components.service.fxa.manager.FxaAccountManager
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.utils.PersistStoryUTMRequestInterceptor

/** Component group which encapsulates foreground-friendly services. */
class Services(
    private val context: Context,
    private val store: BrowserStore,
    private val accountManager: FxaAccountManager,
) {
    val appLinksInterceptor by lazy {
        AppLinksInterceptor(
            context = context,
            launchInApp = { url ->
                context.components.settings.shouldOpenLinksInApp(isCustomTab = false, url = url)
            },
            launchFromInterceptor = false,
            store = store,
        )
    }

    val storyUTMRequestInterceptor by lazy {
        PersistStoryUTMRequestInterceptor()
    }
}
