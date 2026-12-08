/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.feature.ipprotection.storage

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import mozilla.components.concept.sync.AccountObserver
import mozilla.components.concept.sync.AuthType
import mozilla.components.concept.sync.AuthFlowError
import mozilla.components.concept.sync.OAuthAccount
import mozilla.components.feature.ipprotection.auth.fxa.IPProtectionFxaAuthFlow.Companion.SCOPE_IPPROTECTION
import mozilla.components.feature.ipprotection.store.IPProtectionAction
import mozilla.components.feature.ipprotection.store.IPProtectionStore
import mozilla.components.feature.ipprotection.store.state.AccountStatus
import mozilla.components.service.fxa.manager.FxaAccountManager

/**
 * A system that collects state from an [FxaAccountManager] and [IPProtectionEligibilityStorage] and forwards it to the
 * [IPProtectionStore].
 *
 * This helper is a convenience for [mozilla.components.feature.ipprotection.IPProtectionFeature] that needs to react to
 * multiple data sources in combination, so forwarding them to one location, allows the Store to be the
 * single-source-of-truth for the feature.
 */
class IPProtectionStorageSynchronizer(
    val storage: IPProtectionEligibilityStorage,
    val store: IPProtectionStore,
    val lazyAccountManager: Lazy<FxaAccountManager>,
) {
    private val storageStoreSync by lazy { StorageStoreSync(storage, store) }
    private val fxaAccountObserver by lazy { FxaAccountStateObserver(store, lazyAccountManager) }

    /** Start observing account and eligibility changes. */
    fun initialize() {
        storageStoreSync.initialize()
        lazyAccountManager.value.register(fxaAccountObserver)
    }
}

internal class StorageStoreSync(
    private val storage: IPProtectionEligibilityStorage,
    private val store: IPProtectionStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    fun initialize() {
        CoroutineScope(dispatcher).launch {
            storage.eligibilityStatus.distinctUntilChanged().collect {
                store.dispatch(IPProtectionAction.EligibilityAction.EligibilityChanged(it))
            }
        }
        storage.init()
    }
}

internal class FxaAccountStateObserver(
    private val ipProtectionStore: IPProtectionStore,
    private val lazyAccountManager: Lazy<FxaAccountManager>,
) : AccountObserver {
    override fun onReady(authenticatedAccount: OAuthAccount?) {
        dispatchAccountStatus(if (authenticatedAccount == null) AccountStatus.NoAccount else AccountStatus.WarmingUp)
    }

    override fun onLoggedOut() {
        dispatchAccountStatus(AccountStatus.NoAccount)
    }

    override fun onAuthenticated(account: OAuthAccount, authType: AuthType) {
        dispatchAccountStatus(
            if (lazyAccountManager.value.containsScope(SCOPE_IPPROTECTION)) {
                AccountStatus.Authenticated
            } else {
                AccountStatus.NeedsAuthorization
            },
        )
    }

    override fun onAuthenticationProblems() {
        dispatchAccountStatus(AccountStatus.NeedsAuthentication)
    }

    override fun onFlowError(error: AuthFlowError) {
        dispatchAccountStatus(AccountStatus.AuthFailed)
    }

    private fun dispatchAccountStatus(status: AccountStatus) {
        ipProtectionStore.dispatch(
            IPProtectionAction.AccountAction.AccountManagerStateChanged(status),
        )
    }
}
