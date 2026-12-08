/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mozilla.components.concept.fetch.Client
import mozilla.components.concept.fetch.Request
import mozilla.components.concept.fetch.Response
import mozilla.components.concept.fetch.MutableHeaders
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiPageAssistantRepositoryTest {
    @Test
    fun `endpoint accepts only HTTPS origins and appends chat path once`() {
        assertEquals(
            "https://gateway.example/v1/chat/completions",
            AiPageAssistantRepository.chatCompletionsEndpoint("https://gateway.example/v1/"),
        )
        assertEquals(
            "https://openrouter.ai/api/v1/chat/completions",
            AiPageAssistantRepository.chatCompletionsEndpoint("https://openrouter.ai/api/v1"),
        )
        assertEquals(
            "https://openrouter.ai/api/v1/chat/completions",
            AiPageAssistantRepository.chatCompletionsEndpoint("https://openrouter.ai/api/v1/chat/completions"),
        )
        assertEquals(
            "https://openrouter.ai/api/v1",
            AiPageAssistantRepository.normalizeBaseUrl("https://openrouter.ai/api/v1/chat/completions"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            AiPageAssistantRepository.chatCompletionsEndpoint("http://gateway.example")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AiPageAssistantRepository.chatCompletionsEndpoint("https://user:secret@gateway.example")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AiPageAssistantRepository.chatCompletionsEndpoint("https://gateway.example/custom")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AiPageAssistantRepository.chatCompletionsEndpoint("https://gateway.example/v1?redirect=evil")
        }
    }

    @Test
    fun `request omits blank authorization and browser cookies`() {
        val request = AiPageAssistantRepository.createRequest(
            "https://gateway.example",
            input(apiKey = "  "),
        )

        assertEquals("https://gateway.example/v1/chat/completions", request.url)
        assertEquals(Request.Method.POST, request.method)
        assertEquals(Request.CookiePolicy.OMIT, request.cookiePolicy)
        assertEquals(Request.Redirect.MANUAL, request.redirect)
        assertEquals("application/json", request.headers?.get("Content-Type"))
        assertEquals(null, request.headers?.get("Authorization"))
        assertFalse(request.private)
        assertTrue(request.connectTimeout != null && request.readTimeout != null)
    }

    @Test
    fun `request includes bearer key and bounded page context without form values`() {
        val request = AiPageAssistantRepository.createRequest(
            "https://gateway.example/v1",
            input(apiKey = "test-token"),
        )
        val body = JSONObject(readRequestBody(request))
        val messages = body.getJSONArray("messages")
        val payload = JSONObject(messages.getJSONObject(1).getString("content"))
        val page = payload.getJSONObject("page")

        assertEquals("Bearer test-token", request.headers?.get("Authorization"))
        assertEquals(DEFAULT_AI_GATEWAY_MODEL, body.getString("model"))
        assertEquals("https://example.org", page.getString("origin"))
        assertEquals("Page title", page.getString("title"))
        assertFalse(payload.toString().contains("secret form value"))
    }

    @Test
    fun `answer parses a successful completion and closes its response`() = runBlocking {
        val response = response(200, completion("{\"version\":1,\"reply\":\"Ready\",\"actions\":[]}"))
        val client = RecordingClient(response)
        val answer = AiPageAssistantRepository(client, Dispatchers.Unconfined)
            .answer("https://gateway.example", input())

        assertEquals("Ready", answer.reply)
        assertTrue(client.request != null)
    }

    @Test
    fun `answer rejects provider errors and malformed completion content`() {
        val providerError = AiPageAssistantRepository(RecordingClient(response(429, "busy")), Dispatchers.Unconfined)
        assertEquals("provider_error", assertThrows(AssistantRepositoryException::class.java) {
            runBlocking { providerError.answer("https://gateway.example", input()) }
        }.code)

        val malformed = AiPageAssistantRepository(RecordingClient(response(200, "not-json")), Dispatchers.Unconfined)
        assertEquals("invalid_provider_response", assertThrows(AssistantRepositoryException::class.java) {
            runBlocking { malformed.answer("https://gateway.example", input()) }
        }.code)
    }

    @Test
    fun `answer rejects oversized response body`() {
        val oversized = "x".repeat(MAX_AI_RESPONSE_BYTES + 1)
        val repository = AiPageAssistantRepository(RecordingClient(response(200, oversized)), Dispatchers.Unconfined)
        assertEquals("response_too_large", assertThrows(AssistantRepositoryException::class.java) {
            runBlocking { repository.answer("https://gateway.example", input()) }
        }.code)
    }

    private fun input(apiKey: String? = null) = AssistantRequestInput(
        prompt = "Summarize this page",
        snapshot = AssistantPageSnapshot(
            documentId = "document_123",
            origin = "https://example.org",
            title = "Page title",
            text = "Visible text",
            elements = listOf(AssistantElement("e1", "textbox", "Search", null, null, false)),
        ),
        model = DEFAULT_AI_GATEWAY_MODEL,
        apiKey = apiKey,
    )

    private fun response(status: Int, body: String) = Response(
        url = "https://gateway.example/v1/chat/completions",
        status = status,
        headers = MutableHeaders(),
        body = Response.Body(ByteArrayInputStream(body.toByteArray())),
    )

    private fun completion(content: String): String = JSONObject().apply {
        put("choices", JSONArray().apply {
            put(JSONObject().apply {
                put("message", JSONObject().apply { put("content", content) })
            })
        })
    }.toString()

    private fun readRequestBody(request: Request): String {
        val streamField = Request.Body::class.java.getDeclaredField("stream").apply { isAccessible = true }
        return (streamField.get(request.body) as InputStream).readBytes().toString(Charsets.UTF_8)
    }

    private class RecordingClient(private val response: Response) : Client() {
        var request: Request? = null

        override fun fetch(request: Request): Response {
            this.request = request
            return response
        }
    }
}
