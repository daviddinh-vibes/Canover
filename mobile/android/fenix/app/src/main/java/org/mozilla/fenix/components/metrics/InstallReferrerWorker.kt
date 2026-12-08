/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UNUSED_PARAMETER")

package org.mozilla.fenix.components.metrics

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.io.UnsupportedEncodingException
import java.net.URLDecoder
import mozilla.components.support.base.log.logger.Logger
import org.json.JSONException
import org.json.JSONObject
import org.mozilla.fenix.utils.Settings

/** Telemetry install referrer worker is permanently disabled in Canover. */
class InstallReferrerWorker(
    context: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(context, workerParameters) {
    override suspend fun doWork(): Result = Result.success()
}

/**
 * Pure UTM parameter parser retained for compatibility without install referrer telemetry.
 */
data class UTMParams(
    val source: String,
    val medium: String,
    val campaign: String,
    val content: String,
    val term: String,
) {
    companion object {
        const val UTM_SOURCE = "utm_source"
        const val UTM_MEDIUM = "utm_medium"
        const val UTM_CAMPAIGN = "utm_campaign"
        const val UTM_CONTENT = "utm_content"
        const val UTM_TERM = "utm_term"

        /** Try and unpack the install referrer response. */
        fun parseInstallReferrer(installReferrerResponse: String): Map<String, String> {
            val params = mutableMapOf<String, String>()
            for (param in installReferrerResponse.split("&")) {
                val keyValue = param.split("=", limit = 2)
                if (keyValue.size == 2) {
                    params[keyValue[0]] = keyValue[1]
                }
            }
            return params
        }

        /** Extract the [UTMParams] from the install referrer response. */
        fun parseUTMParameters(installReferrerResponse: String): UTMParams {
            val utmParams = parseInstallReferrer(installReferrerResponse)
            return UTMParams(
                source = utmParams[UTM_SOURCE] ?: "",
                medium = utmParams[UTM_MEDIUM] ?: "",
                campaign = utmParams[UTM_CAMPAIGN] ?: "",
                content = utmParams[UTM_CONTENT] ?: "",
                term = utmParams[UTM_TERM] ?: "",
            )
        }

        /** Derive the set of UTM parameters stored in Settings. */
        fun fromSettings(settings: Settings): UTMParams =
            with(settings) {
                UTMParams(
                    source = utmSource,
                    medium = utmMedium,
                    campaign = utmCampaign,
                    content = utmContent,
                    term = utmTerm,
                )
            }
    }

    /** Persist the UTM params into Settings. */
    fun intoSettings(settings: Settings) {
        with(settings) {
            utmSource = source
            utmMedium = medium
            utmCampaign = campaign
            utmTerm = term
            utmContent = content
        }
    }

    /** Returns true if none of the UTM params are set. */
    fun isEmpty(): Boolean =
        source.isBlank() && medium.isBlank() && campaign.isBlank() && term.isBlank() && content.isBlank()

    /** No-op in Canover: install referrer telemetry is disabled. */
    fun recordInstallReferrer(settings: Settings) {
        if (isEmpty()) {
            return
        }
        intoSettings(settings)
    }
}

/**
 * Pure Meta attribution parser retained for compatibility without telemetry.
 */
data class MetaParams(
    val app: String,
    val t: String,
    val data: String,
    val nonce: String,
) {
    companion object {
        private val logger = Logger("MetaParams")
        private const val APP = "app"
        private const val T = "t"
        private const val SOURCE = "source"
        private const val DATA = "data"
        private const val NONCE = "nonce"

        @Suppress("ReturnCount")
        internal fun extractMetaAttribution(contentString: String?): MetaParams? {
            if (contentString.isNullOrBlank()) {
                return null
            }
            val decodedContentString =
                try {
                    URLDecoder.decode(contentString, "UTF-8")
                } catch (e: UnsupportedEncodingException) {
                    logger.error("failed to decode content string", e)
                    return null
                }

            val data: String
            val nonce: String
            val contentJson =
                try {
                    JSONObject(decodedContentString)
                } catch (e: JSONException) {
                    logger.error("content is not JSON", e)
                    return null
                }

            val app = contentJson.optString(APP) ?: ""
            val t = contentJson.optString(T) ?: ""
            val source = contentJson.optJSONObject(SOURCE)
            data = source?.optString(DATA) ?: ""
            nonce = source?.optString(NONCE) ?: ""

            if (data.isBlank() || nonce.isBlank()) {
                return null
            }

            return MetaParams(
                app = app,
                t = t,
                data = data,
                nonce = nonce,
            )
        }
    }

    /** No-op in Canover: Meta attribution telemetry is disabled. */
    fun recordMetaAttribution() = Unit
}
