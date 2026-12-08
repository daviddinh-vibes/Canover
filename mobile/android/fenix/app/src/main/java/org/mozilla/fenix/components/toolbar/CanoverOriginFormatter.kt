/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.toolbar

import java.net.URI
import mozilla.components.support.ktx.util.URLStringUtils

/** A safe two-line address display that keeps the complete host visible above its path. */
internal data class CanoverOriginPresentation(
    val host: CharSequence,
    val pathAndQuery: CharSequence,
)

/** Splits only ordinary, parseable HTTP(S) addresses; callers keep the existing display on every fallback. */
internal object CanoverOriginFormatter {
    fun split(url: CharSequence): CanoverOriginPresentation? {
        val rawUrl = url.toString()
        if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://")) return null

        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return null
        if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank() || uri.rawUserInfo != null) {
            return null
        }

        val authority = uri.rawAuthority ?: return null
        // Fenix's usual compact address display also strips a leading `www.`. This surface promises
        // the complete host, so use lossless formatting and remove only the scheme here.
        val schemePrefix = "${uri.scheme}://"
        val formattedUrl = URLStringUtils.toLosslessDisplayUrl(rawUrl)
        val hostStart = schemePrefix.length
        val hostEnd = hostStart + authority.length
        if (!formattedUrl.startsWith("$schemePrefix$authority") || hostEnd > formattedUrl.length) {
            return null
        }
        val pathAndQuery = URLStringUtils.toDisplayUrl(formattedUrl.substring(hostEnd))
        if (pathAndQuery.isEmpty()) return null

        return CanoverOriginPresentation(
            host = formattedUrl.subSequence(hostStart, hostEnd),
            pathAndQuery = pathAndQuery,
        )
    }
}
