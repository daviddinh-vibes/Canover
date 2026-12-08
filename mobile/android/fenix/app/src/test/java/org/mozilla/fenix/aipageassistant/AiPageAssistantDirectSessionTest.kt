/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import mozilla.components.concept.engine.EngineSession
import mozilla.components.concept.engine.EngineSession.LoadUrlFlags.Companion.ALLOW_JAVASCRIPT_URL
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiPageAssistantDirectSessionTest {
    @Test
    fun `evaluation uses only javascript URL and explicit allow flag`() {
        val session: EngineSession = mockk(relaxed = true)
        val bridge = AiPageAssistantDirectSession(session) { _, _ -> }

        bridge.evaluate("request_123", "return document.title;")

        val url = slot<String>()
        val flags = slot<EngineSession.LoadUrlFlags>()
        verify(exactly = 1) { session.loadUrl(url = capture(url), flags = capture(flags)) }
        assertTrue(url.captured.startsWith("javascript:(function(){"))
        assertTrue(flags.captured.contains(ALLOW_JAVASCRIPT_URL))
        assertFalse(flags.captured.contains(EngineSession.LoadUrlFlags.ALLOW_ADDITIONAL_HEADERS))
        assertFalse(url.captured.contains("window.prompt"))
    }

    @Test
    fun `invalid request id and oversized source are rejected before engine execution`() {
        val session: EngineSession = mockk(relaxed = true)
        val bridge = AiPageAssistantDirectSession(session) { _, _ -> }

        assertTrue(runCatching { bridge.evaluate("bad id", "return 1;") }.isFailure)
        assertTrue(runCatching { bridge.evaluate("request_123", "x".repeat(12_001)) }.isFailure)
        verify(exactly = 0) { session.loadUrl(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `marked title result is decoded once and ordinary titles are ignored`() {
        val session: EngineSession = mockk(relaxed = true)
        var received: Pair<String, String>? = null
        val bridge = AiPageAssistantDirectSession(session) { id, result -> received = id to result }
        bridge.evaluate("request_123", "return 'ok';")

        verify(exactly = 1) { session.register(bridge) }
        bridge.onTitleChange("ordinary page title")
        assertEquals(null, received)

        val payload = android.util.Base64.encodeToString("{\"ok\":true}".toByteArray(), android.util.Base64.NO_WRAP)
        bridge.onTitleChange("__canover_ai_v1__request_123:$payload")
        assertEquals("request_123" to "{\"ok\":true}", received)
        bridge.onTitleChange("__canover_ai_v1__request_123:$payload")
        assertEquals("request_123" to "{\"ok\":true}", received)
    }

    @Test
    fun `oversized title results fail fast and results after close are discarded`() {
        val session: EngineSession = mockk(relaxed = true)
        var received: Pair<String, String>? = null
        val bridge = AiPageAssistantDirectSession(session) { id, result -> received = id to result }
        bridge.evaluate("request_123", "return 'ok';")
        val oversized = android.util.Base64.encodeToString(
            "x".repeat(25_001).toByteArray(),
            android.util.Base64.NO_WRAP,
        )

        bridge.onTitleChange("__canover_ai_v1__request_123:$oversized")
        assertEquals("request_123" to """{"error":"result_too_large"}""", received)

        received = null
        bridge.close()
        bridge.onTitleChange("__canover_ai_v1__request_123:e30=")
        assertEquals(null, received)
        verify(exactly = 1) { session.unregister(bridge) }
    }
}
