/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.feature.ipprotection

import mozilla.components.ExperimentalAndroidComponentsApi
import mozilla.components.concept.sync.AuthFlowError
import mozilla.components.concept.sync.AuthType
import mozilla.components.concept.sync.OAuthAccount
import mozilla.components.feature.ipprotection.auth.fxa.IPProtectionFxaAuthFlow.Companion.SCOPE_IPPROTECTION
import mozilla.components.feature.ipprotection.storage.FxaAccountStateObserver
import mozilla.components.feature.ipprotection.storage.IPProtectionTestMiddleware
import mozilla.components.feature.ipprotection.storage.buildIPProtectionState
import mozilla.components.feature.ipprotection.storage.buildStore
import mozilla.components.feature.ipprotection.store.IPProtectionAction
import mozilla.components.feature.ipprotection.store.IPProtectionStore
import mozilla.components.feature.ipprotection.store.state.AccountStatus
import mozilla.components.service.fxa.manager.FxaAccountManager
import mozilla.components.support.test.mock
import mozilla.components.support.test.whenever
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalAndroidComponentsApi::class)
class FxaAccountStateObserverTest {
    @Test
    fun `WHEN ready without an account THEN NoAccount is forwarded`() {
        val (store, capture) = buildStore()
        observer(store).onReady(null)
        assertStatus(store, capture, AccountStatus.NoAccount)
    }

    @Test
    fun `WHEN ready with an account THEN WarmingUp is forwarded`() {
        val (store, capture) = buildStore(buildIPProtectionState(accountStatus = AccountStatus.Uninitialized))
        observer(store).onReady(mock<OAuthAccount>())
        assertStatus(store, capture, AccountStatus.WarmingUp)
    }

    @Test
    fun `WHEN authenticated with the IP Protection scope THEN Authenticated is forwarded`() {
        val (store, capture) = buildStore()
        val accountManager: FxaAccountManager = mock()
        whenever(accountManager.containsScope(SCOPE_IPPROTECTION)).thenReturn(true)
        observer(store, accountManager).onAuthenticated(mock(), AuthType.Signin)
        assertStatus(store, capture, AccountStatus.Authenticated)
    }

    @Test
    fun `WHEN authenticated without the IP Protection scope THEN NeedsAuthorization is forwarded`() {
        val (store, capture) = buildStore()
        val accountManager: FxaAccountManager = mock()
        whenever(accountManager.containsScope(SCOPE_IPPROTECTION)).thenReturn(false)
        observer(store, accountManager).onAuthenticated(mock(), AuthType.Signin)
        assertStatus(store, capture, AccountStatus.NeedsAuthorization)
    }

    @Test
    fun `WHEN logged out THEN NoAccount is forwarded`() {
        val (store, capture) = buildStore()
        observer(store).onLoggedOut()
        assertStatus(store, capture, AccountStatus.NoAccount)
    }

    @Test
    fun `WHEN authentication problems occur THEN NeedsAuthentication is forwarded`() {
        val (store, capture) = buildStore()
        observer(store).onAuthenticationProblems()
        assertStatus(store, capture, AccountStatus.NeedsAuthentication)
    }

    @Test
    fun `WHEN authorization fails THEN AuthFailed is forwarded`() {
        val (store, capture) = buildStore()
        observer(store).onFlowError(AuthFlowError.FailedToCompleteAuth)
        capture.assertLastAction(IPProtectionAction.AccountAction.AccountManagerStateChanged::class) {
            assertEquals(AccountStatus.AuthFailed, it.status)
        }
        assertEquals(AccountStatus.NeedsAuthentication, store.state.accountState.status)
    }

    private fun observer(
        store: IPProtectionStore,
        accountManager: FxaAccountManager = mock(),
    ) = FxaAccountStateObserver(store, lazyOf(accountManager))

    private fun assertStatus(
        store: IPProtectionStore,
        capture: IPProtectionTestMiddleware,
        expected: AccountStatus,
    ) {
        capture.assertLastAction(IPProtectionAction.AccountAction.AccountManagerStateChanged::class) {
            assertEquals(expected, it.status)
        }
        assertEquals(expected, store.state.accountState.status)
    }
}
