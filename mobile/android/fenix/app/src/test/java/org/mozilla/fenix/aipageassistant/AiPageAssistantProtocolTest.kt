/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.junit.Test
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiPageAssistantProtocolTest {
    @Test
    fun `parseEnvelope accepts current version and rejects unknown or malformed envelopes`() {
        val valid = json("v" to 1, "id" to "request_123", "kind" to "snapshot", "payload" to JSONObject())
        assertEquals("snapshot", AiPageAssistantProtocol.parseEnvelope(valid).kind)

        assertEquals("unsupported_version", assertThrows(ProtocolException::class.java) {
            AiPageAssistantProtocol.parseEnvelope(json("v" to 2, "id" to "request_123", "kind" to "snapshot", "payload" to JSONObject()))
        }.code)
        assertEquals("invalid_request_id", assertThrows(ProtocolException::class.java) {
            AiPageAssistantProtocol.parseEnvelope(json("v" to 1, "id" to "x", "kind" to "snapshot", "payload" to JSONObject()))
        }.code)
        assertEquals("unknown_message_kind", assertThrows(ProtocolException::class.java) {
            AiPageAssistantProtocol.parseEnvelope(json("v" to 1, "id" to "request_123", "kind" to "execute", "payload" to JSONObject()))
        }.code)
    }

    @Test
    fun `parseSnapshot bounds page data and filters sensitive or malformed controls`() {
        val rawElements = jsonArray(
            element("e1", "button", "Continue"),
            element("e2", "textbox", "Account password", type = "password"),
            element("e3", "textbox", "Card number"),
            element("e4", "file", "Upload file"),
            element("bad id", "button", "Invalid"),
        )
        repeat(50) { index -> rawElements.put(element("e${index + 10}", "link", "Link $index")) }
        val payload = json(
            "documentId" to "document_123",
            "origin" to "https://example.org/",
            "title" to "Page title",
            "text" to "x".repeat(MAX_PAGE_TEXT_CHARS + 50),
            "elements" to rawElements,
        )

        val snapshot = AiPageAssistantProtocol.parseSnapshot(envelope("request_123", "snapshot", payload))

        assertEquals("https://example.org", snapshot.origin)
        assertEquals(MAX_PAGE_TEXT_CHARS, snapshot.text.length)
        assertTrue(snapshot.elements.size <= MAX_PAGE_ELEMENTS)
        assertTrue(snapshot.elements.all { it.id !in setOf("e2", "e3", "e4", "bad id") })
        assertEquals("Continue", snapshot.elements.first().label)
    }

    @Test
    fun `parseSnapshot rejects non-origin URLs and invalid document identifiers`() {
        val invalidOrigin = snapshotPayload().apply { put("origin", "https://user:secret@example.org/path") }
        assertEquals("invalid_page_origin", assertThrows(ProtocolException::class.java) {
            AiPageAssistantProtocol.parseSnapshot(envelope("request_123", "snapshot", invalidOrigin))
        }.code)

        val invalidDocument = snapshotPayload().apply { put("documentId", "short") }
        assertEquals("invalid_document_id", assertThrows(ProtocolException::class.java) {
            AiPageAssistantProtocol.parseSnapshot(envelope("request_123", "snapshot", invalidDocument))
        }.code)
    }

    @Test
    fun `parseModelAnswer accepts safe v1 proposals tied to the current snapshot`() {
        val answer = AiPageAssistantProtocol.parseModelAnswer(
            json(
                "version" to 1,
                "reply" to "I found the next button.",
                "actions" to jsonArray(
                    json("type" to "click", "elementId" to "e1", "reason" to "Continue"),
                    json("type" to "openUrl", "url" to "https://example.org/help", "reason" to "Open help"),
                ),
            ).toString(),
            snapshot(),
        )

        assertEquals("I found the next button.", answer.reply)
        assertEquals(2, answer.actions.size)
        assertTrue(answer.actions.first() is AssistantAction.Click)
        assertTrue(answer.actions.last() is AssistantAction.OpenUrl)
    }

    @Test
    fun `parseModelAnswer strips markdown fences and accepts id alias with default reason`() {
        val fenced = """
            ```json
            {"reply":"Clicking Continue.","actions":[{"type":"click","id":"e1"}]}
            ```
        """.trimIndent()
        val answer = AiPageAssistantProtocol.parseModelAnswer(fenced, snapshot())

        assertEquals("Clicking Continue.", answer.reply)
        assertEquals(1, answer.actions.size)
        val click = answer.actions.first() as AssistantAction.Click
        assertEquals("e1", click.elementId)
        assertEquals("Requested action", click.reason)
    }

    @Test
    fun `parseModelAnswer rejects unknown types stale IDs unsafe URLs and CSS`() {
        assertRejected(action("futureAction", ""), "unknown_action")
        assertRejected(action("click", "\"elementId\":\"e999\""), "stale_element_id")
        assertRejected(action("openUrl", "\"url\":\"javascript:alert(1)\""), "unsupported_url")
        assertRejected(action("injectCss", "\"css\":\"body { background: url(https://evil.invalid/x) }\""), "unsupported_css")
        assertRejected(action("injectCss", "\"css\":\"@import url(https://evil.invalid/x);\""), "unsupported_css")
    }

    @Test
    fun `parseModelAnswer never allows filling a submit-like or non-input element`() {
        val submitSnapshot = snapshot(elements = listOf(AssistantElement("e1", "textbox", "Search", null, null, true)))
        val fill = json(
            "version" to 1,
            "reply" to "",
            "actions" to jsonArray(json("type" to "fillInput", "elementId" to "e1", "value" to "query", "reason" to "Search")),
        )
        assertEquals("unsupported_input_target", assertThrows(ProtocolException::class.java) {
            AiPageAssistantProtocol.parseModelAnswer(fill.toString(), submitSnapshot)
        }.code)
    }

    @Test
    fun `parseModelAnswer rejects oversized replies action lists and malformed JSON`() {
        val tooManyActions = JSONArray()
        repeat(MAX_ASSISTANT_ACTIONS + 1) {
            tooManyActions.put(json("type" to "click", "elementId" to "e1", "reason" to "Click"))
        }
        assertRejected(
            json("version" to 1, "reply" to "", "actions" to tooManyActions).toString(),
            "too_many_actions",
        )
        assertRejected(
            json("version" to 1, "reply" to "x".repeat(MAX_ASSISTANT_REPLY_CHARS + 1)).toString(),
            "reply_too_large",
        )
        assertRejected("not json", "invalid_response")
    }

    @Test
    fun `envelope builder always uses current protocol version`() {
        assertEquals(ASSISTANT_PROTOCOL_VERSION, AiPageAssistantProtocol.envelope("request_123", "inspect", JSONObject()).getInt("v"))
    }

    private fun assertRejected(content: String, expectedCode: String) {
        assertEquals(expectedCode, assertThrows(ProtocolException::class.java) {
            AiPageAssistantProtocol.parseModelAnswer(content, snapshot())
        }.code)
    }

    private fun action(type: String, fields: String): String {
        val optionalFields = fields.takeIf { it.isNotBlank() }?.let { ",$it" }.orEmpty()
        return """{"version":1,"reply":"","actions":[{"type":"$type"$optionalFields,"reason":"Test"}]}"""
    }

    private fun envelope(id: String, kind: String, payload: JSONObject) =
        AiPageAssistantProtocol.parseEnvelope(
            json("v" to 1, "id" to id, "kind" to kind, "payload" to payload),
        )

    private fun snapshotPayload() = json(
        "documentId" to "document_123",
        "origin" to "https://example.org",
        "title" to "Title",
        "text" to "Body",
        "elements" to JSONArray(),
    )

    private fun snapshot(elements: List<AssistantElement> = listOf(AssistantElement("e1", "button", "Continue", null, null, false))) =
        AssistantPageSnapshot("document_123", "https://example.org", "Title", "Body", elements)

    private fun element(id: String, role: String, label: String, type: String? = null) = json(
        "id" to id,
        "role" to role,
        "label" to label,
        "type" to type,
        "placeholder" to JSONObject.NULL,
        "submitLike" to false,
    )

    private fun json(vararg fields: Pair<String, Any?>) = JSONObject().apply {
        fields.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) }
    }

    private fun jsonArray(vararg values: Any) = JSONArray().apply {
        values.forEach { put(it) }
    }
}
