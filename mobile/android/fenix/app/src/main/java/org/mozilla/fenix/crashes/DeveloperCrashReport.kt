/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.crashes

import android.os.Build
import android.util.Log

/**
 * Developer crash channel for owner-run debug builds: emits a single-line crash report to
 * logcat under [TAG], where the owner's Mac collects it over adb ("adb logcat -s CANOVER_CRASH").
 *
 * The payload is deliberately minimal — OS version, device model, the user's description when
 * one was provided, and the error. No stack trace, no breadcrumbs, no identifiers. Release
 * builds never emit anything.
 */
internal object DeveloperCrashReport {
    const val TAG = "CANOVER_CRASH"

    fun enabled(): Boolean = org.mozilla.fenix.BuildConfig.DEBUG

    /** The "error" field: exception type, message when present, and the throwing frame. */
    fun errorOf(throwable: Throwable): String {
        val frame = throwable.stackTrace.firstOrNull()
            ?.let { "${it.className}.${it.methodName}:${it.lineNumber}" }
            ?: "no-frame"
        val message = throwable.message?.takeIf { it.isNotBlank() }?.let { ": ${it.replace('\n', ' ')}" } ?: ""
        return "${throwable.javaClass.name}@$frame$message"
    }

    /** Builds the one-line payload: OS, device model, description (when provided), error. */
    fun line(error: String, userDescription: String? = null): String = buildString {
        append("os=\"Android ")
        append(Build.VERSION.RELEASE)
        append(" (API ")
        append(Build.VERSION.SDK_INT)
        append(")\" model=\"")
        append(Build.MANUFACTURER)
        append(' ')
        append(Build.MODEL)
        append("\" description=")
        val description = userDescription?.trim()?.takeIf { it.isNotEmpty() }?.let(CrashLogStore::redactForLog)
        append(description?.let { "\"$it\"" } ?: "null")
        append(" error=\"")
        append(CrashLogStore.redactForLog(error).replace('\n', ' ').take(MAX_REPORT_CHARS))
        append('"')
    }

    /** Emits the report to logcat when this is a debug build; no-op otherwise. */
    fun emit(error: String, userDescription: String? = null) {
        if (!enabled()) return
        Log.w(TAG, line(error, userDescription))
    }

    /**
     * Installs an uncaught-exception handler (debug builds only) that emits the minimal report
     * for every fatal crash and then delegates to the previously installed handler, so the
     * normal crash flow (lib/crash recording, startup-crash dialog) is unchanged.
     */
    fun installGlobalHandler() {
        if (!enabled()) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { emit(errorOf(throwable)) }
            previous?.uncaughtException(thread, throwable)
                ?: Runtime.getRuntime().exit(2)
        }
    }

    private const val MAX_REPORT_CHARS = 2_000
}
