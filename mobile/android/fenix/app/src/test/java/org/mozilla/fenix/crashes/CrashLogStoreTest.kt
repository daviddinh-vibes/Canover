/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.crashes

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import mozilla.components.concept.base.crash.Breadcrumb
import mozilla.components.lib.crash.Crash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import java.io.File

@RunWith(RobolectricTestRunner::class)
class CrashLogStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = CrashLogStore(context)

    private val dir: File
        get() = File(context.cacheDir, "crash-logs")

    private val exportDir: File
        get() = File(context.cacheDir, "crash-logs-export")

    @Before
    fun setUp() {
        dir.deleteRecursively()
        exportDir.deleteRecursively()
        // FileProvider caches its PathStrategy statically across tests, while Robolectric gives
        // each test method its own temporary cacheDir.
        val cacheField = FileProvider::class.java.getDeclaredField("sCache")
        cacheField.isAccessible = true
        (cacheField.get(null) as MutableMap<*, *>).clear()
    }

    private fun uncaughtCrash(throwable: Throwable = IllegalStateException("boom")) =
        Crash.UncaughtExceptionCrash(
            timestamp = System.currentTimeMillis(),
            throwable = throwable,
            breadcrumbs = arrayListOf(Breadcrumb(message = "message", category = "category")),
        )

    @Test
    fun `an uncaught crash is written as text with metadata and stack trace`() {
        val id = store.report(uncaughtCrash(IllegalStateException("boom")))

        assertNotNull(id)
        val file = store.newest()
        assertNotNull(file)
        val text = file!!.readText()
        assertTrue(text.contains("Canover crash log"))
        assertTrue(text.contains("uncaught exception (java.lang.IllegalStateException)"))
        assertTrue(text.contains("boom"))
        assertTrue(text.contains("Breadcrumbs"))
    }

    @Test
    fun `disabled reporting neither stores reports nor creates a share intent`() {
        val disabledStore = CrashLogStore(context) { false }

        assertNull(disabledStore.report(uncaughtCrash()))
        assertNull(disabledStore.report(IllegalArgumentException("diagnostic"), arrayListOf()))
        assertTrue(disabledStore.logs().isEmpty())
        assertNull(disabledStore.shareIntent("extra context"))
        assertTrue(exportDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `a debug build emits a minimal report to the developer logcat tag`() {
        ShadowLog.reset()

        store.report(uncaughtCrash(IllegalStateException("boom")))

        val entries = ShadowLog.getLogsForTag("CANOVER_CRASH")
        assertEquals(1, entries.size)
        val line = entries.single().msg
        assertTrue(line.contains("os=\"Android "))
        assertTrue(line.contains("model=\""))
        assertTrue(line.contains("description=null"))
        assertTrue(line.contains("error=\"java.lang.IllegalStateException@"))
        // No stack trace is ever sent to the developer channel.
        assertFalse(line.contains("\n"))
    }

    @Test
    fun `the developer report includes the user description when one is provided`() {
        ShadowLog.reset()
        store.report(uncaughtCrash(IllegalStateException("boom")))
        ShadowLog.reset()

        store.shareIntent("user note about the crash")

        val entries = ShadowLog.getLogsForTag("CANOVER_CRASH")
        assertEquals(1, entries.size)
        assertTrue(entries.single().msg.contains("description=\"user note about the crash\""))
    }

    @Test
    fun `the developer report still fires when local logging is disabled`() {
        ShadowLog.reset()
        val disabledStore = CrashLogStore(context) { false }

        disabledStore.report(uncaughtCrash())

        assertTrue(disabledStore.logs().isEmpty())
        assertEquals(1, ShadowLog.getLogsForTag("CANOVER_CRASH").size)
    }

    @Test
    fun `a native crash is recorded without keeping the minidump`() {
        val id = store.report(
            Crash.NativeCodeCrash(
                timestamp = System.currentTimeMillis(),
                minidumpPath = "/data/minidumps/123.dmp",
                extrasPath = null,
                processVisibility = "foreground",
                processType = "content",
                breadcrumbs = arrayListOf(),
                remoteType = null,
            ),
        )

        assertNotNull(id)
        val text = store.newest()!!.readText()
        assertTrue(text.contains("native crash"))
        assertTrue(text.contains("content"))
        assertTrue(text.contains("minidump suppressed"))
        assertTrue(!text.contains("/data/minidumps"))
    }

    @Test
    fun `a caught exception is written`() {
        assertNotNull(store.report(IllegalArgumentException("bad"), arrayListOf()))

        assertTrue(store.newest()!!.readText().contains("caught exception (java.lang.IllegalArgumentException)"))
    }

    @Test
    fun `a huge report is truncated to a bounded size`() {
        store.report(uncaughtCrash(IllegalStateException("x".repeat(500_000))))

        // The detail is cut at 60,000 characters; the header adds well under 2 KB.
        assertTrue(store.newest()!!.length() < 62_000)
    }

    @Test
    fun `the store is capped oldest first and always keeps the newest log`() {
        // Each report is ~60 KB after truncation, so ten of them exceed the 512 KB cap.
        val body = "y".repeat(80_000)
        repeat(10) { index ->
            store.report(uncaughtCrash(IllegalStateException("crash number $index $body")))
            Thread.sleep(3)
        }

        assertTrue(store.totalBytes() <= CrashLogStore.maxTotalBytes)
        assertTrue(store.logs().size < 10)
        assertTrue(store.newest()!!.readText().contains("crash number 9"))
        // The oldest report was the one dropped.
        assertTrue(store.logs().none { it.readText().contains("crash number 0 ") })
    }

    @Test
    fun `web addresses in a crash are hidden but keep their ending`() {
        store.report(
            uncaughtCrash(
                IllegalStateException("failed to load https://accounts.example.com/settings?user=7 for the page"),
            ),
        )

        val text = store.newest()!!.readText()
        assertTrue(text.contains("[address hidden for privacy reasons].com"))
        assertTrue(!text.contains("example.com"))
        assertTrue(!text.contains("user=7"))
    }

    @Test
    fun `bare domains in a crash are hidden but keep their ending`() {
        store.report(uncaughtCrash(IllegalStateException("cannot resolve host mybank.co.uk right now")))

        val text = store.newest()!!.readText()
        assertTrue(text.contains("[address hidden for privacy reasons].uk"))
        assertTrue(!text.contains("mybank"))
    }

    @Test
    fun `file names inside a path are hidden but keep their extension`() {
        store.report(
            uncaughtCrash(IllegalStateException("could not save /storage/emulated/0/Download/report.pdf")),
        )

        val text = store.newest()!!.readText()
        assertTrue(text.contains("[filename hidden for privacy reasons].pdf"))
        assertTrue(!text.contains("/storage/emulated"))
        assertTrue(!text.contains("report.pdf"))
    }

    @Test
    fun `file names without an extension inside a path are hidden`() {
        store.report(uncaughtCrash(IllegalStateException("could not read /Users/david/Private/identity")))

        val text = store.newest()!!.readText()
        assertTrue(text.contains("[filename hidden for privacy reasons]"))
        assertTrue(!text.contains("/Users/david/Private"))
        assertTrue(!text.contains("identity"))
    }

    @Test
    fun `code references in the stack trace are not hidden`() {
        store.report(uncaughtCrash(IllegalStateException("java.io.File cannot be read")))

        val text = store.newest()!!.readText()
        // Class names and source-file references must survive so the log stays debuggable.
        assertTrue(text.contains("java.io.File cannot be read"))
        assertTrue(Regex("""CrashLogStoreTest\.kt:\d+""").containsMatchIn(text))
    }

    @Test
    fun `addresses in breadcrumbs are hidden too`() {
        val crash = Crash.UncaughtExceptionCrash(
            timestamp = System.currentTimeMillis(),
            throwable = IllegalStateException("boom"),
            breadcrumbs = arrayListOf(
                Breadcrumb(
                    message = "opened https://private.example.org/inbox",
                    data = mapOf("url" to "www.secret-site.net/page"),
                    category = "nav",
                ),
            ),
        )

        store.report(crash)

        val text = store.newest()!!.readText()
        assertTrue(text.contains("[address hidden for privacy reasons].org"))
        assertTrue(text.contains("[address hidden for privacy reasons].net"))
        assertTrue(!text.contains("private.example"))
        assertTrue(!text.contains("secret-site"))
    }

    @Test
    fun `a repeated caught exception is only kept once`() {
        val failure = IllegalArgumentException("same failure")

        assertNotNull(store.report(failure, arrayListOf()))
        assertNull(store.report(failure, arrayListOf()))

        assertEquals(1, store.logs().size)
    }

    @Test
    fun `distinct caught exceptions are each kept`() {
        store.report(IllegalArgumentException("one"), arrayListOf())
        Thread.sleep(3)
        store.report(UnsupportedOperationException("two"), arrayListOf())

        assertEquals(2, store.logs().size)
    }

    @Test
    fun `real crashes are always recorded even when they repeat`() {
        val failure = IllegalStateException("crash loop")

        store.report(uncaughtCrash(failure))
        Thread.sleep(3)
        store.report(uncaughtCrash(failure))

        assertEquals(2, store.logs().size)
    }

    @Test
    fun `shareIntent is null when empty and non-null with a log`() {
        assertNull(store.shareIntent())

        store.report(uncaughtCrash())

        assertNotNull(store.shareIntent())
    }

    @Test
    fun `shareIntent with user description prepends redacted note without mutating stored log`() {
        store.report(uncaughtCrash())
        val originalFile = store.newest()!!
        val originalText = originalFile.readText()
        val originalBytes = store.totalBytes()

        val intent = store.shareIntent("Reproduced when opening https://secret.example.com/path")

        assertNotNull(intent)
        assertEquals(originalText, originalFile.readText())
        assertEquals(originalBytes, store.totalBytes())
        assertEquals(1, store.logs().size)

        val exportedFiles = exportDir.listFiles().orEmpty()
        assertEquals(1, exportedFiles.size)
        val exportedText = exportedFiles.single().readText()
        assertTrue(exportedText.startsWith("User description:\n"))
        assertTrue(exportedText.contains("[address hidden for privacy reasons].com"))
        assertFalse(exportedText.contains("secret.example.com"))
        assertTrue(exportedText.contains("Canover crash log"))
    }

    @Test
    fun `clear removes stored and exported crash logs`() {
        store.report(uncaughtCrash())
        store.shareIntent("note")
        assertTrue(store.logs().isNotEmpty())
        assertTrue(exportDir.listFiles().orEmpty().isNotEmpty())

        store.clear()

        assertEquals(0, store.logs().size)
        assertEquals(0L, store.totalBytes())
        assertNull(store.newest())
        assertNull(store.shareIntent())
        assertTrue(exportDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `an empty store reports no bytes`() {
        assertEquals(0, store.totalBytes())
        assertEquals(0, store.logs().size)
        assertNull(store.newest())
    }
}
