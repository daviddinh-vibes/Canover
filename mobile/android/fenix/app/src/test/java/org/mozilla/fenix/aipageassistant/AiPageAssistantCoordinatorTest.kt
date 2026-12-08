/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import mozilla.components.concept.fetch.Client
import mozilla.components.concept.fetch.MutableHeaders
import mozilla.components.concept.fetch.Request
import mozilla.components.concept.fetch.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiPageAssistantCoordinatorTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val normalOwner = AssistantOwner("tab-a", "https://example.org", false, true)

    @Test
    fun `assistant is hidden for disabled private and unsupported tabs`() {
        val settings = settings()
        val coordinator = coordinator(settings, owner = normalOwner)
        coordinator.open()
        assertFalse(coordinator.state.value.visible)

        settings.enabled = true
        val privateCoordinator = coordinator(settings, owner = normalOwner.copy(isPrivate = true))
        privateCoordinator.open()
        assertFalse(privateCoordinator.state.value.visible)

        val unsupportedCoordinator = coordinator(settings, owner = normalOwner.copy(isSupportedPage = false))
        unsupportedCoordinator.open()
        assertFalse(unsupportedCoordinator.state.value.visible)
    }

    @Test
    fun `assistant requires consent before inspection and request when consent is off`() {
        val settings = settings().apply { enabled = true; consentGranted = false }
        val page = FakePageAccess()
        val coordinator = coordinator(settings, owner = normalOwner, page = page)
        coordinator.open()

        assertTrue(coordinator.state.value.needsConsent)
        assertEquals(0, page.inspections)

        coordinator.grantConsent()
        coordinator.ask("Summarize this")

        assertEquals(1, page.inspections)
        assertEquals("Here is the summary.", coordinator.state.value.reply)
        assertEquals(0, page.executions)
    }

    @Test
    fun `private mode allows assistant only when hidden toggle enabled and disables sharing by default`() {
        val settings = settings().apply {
            enabled = true
            allowInPrivateMode = true
        }
        val page = FakePageAccess()
        val privateOwner = normalOwner.copy(isPrivate = true)
        val coordinator = coordinator(settings, owner = privateOwner, page = page)
        coordinator.open()

        assertTrue(coordinator.state.value.visible)
        assertTrue(coordinator.state.value.needsConsent)
        assertEquals(0, page.inspections)

        coordinator.grantConsent()
        assertFalse(coordinator.state.value.needsConsent)
        assertTrue(settings.privateConsentGranted)
    }

    @Test
    fun `action proposals require user approval and submit like clicks need a second confirmation`() {
        val settings = settings().apply { enabled = true; consentGranted = true }
        val page = FakePageAccess()
        val coordinator = coordinator(settings, owner = normalOwner, page = page)
        coordinator.open()
        coordinator.ask("Click continue")

        assertEquals(0, page.executions)
        assertTrue(coordinator.state.value.proposals.single().requiresSecondConfirmation)

        coordinator.approveAction(0)
        assertEquals(0, page.executions)
        assertEquals(0, coordinator.state.value.confirmingAction)

        coordinator.approveAction(0, secondConfirmation = true)
        assertEquals(1, page.executions)
    }

    @Test
    fun `high impact custom controls require second confirmation and expose their label`() {
        val settings = settings().apply { enabled = true; consentGranted = true }
        val page = FakePageAccess().apply {
            elements = listOf(AssistantElement("e1", "button", "Delete account", null, null, false))
        }
        val coordinator = coordinator(settings, owner = normalOwner, page = page)
        coordinator.open()
        coordinator.ask("Delete this account")

        val proposal = coordinator.state.value.proposals.single()
        assertTrue(proposal.requiresSecondConfirmation)
        assertEquals("Delete account", proposal.targetLabel)
    }

    @Test
    fun `tab change invalidates results and prevents stale action execution`() {
        val settings = settings().apply { enabled = true; consentGranted = true }
        var activeOwner = normalOwner
        val page = FakePageAccess()
        val coordinator = coordinator(settings, owner = { activeOwner }, page = page)
        coordinator.open()
        coordinator.ask("Click continue")
        activeOwner = normalOwner.copy(tabId = "tab-b")

        coordinator.approveAction(0, secondConfirmation = true)

        assertEquals(0, page.executions)
        assertFalse(coordinator.state.value.visible)
    }

    @Test
    fun `consent revocation clears the active page snapshot and state`() {
        val settings = settings().apply { enabled = true; consentGranted = true }
        val page = FakePageAccess()
        val coordinator = coordinator(settings, owner = normalOwner, page = page)
        coordinator.open()
        coordinator.ask("Summarize this")
        settings.consentGranted = false

        coordinator.onConsentRevoked()

        assertFalse(coordinator.state.value.visible)
        assertEquals(0, page.executions)
    }

    private fun settings() = AiPageAssistantSettings(
        preferences = context.getSharedPreferences("assistant-coordinator-${System.nanoTime()}", Context.MODE_PRIVATE),
        secrets = object : AssistantSecretStore {
            override fun read(): String? = "test-key"
            override fun write(value: String) = Unit
            override fun clear() = Unit
        },
    )

    private fun coordinator(
        settings: AiPageAssistantSettings,
        owner: AssistantOwner?,
        page: FakePageAccess = FakePageAccess(),
    ) = coordinator(settings, page) { owner }

    private fun coordinator(
        settings: AiPageAssistantSettings,
        page: FakePageAccess,
        owner: () -> AssistantOwner?,
    ) = AiPageAssistantCoordinator(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        settings = settings,
        repository = AiPageAssistantRepository(FakeClient(), Dispatchers.Unconfined),
        pageAccess = page,
        currentOwner = owner,
        navigateTo = {},
    )

    private class FakePageAccess : AssistantPageAccess {
        var inspections = 0
        var executions = 0
        var elements = listOf(AssistantElement("e1", "button", "Continue", null, null, true))

        override suspend fun inspect(owner: AssistantOwner): AssistantPageSnapshot {
            inspections++
            return AssistantPageSnapshot(
                documentId = "document_123",
                origin = "https://example.org",
                title = "Example",
                text = "Visible text",
                elements = elements,
            )
        }

        override suspend fun execute(owner: AssistantOwner, documentId: String, action: AssistantAction): String? {
            executions++
            return null
        }
    }

    private class FakeClient : Client() {
        override fun fetch(request: Request) = Response(
            url = request.url,
            status = 200,
            headers = MutableHeaders(),
            body = Response.Body(
                ByteArrayInputStream(
                    """{"choices":[{"message":{"content":"{\"version\":1,\"reply\":\"Here is the summary.\",\"actions\":[{\"type\":\"click\",\"elementId\":\"e1\",\"reason\":\"Continue\"}] }"}}]}""".toByteArray(),
                ),
            ),
        )
    }
}
