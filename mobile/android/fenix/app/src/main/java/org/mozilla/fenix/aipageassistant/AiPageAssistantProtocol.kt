/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import java.net.URI
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal const val ASSISTANT_PROTOCOL_VERSION = 1
internal const val MAX_ASSISTANT_MESSAGE_CHARS = 16_384
internal const val MAX_PAGE_TEXT_CHARS = 10_000
internal const val MAX_PAGE_ELEMENTS = 40
internal const val MAX_ASSISTANT_REPLY_CHARS = 8_000
internal const val MAX_ASSISTANT_ACTIONS = 8
internal const val MAX_ACTION_VALUE_CHARS = 2_000
internal const val MAX_ACTION_CSS_CHARS = 4_000

internal data class AssistantElement(
    val id: String,
    val role: String,
    val label: String,
    val type: String?,
    val placeholder: String?,
    val submitLike: Boolean,
)

internal data class AssistantPageSnapshot(
    val documentId: String,
    val origin: String,
    val title: String,
    val text: String,
    val elements: List<AssistantElement>,
)

internal sealed interface AssistantAction {
    val reason: String

    data class OpenUrl(val url: String, override val reason: String) : AssistantAction
    data class Click(val elementId: String, override val reason: String) : AssistantAction
    data class FillInput(val elementId: String, val value: String, override val reason: String) : AssistantAction
    data class InjectCss(val css: String, override val reason: String) : AssistantAction
    data class RemoveElement(val elementId: String, override val reason: String) : AssistantAction
    data class ExtractText(val elementId: String, override val reason: String) : AssistantAction
}

internal data class AssistantAnswer(
    val reply: String,
    val actions: List<AssistantAction>,
)

internal data class AssistantEnvelope(
    val id: String,
    val kind: String,
    val payload: JSONObject,
)

internal object AiPageAssistantProtocol {
    private val requestIdPattern = Regex("^[A-Za-z0-9_-]{8,80}$")
    private val elementIdPattern = Regex("^[A-Za-z0-9_-]{1,64}$")
    private val sensitiveTypePattern = Regex("password|one-time|otp|cc-|credit|payment|file", RegexOption.IGNORE_CASE)
    private val sensitiveLabelPattern = Regex(
        "password|passcode|one.time|verification code|security code|credit card|card number|cvv|cvc|payment",
        RegexOption.IGNORE_CASE,
    )

    @Throws(ProtocolException::class)
    fun parseEnvelope(value: Any): AssistantEnvelope {
        val json = value as? JSONObject ?: throw ProtocolException("invalid_message")
        if (json.toString().length > MAX_ASSISTANT_MESSAGE_CHARS) throw ProtocolException("message_too_large")
        if (json.optInt("v", -1) != ASSISTANT_PROTOCOL_VERSION) throw ProtocolException("unsupported_version")
        val id = json.optString("id")
        if (!requestIdPattern.matches(id)) throw ProtocolException("invalid_request_id")
        val kind = json.optString("kind")
        if (kind !in setOf("snapshot", "actionResult", "error")) throw ProtocolException("unknown_message_kind")
        val payload = json.optJSONObject("payload") ?: throw ProtocolException("invalid_payload")
        return AssistantEnvelope(id, kind, payload)
    }

    @Throws(ProtocolException::class)
    fun parseSnapshot(envelope: AssistantEnvelope): AssistantPageSnapshot {
        if (envelope.kind != "snapshot") throw ProtocolException("unexpected_message_kind")
        val payload = envelope.payload
        val documentId = payload.optString("documentId")
        if (!requestIdPattern.matches(documentId)) throw ProtocolException("invalid_document_id")
        val origin = parseHttpsOrHttpUrl(payload.optString("origin"), requireOriginOnly = true)
            ?: throw ProtocolException("invalid_page_origin")
        val title = payload.optString("title").take(256)
        val text = payload.optString("text").take(MAX_PAGE_TEXT_CHARS)
        val rawElements = payload.optJSONArray("elements") ?: JSONArray()
        val elements = buildList {
            for (index in 0 until minOf(rawElements.length(), MAX_ASSISTANT_ELEMENTS)) {
                val element = rawElements.optJSONObject(index) ?: continue
                val id = element.optString("id")
                val role = element.optString("role").lowercase().take(32)
                val label = element.optString("label").trim().take(160)
                val type = element.optString("type").takeIf { it.isNotBlank() && it != "null" }?.take(32)
                val placeholder = element.optString("placeholder")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.take(120)
                if (!elementIdPattern.matches(id) || role !in ALLOWED_ROLES || label.isBlank()) continue
                if (element.optBoolean("sensitive", false) || type?.let(sensitiveTypePattern::containsMatchIn) == true) continue
                if (sensitiveLabelPattern.containsMatchIn(label)) continue
                add(
                    AssistantElement(
                        id = id,
                        role = role,
                        label = label,
                        type = type,
                        placeholder = placeholder,
                        submitLike = element.optBoolean("submitLike", false),
                    ),
                )
            }
        }.distinctBy { it.id }
        return AssistantPageSnapshot(documentId, origin, title, text, elements)
    }

    @Throws(ProtocolException::class)
    fun parseModelAnswer(content: String, snapshot: AssistantPageSnapshot): AssistantAnswer {
        if (content.length > MAX_ASSISTANT_REPLY_CHARS + MAX_ACTION_CSS_CHARS * 2) {
            throw ProtocolException("response_too_large")
        }
        val json = extractJsonObject(content) ?: throw ProtocolException("invalid_response")
        if (json.has("version") && json.optInt("version", -1) != ASSISTANT_PROTOCOL_VERSION) {
            throw ProtocolException("unsupported_version")
        }
        val reply = json.optString("reply")
        if (reply.length > MAX_ASSISTANT_REPLY_CHARS) throw ProtocolException("reply_too_large")
        val rawActions = json.optJSONArray("actions") ?: JSONArray()
        if (rawActions.length() > MAX_ASSISTANT_ACTIONS) throw ProtocolException("too_many_actions")
        val elements = snapshot.elements.associateBy { it.id }
        val actions = buildList {
            for (index in 0 until rawActions.length()) {
                val item = rawActions.optJSONObject(index) ?: throw ProtocolException("invalid_action")
                val reason = item.optString("reason").trim().take(240).ifBlank { "Requested action" }
                val rawElementId = item.optString("elementId").ifBlank { item.optString("id") }
                val action = when (item.optString("type")) {
                    "openUrl" -> {
                        val url = parseHttpsOrHttpUrl(item.optString("url"))
                            ?: throw ProtocolException("unsupported_url")
                        AssistantAction.OpenUrl(url, reason)
                    }
                    "click" -> {
                        val id = validatedElementId(rawElementId, elements)
                        AssistantAction.Click(id, reason)
                    }
                    "fillInput" -> {
                        val id = validatedElementId(rawElementId, elements)
                        val element = elements.getValue(id)
                        if (element.role !in setOf("textbox", "searchbox", "combobox") || element.submitLike) {
                            throw ProtocolException("unsupported_input_target")
                        }
                        val value = item.optString("value")
                        if (value.length > MAX_ACTION_VALUE_CHARS) throw ProtocolException("action_value_too_large")
                        AssistantAction.FillInput(id, value, reason)
                    }
                    "injectCss" -> {
                        val css = item.optString("css")
                        if (css.isBlank() || css.length > MAX_ACTION_CSS_CHARS || unsafeCssPattern.containsMatchIn(css)) {
                            throw ProtocolException("unsupported_css")
                        }
                        AssistantAction.InjectCss(css, reason)
                    }
                    "removeElement" -> AssistantAction.RemoveElement(
                        validatedElementId(rawElementId, elements),
                        reason,
                    )
                    "extractText" -> AssistantAction.ExtractText(
                        validatedElementId(rawElementId, elements),
                        reason,
                    )
                    else -> throw ProtocolException("unknown_action")
                }
                add(action)
            }
        }
        return AssistantAnswer(reply.take(MAX_ASSISTANT_REPLY_CHARS), actions)
    }

    private fun extractJsonObject(content: String): JSONObject? {
        val trimmed = content.trim()
        val unfenced =
            if (trimmed.startsWith("```")) {
                trimmed
                    .removePrefix("```json")
                    .removePrefix("```JSON")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
            } else {
                trimmed
            }
        runCatching { return JSONObject(unfenced) }
        val start = unfenced.indexOf('{')
        val end = unfenced.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return runCatching { JSONObject(unfenced.substring(start, end + 1)) }.getOrNull()
        }
        return null
    }

    fun envelope(id: String, kind: String, payload: JSONObject): JSONObject = JSONObject().apply {
        put("v", ASSISTANT_PROTOCOL_VERSION)
        put("id", id)
        put("kind", kind)
        put("payload", payload)
    }

    private fun validatedElementId(id: String, elements: Map<String, AssistantElement>): String {
        if (!elementIdPattern.matches(id) || id !in elements) throw ProtocolException("stale_element_id")
        return id
    }

    private fun parseHttpsOrHttpUrl(value: String, requireOriginOnly: Boolean = false): String? {
        return runCatching {
            val uri = URI(value)
            val scheme = uri.scheme?.lowercase()
            if (scheme !in setOf("http", "https") || uri.host.isNullOrBlank() || uri.userInfo != null) return null
            if (uri.fragment != null) return null
            if (requireOriginOnly && (uri.rawPath.orEmpty().isNotEmpty() && uri.rawPath != "/" || uri.rawQuery != null)) {
                return null
            }
            uri.normalize().toASCIIString().trimEnd('/').let { normalized ->
                if (requireOriginOnly) {
                    val normalizedUri = URI(normalized)
                    "${normalizedUri.scheme}://${normalizedUri.rawAuthority}"
                } else {
                    normalized
                }
            }
        }.getOrNull()
    }

    private val unsafeCssPattern = Regex("@import|url\\s*\\(|expression\\s*\\(|-moz-binding|behavior\\s*:", RegexOption.IGNORE_CASE)

    private val ALLOWED_ROLES = setOf("button", "link", "textbox", "searchbox", "combobox", "checkbox", "radio")
    private const val MAX_ASSISTANT_ELEMENTS = MAX_PAGE_ELEMENTS
}

internal class ProtocolException(val code: String) : Exception(code)
