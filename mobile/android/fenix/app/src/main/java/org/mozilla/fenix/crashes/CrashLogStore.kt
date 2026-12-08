/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.crashes

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import mozilla.components.concept.base.crash.Breadcrumb
import mozilla.components.lib.crash.Crash
import mozilla.components.lib.crash.service.CrashReporterService
import org.mozilla.fenix.R
import org.mozilla.geckoview.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Canover's B-lite crash reporting (audit decision, S-07): crashes are written as plain text
 * into a ring buffer under [DIR_NAME] inside the app's cache directory (system-evictable) and
 * never leave the device. The only way out is the explicit share action in Extra settings.
 *
 * The store is registered as the app's only [CrashReporterService], replacing the upstream
 * Socorro/Sentry/Glean services; nothing uploads anywhere.
 *
 * Exception: on debug builds, [emitToDeveloperLogcat] additionally emits a minimal single-line
 * report (OS, device model, user description when provided, error) via [DeveloperCrashReport]
 * to logcat, which the owner's Mac collects over adb. Release builds never emit.
 *
 * Text only: crash type, time, app version, Android version, device model, locale, free
 * storage and the Java stack trace (native crashes are recorded by type and process only -
 * minidumps are deliberately not kept). The store is capped at [MAX_TOTAL_BYTES] with the
 * oldest files deleted first.
 */
class CrashLogStore(
    private val context: Context,
    private val isEnabled: () -> Boolean = { true },
) : CrashReporterService {

    override val id: String = "canover.crashlog"
    override val name: String = "Canover local crash log"

    private val dir: File
        get() = File(context.cacheDir, DIR_NAME).apply { mkdirs() }

    private val exportDir: File
        get() = File(context.cacheDir, EXPORT_DIR_NAME).apply { mkdirs() }

    /** All kept crash logs, newest first. */
    fun logs(): List<File> =
        dir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
            ?.sortedByDescending { it.name }
            ?: emptyList()

    fun totalBytes(): Long = logs().sumOf { it.length() }

    /** The most recent crash log, or null when none exists. */
    fun newest(): File? = logs().firstOrNull()

    /** Removes all stored crash logs and any temporary share exports. */
    fun clear() {
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        exportDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    /** Builds the share intent for the newest log; null when there is nothing to share. */
    fun shareIntent(): Intent? = shareIntent(userDescription = null)

    /**
     * Builds the share intent for the newest log, optionally prepending a user-entered note to an
     * ephemeral export copy inside [EXPORT_DIR_NAME] (leaving the stored log untouched).
     */
    fun shareIntent(userDescription: String?): Intent? {
        if (!isEnabled()) return null
        val file = newest() ?: return null
        emitToDeveloperLogcat(error = signatureLineOf(file) ?: file.name, userDescription = userDescription)
        val shareFile = buildExportFileIfNeeded(file, userDescription) ?: file
        val uri = FileProvider.getUriForFile(context, authority(), shareFile)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** The stored signature ("Type"/"Signature" header) of a crash log, for single-line reports. */
    private fun signatureLineOf(file: File): String? =
        runCatching {
            file.useLines { lines ->
                lines.take(HEADER_LINES)
                    .firstOrNull { it.startsWith(SIGNATURE_PREFIX) }
                    ?.removePrefix(SIGNATURE_PREFIX)
            }
        }.getOrNull()

    /**
     * Developer crash channel for owner-run debug builds: emits a minimal single-line report
     * (OS, device model, user description when provided, error) via [DeveloperCrashReport] to
     * logcat, which the owner's Mac picks up over adb. Release builds never emit anything.
     */
    private fun emitToDeveloperLogcat(error: String, userDescription: String? = null) {
        DeveloperCrashReport.emit(error, userDescription)
    }

    private fun buildExportFileIfNeeded(source: File, userDescription: String?): File? {
        val note = userDescription?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val sanitizedNote = redactForLog(note.take(MAX_DESCRIPTION_CHARS))
        return runCatching {
            exportDir.listFiles()?.forEach { it.delete() }
            val exportFile = File(exportDir, source.name)
            exportFile.writeText(
                buildString {
                    appendLine("User description:")
                    appendLine(sanitizedNote)
                    appendLine()
                    append(source.readText())
                },
            )
            exportFile
        }.getOrNull()
    }

    override fun createCrashReportUrl(identifier: String): String? = null

    override fun report(crash: Crash.UncaughtExceptionCrash): String? {
        emitToDeveloperLogcat(errorOf(crash.throwable))
        if (!isEnabled()) return null
        return write(
            type = "uncaught exception (${crash.throwable.javaClass.name})",
            signature = signatureOf(crash.throwable),
            detail = crash.throwable.stackTraceToString(),
            crash.timestamp,
            crash.breadcrumbs,
        )
    }

    override fun report(crash: Crash.NativeCodeCrash): String? {
        emitToDeveloperLogcat(error = "native crash (process: ${crash.processType ?: "unknown"})")
        if (!isEnabled()) return null
        return write(
            type = "native crash (process: ${crash.processType ?: "unknown"}, " +
                "visibility: ${crash.processVisibility ?: "unknown"})",
            signature = "native@${crash.processType ?: "unknown"}",
            detail = "Native crash; minidump suppressed by Canover B-lite crash logging.",
            crash.timestamp,
            crash.breadcrumbs,
        )
    }

    /**
     * Caught exceptions are diagnostics, not crashes, and some repeat on every launch (the
     * dormant account stack does). Only the first occurrence of each distinct failure is kept,
     * so they cannot crowd real crashes out of the ring buffer.
     */
    override fun report(throwable: Throwable, breadcrumbs: ArrayList<Breadcrumb>): String? {
        val signature = signatureOf(throwable)
        if (hasLogWithSignature(signature)) return null
        emitToDeveloperLogcat(errorOf(throwable))
        if (!isEnabled()) return null
        return write(
            type = "caught exception (${throwable.javaClass.name})",
            signature = signature,
            detail = throwable.stackTraceToString(),
            System.currentTimeMillis(),
            breadcrumbs,
        )
    }

    /** Exception class plus its throwing frame: identifies "the same failure" across launches. */
    private fun signatureOf(throwable: Throwable): String {
        val frame = throwable.stackTrace.firstOrNull()
            ?.let { "${it.className}.${it.methodName}:${it.lineNumber}" }
            ?: "no-frame"
        return "${throwable.javaClass.name}@$frame"
    }

    /** Single-line "error" field for the developer report: type, message, throwing frame. */
    private fun errorOf(throwable: Throwable): String =
        signatureOf(throwable) +
            (throwable.message?.takeIf { it.isNotBlank() }?.let { ": ${it.replace('\n', ' ')}" } ?: "")

    private fun hasLogWithSignature(signature: String): Boolean {
        val line = "$SIGNATURE_PREFIX$signature"
        return logs().any { file ->
            runCatching {
                file.useLines { lines -> lines.take(HEADER_LINES).any { it == line } }
            }.getOrDefault(false)
        }
    }

    private fun write(
        type: String,
        signature: String,
        detail: String,
        timestamp: Long,
        breadcrumbs: List<Breadcrumb>,
    ): String? =
        runCatching {
            // Millisecond resolution keeps the name-based newest-first ordering of [logs] true to
            // time; the random suffix stops same-millisecond crashes overwriting each other.
            val name = fileNameFormat.format(Date(timestamp)) + "-" +
                Integer.toHexString((0..0xFFFF).random()) + ".txt"
            val file = File(dir, name)
            file.writeText(buildString {
                appendLine("Canover crash log")
                appendLine("Time: $timestamp")
                appendLine("Type: $type")
                appendLine("$SIGNATURE_PREFIX$signature")
                appendLine("App: ${context.getString(R.string.app_name)} ${BuildConfig.MOZ_APP_VERSION} (${BuildConfig.MOZ_UPDATE_CHANNEL})")
                appendLine("Android: ${android.os.Build.VERSION.RELEASE} (${android.os.Build.VERSION.SDK_INT})")
                appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                appendLine("Locale: ${Locale.getDefault()}")
                appendLine("Free storage: ${context.cacheDir.usableBytes()}")
                if (breadcrumbs.isNotEmpty()) {
                    appendLine("Breadcrumbs (last ${breadcrumbs.size}):")
                    breadcrumbs.takeLast(MAX_BREADCRUMBS).forEach {
                        appendLine(
                            "  " + it.copy(
                                message = redactForLog(it.message),
                                data = it.data.mapValues { (_, value) -> redactForLog(value) },
                            ),
                        )
                    }
                }
                appendLine()
                appendLine(redactForLog(detail).take(MAX_DETAIL_CHARS))
            })
            enforceCap()
            file.name
        }.getOrNull()

    private fun File.usableBytes(): Long = runCatching { usableSpace }.getOrDefault(-1)

    /** Deletes the oldest logs until the store fits the cap; always keeps the newest one. */
    private fun enforceCap() {
        val logs = logs()
        val newest = logs.firstOrNull() ?: return
        var total = logs.sumOf { it.length() }
        for (file in logs.asReversed()) {
            if (total <= MAX_TOTAL_BYTES || file == newest) break
            // Read the size first: a deleted file reports a length of 0.
            val length = file.length()
            if (runCatching { file.delete() }.getOrDefault(false)) {
                total -= length
            }
        }
    }

    private fun authority(): String = "${context.packageName}.fileprovider"

    companion object {
        private const val DIR_NAME = "crash-logs"
        private const val EXPORT_DIR_NAME = "crash-logs-export"
        private const val MAX_TOTAL_BYTES = 512 * 1024L
        private const val MAX_BREADCRUMBS = 20
        private const val MAX_DETAIL_CHARS = 60_000
        private const val MAX_DESCRIPTION_CHARS = 2_000
        private const val SIGNATURE_PREFIX = "Signature: "

        /** The signature line sits in the first few header lines of every log. */
        private const val HEADER_LINES = 6
        private val fileNameFormat = SimpleDateFormat("'crash-'yyyyMMdd-HHmmss-SSS", Locale.US)

        /** Cap used by the store, exposed for settings summaries and tests. */
        val maxTotalBytes: Long = MAX_TOTAL_BYTES

        /**
         * Privacy redaction (BUG-037, owner wording): web addresses become
         * "[address hidden for privacy reasons].[tld]" (the ending is kept) and file names that
         * appear INSIDE a path become "[filename hidden for privacy reasons].[extension]" (the
         * extension is kept). Applied to the stack-trace text and to breadcrumb messages and
         * values before anything is written, so a log can still be debugged without recording
         * which sites or files the user was touching.
         *
         * Deliberate limits: code identifiers such as "java.io.File" or "(ActivityThread.java:2540)"
         * are NOT redacted (no path separator, and "File"/"java" are not known top-level domains),
         * otherwise stack traces would lose their debugging value.
         */
        private const val ADDRESS_PLACEHOLDER = "[address hidden for privacy reasons]"
        private const val FILENAME_PLACEHOLDER = "[filename hidden for privacy reasons]"

        /** Full web addresses (scheme or leading "www."), including any path/query. */
        private val fullUrlRegex = Regex("""(?i)\b(?:https?://|www\.)\S+""")

        /** Common top-level domains used for the kept ".[tld]" suffix. */
        private val knownTlds = setOf(
            "com", "net", "org", "io", "dev", "app", "co", "me", "info", "edu", "gov", "xyz",
            "online", "site", "store", "tech", "cloud", "ai", "tv", "cc", "ly", "sh", "gg",
            "us", "uk", "de", "fr", "jp", "cn", "ru", "br", "in", "nl", "se", "no", "fi",
            "es", "it", "ca", "au", "ch", "at", "be", "dk", "pl", "pt", "cz", "gr", "hu",
            "ro", "tr", "kr", "th",
        )

        /** Bare domains ending in a known TLD, e.g. "Unable to resolve host mybank.co.uk". */
        private val bareDomainRegex = Regex(
            """(?i)\b(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\.)+([A-Za-z]{2,24})\b""",
        )

        /**
         * A file name INSIDE an absolute path, with any extension retained (leading "/" or "\" or a drive letter),
         * e.g. "/storage/emulated/0/Download/report.pdf". Stack-frame references like
         * "(ActivityThread.java:2540)" have no path separator and do not match.
         */
        private val pathFileRegex = Regex(
            """(?:[A-Za-z]:)?[/\\](?:[^\s"'<>/\\]+[/\\])*[^\s"'<>/\\]+""",
        )

        /** Replaces addresses and path file names with the owner-approved placeholders. */
        internal fun redactForLog(text: String): String {
            val withoutUrls = fullUrlRegex.replace(text) { match ->
                ADDRESS_PLACEHOLDER + "." + tldOf(match.value)
            }
            val withoutDomains = withoutUrls.replace(bareDomainRegex) { match ->
                val tld = match.groupValues[1].lowercase()
                if (tld in knownTlds) ADDRESS_PLACEHOLDER + "." + tld else match.value
            }
            return withoutDomains.replace(pathFileRegex) { match ->
                val fileName = match.value.substringAfterLast('/').substringAfterLast('\\')
                val extension = fileName.substringAfterLast('.', "")
                    .takeIf { fileName.lastIndexOf('.') > 0 && it.matches(Regex("[A-Za-z0-9]{1,8}")) }
                FILENAME_PLACEHOLDER + (extension?.let { ".${it.lowercase()}" } ?: "")
            }
        }

        /** The final ".tld" of a web address, e.g. "com" for "https://a.example.com/x?q=1". */
        private fun tldOf(url: String): String {
            val host = url
                .substringAfter("://", url)
                .removePrefix("www.")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
            val candidate = host.substringAfterLast('.', "")
            return if (candidate.matches(Regex("[A-Za-z]{2,24}"))) candidate.lowercase() else "tld"
        }
    }
}
