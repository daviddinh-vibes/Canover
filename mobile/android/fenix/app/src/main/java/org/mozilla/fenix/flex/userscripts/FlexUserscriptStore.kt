/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.userscripts

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * A user-authored JavaScript userscript managed in `Extra settings > Userscripts`.
 */
@Serializable
data class FlexUserscript(
    val id: String,
    val name: String,
    val matchPattern: String = "*://*/*",
    val code: String,
    val enabled: Boolean = true,
)

/**
 * Persistent store and URL wildcard matcher for Canover userscripts.
 */
class FlexUserscriptStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun getAll(): List<FlexUserscript> {
        val raw = prefs.getString(KEY_SCRIPTS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<FlexUserscript>>(raw) }.getOrDefault(emptyList())
    }

    fun save(script: FlexUserscript): FlexUserscript {
        val updated = getAll().filterNot { it.id == script.id } + script
        prefs.edit { putString(KEY_SCRIPTS, json.encodeToString(updated)) }
        scriptRevision.intValue += 1
        return script
    }

    fun setEnabled(id: String, enabled: Boolean) {
        val updated = getAll().map { if (it.id == id) it.copy(enabled = enabled) else it }
        prefs.edit { putString(KEY_SCRIPTS, json.encodeToString(updated)) }
        scriptRevision.intValue += 1
    }

    fun delete(id: String) {
        val updated = getAll().filterNot { it.id == id }
        prefs.edit { putString(KEY_SCRIPTS, json.encodeToString(updated)) }
        scriptRevision.intValue += 1
    }

    /** Returns all enabled userscripts whose [FlexUserscript.matchPattern] matches [url]. */
    fun scriptsForUrl(url: String): List<FlexUserscript> {
        if (url.isBlank() || url == "about:blank") return emptyList()
        return getAll().filter { it.enabled && matchesPattern(it.matchPattern, url) }
    }

    companion object {
        const val PREFS_NAME = "canover_userscripts"
        private const val KEY_SCRIPTS = "userscripts_json"

        /** Incremented whenever userscripts are added, edited, toggled, or deleted. */
        val scriptRevision = mutableIntStateOf(0)

        /**
         * Combines [scripts] into a single properly-encoded `javascript:` URL suitable for
         * `EngineSession.loadUrl(..., LoadUrlFlags.select(ALLOW_JAVASCRIPT_URL))`.
         * Each script runs in its own isolated IIFE with trailing newline before `}` so `//`
         * comments, `#` hex/selectors, `%` signs, and newlines never corrupt execution.
         */
        fun buildJavascriptUrl(scripts: List<FlexUserscript>): String {
            val combined = scripts.joinToString("\n") { script ->
                "(function(){try{\n${script.code}\n}catch(e){console.error('[Userscript]',e);}})();"
            }
            val encoded = combined
                .replace("%", "%25")
                .replace("#", "%23")
                .replace("\r", "%0D")
                .replace("\n", "%0A")
            return "javascript:$encoded"
        }

        // Matches wildcard patterns like all-URLs, subdomain globs, bare domains, or exact URLs.
        fun matchesPattern(pattern: String, url: String): Boolean {
            val trimmed = pattern.trim()
            if (trimmed.isEmpty() || trimmed == "*" || trimmed == "*://*/*") return true
            val effectivePattern = if (!trimmed.contains("://") && !trimmed.contains('*')) {
                "*://*$trimmed*"
            } else {
                trimmed
            }
            val regexStr = buildString {
                append("^")
                effectivePattern.forEach { ch ->
                    when (ch) {
                        '*' -> append(".*")
                        '.', '?', '+', '(', ')', '[', ']', '{', '}', '^', '$', '|', '\\' -> {
                            append('\\').append(ch)
                        }
                        else -> append(ch)
                    }
                }
                append("$")
            }
            return runCatching { Regex(regexStr, RegexOption.IGNORE_CASE).matches(url) }.getOrDefault(false)
        }
    }
}
