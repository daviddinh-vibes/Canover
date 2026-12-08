/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.content.Intent
import android.net.Uri
import java.net.URLDecoder
import java.util.Locale
import org.json.JSONObject

/**
 * Per-domain exception rules for the "Open links in apps" setting.
 *
 * Each normalized website domain maps to one of the preference mode keys:
 * - `pref_key_open_links_in_apps_always`
 * - `pref_key_open_links_in_apps_ask`
 * - `pref_key_open_links_in_apps_never`
 */
object OpenLinksInAppsExceptions {

    private val COMMON_SUBDOMAIN_PREFIXES = listOf("www.", "m.", "mobile.", "maps.")
    private val VALID_HOST_CHARS = Regex("^[a-z0-9.-]+$")
    private val FALLBACK_URL_PARAM = Regex("(?:^|;)S\\.browser_fallback_url=([^;]+)")

    /**
     * Normalizes a user-entered domain or URL into a canonical lowercase hostname.
     *
     * Leading `www.` is stripped so `www.example.com` and `example.com` share one rule, while
     * distinct subdomains such as `music.youtube.com` are preserved when explicitly entered.
     *
     * @return The normalized domain, or `null` if [rawInput] does not contain a valid domain.
     */
    fun normalizeDomain(rawInput: String): String? {
        var candidate = rawInput.trim().lowercase(Locale.ROOT)
        if (candidate.isEmpty() || candidate.any { it.isWhitespace() }) return null

        if (candidate.contains("://")) {
            val parsedHost = runCatching { Uri.parse(candidate).host }.getOrNull()
            candidate = if (!parsedHost.isNullOrBlank()) {
                parsedHost.lowercase(Locale.ROOT)
            } else {
                candidate.substringAfter("://")
            }
        }

        // Strip userinfo, path, query, fragment, and port if present.
        candidate = candidate
            .substringAfterLast('@')
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .trim('.')

        if (candidate.startsWith("www.")) {
            candidate = candidate.removePrefix("www.").trim('.')
        }

        if (candidate.isEmpty() || candidate.contains("..")) return null
        if (!VALID_HOST_CHARS.matches(candidate)) return null
        if (candidate.startsWith('-') || candidate.endsWith('-')) return null

        val labels = candidate.split('.')
        if (labels.size < 2 && candidate != "localhost") return null
        if (labels.any { it.isEmpty() || it.startsWith('-') || it.endsWith('-') }) return null

        return candidate
    }

    /**
     * Extracts candidate hostnames from a navigated [url], including `intent://` data URIs and
     * `S.browser_fallback_url` parameters.
     */
    fun extractCandidateHosts(url: String): List<String> {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return emptyList()

        val hosts = LinkedHashSet<String>()

        fun addHost(rawHost: String?) {
            val cleaned = rawHost
                ?.trim()
                ?.trim('.')
                ?.lowercase(Locale.ROOT)
                ?.takeIf { it.isNotEmpty() }
                ?: return
            hosts.add(cleaned)
        }

        runCatching { Uri.parse(trimmed).host }.getOrNull()?.let(::addHost)

        if (trimmed.startsWith("intent:", ignoreCase = true)) {
            runCatching {
                val parsedIntent = Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME)
                addHost(parsedIntent.data?.host)
                val fallback = parsedIntent.getStringExtra("browser_fallback_url")
                if (!fallback.isNullOrBlank()) {
                    addHost(Uri.parse(fallback).host)
                }
            }
            FALLBACK_URL_PARAM.find(trimmed)?.groupValues?.getOrNull(1)?.let { encodedFallback ->
                val decoded = runCatching { URLDecoder.decode(encodedFallback, "UTF-8") }.getOrNull()
                if (!decoded.isNullOrBlank()) {
                    addHost(runCatching { Uri.parse(decoded).host }.getOrNull())
                }
            }
        }

        if (hosts.isEmpty()) {
            normalizeDomain(trimmed)?.let(::addHost)
        }

        return hosts.toList()
    }

    /**
     * Returns the configured exception mode preference key for [url], or `null` if no exception
     * matches. More specific subdomain rules take precedence over parent domain rules.
     */
    fun matchExceptionMode(
        url: String?,
        exceptions: Map<String, String>,
        validModes: Set<String>? = null,
    ): String? {
        if (url.isNullOrBlank() || exceptions.isEmpty()) return null
        val candidateHosts = extractCandidateHosts(url)
        if (candidateHosts.isEmpty()) return null

        for (rawHost in candidateHosts) {
            val host = rawHost.lowercase(Locale.ROOT).trim('.')
            val strippedHost = stripCommonSubdomain(host)

            // 1. Exact host match (e.g. music.youtube.com).
            exceptions[host]?.takeIf { validModes == null || it in validModes }?.let { return it }

            // 2. Common mobile/web prefix stripped match (e.g. www.youtube.com / m.youtube.com -> youtube.com).
            exceptions[strippedHost]?.takeIf { validModes == null || it in validModes }?.let { return it }

            // 3. Longest parent domain suffix match (e.g. old.reddit.com -> reddit.com).
            val suffixMatch = exceptions.entries
                .asSequence()
                .filter { (_, mode) -> validModes == null || mode in validModes }
                .filter { (domain, _) ->
                    val normDomain = domain.lowercase(Locale.ROOT).trim('.')
                    host == normDomain ||
                        host.endsWith(".$normDomain") ||
                        strippedHost == normDomain ||
                        strippedHost.endsWith(".$normDomain")
                }
                .maxByOrNull { it.key.length }
                ?.value
            if (suffixMatch != null) {
                return suffixMatch
            }
        }
        return null
    }

    /** Parses the stored JSON map of domain -> mode preference key, sorted by domain. */
    fun parseExceptions(
        rawJson: String?,
        validModes: Set<String>? = null,
    ): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(rawJson)
            val entries = mutableListOf<Pair<String, String>>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val rawDomain = keys.next()
                val domain = normalizeDomain(rawDomain) ?: continue
                val mode = json.optString(rawDomain, "").trim()
                if (mode.isEmpty()) continue
                if (validModes != null && mode !in validModes) continue
                entries.add(domain to mode)
            }
            entries.sortedBy { it.first }.toMap(LinkedHashMap())
        }.getOrDefault(emptyMap())
    }

    /** Serializes a map of domain -> mode preference key into a deterministic JSON string. */
    fun serializeExceptions(exceptions: Map<String, String>): String {
        if (exceptions.isEmpty()) return ""
        val json = JSONObject()
        for ((rawDomain, mode) in exceptions.entries.sortedBy { it.key }) {
            val domain = normalizeDomain(rawDomain) ?: continue
            if (mode.isNotBlank()) {
                json.put(domain, mode)
            }
        }
        return if (json.length() == 0) "" else json.toString()
    }

    private fun stripCommonSubdomain(host: String): String {
        for (prefix in COMMON_SUBDOMAIN_PREFIXES) {
            if (host.startsWith(prefix) && host.length > prefix.length) {
                return host.removePrefix(prefix)
            }
        }
        return host
    }
}
