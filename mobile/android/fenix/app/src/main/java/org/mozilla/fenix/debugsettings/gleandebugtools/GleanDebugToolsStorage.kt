/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.debugsettings.gleandebugtools

import android.content.Intent
import org.mozilla.fenix.utils.Settings

/** A storage used to access the Glean debug tools APIs (disabled in Canover). */
interface GleanDebugToolsStorage {

    /** Toggle whether to log pings to console. */
    fun setLogPings(enabled: Boolean)

    /**
     * Send a ping.
     *
     * @param pingType The type of ping to submit.
     * @param debugViewTag The debug tag to use for the ping.
     */
    fun sendPing(pingType: String, debugViewTag: String)

    /** Clear any debug view tag persisted across app restarts. */
    fun clearPersistedDebugViewTag()
}

/**
 * No-op storage for [GleanDebugToolsMiddleware] after Glean removal in Canover.
 */
class DefaultGleanDebugToolsStorage(private val settings: Settings) : GleanDebugToolsStorage {
    override fun setLogPings(enabled: Boolean) = Unit

    override fun sendPing(pingType: String, debugViewTag: String) = Unit

    override fun clearPersistedDebugViewTag() {
        if (settings.gleanDebugViewTag.isNotEmpty()) {
            settings.gleanDebugViewTag = ""
        }
    }

    /** @see [DefaultGleanDebugToolsStorage]. */
    companion object {
        /** Intent extra for opting in to keep the debug view tag across app restarts. */
        const val PERSIST_DEBUG_VIEW_TAG_EXTRA = "persistDebugViewTag"

        /** Get all the types of pings that can be submitted. */
        fun getPingTypes(): Set<String> = emptySet()

        fun persistDebugViewTagIfRequested(intent: Intent, settings: Settings) = Unit

        fun restorePersistedDebugViewTag(settings: Settings) = Unit
    }
}
