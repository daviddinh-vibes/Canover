/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.crashes

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the device-private log path and FileProvider grant used by the explicit export row. */
@RunWith(AndroidJUnit4::class)
class CrashLogExportTest {

    @Test
    fun sampleLogCanBeOpenedFromTheShareIntent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val store = CrashLogStore(context)
        val sample = IllegalStateException("Canover sample crash-log export verification").apply {
            stackTrace = arrayOf(
                StackTraceElement(
                    "org.mozilla.fenix.crashes.CrashLogExportTest",
                    "sampleLog-${System.currentTimeMillis()}",
                    "CrashLogExportTest.kt",
                    1,
                ),
            )
        }
        val fileName = store.report(sample, arrayListOf())

        assertNotNull("The sample diagnostic should be written to the private crash-log ring", fileName)
        assertTrue(store.logs().any { it.name == fileName })

        val shareIntent = store.shareIntent()
        assertNotNull("A stored log should produce a share intent", shareIntent)
        assertEquals("text/plain", shareIntent?.type)
        val uri = shareIntent?.let { IntentCompat.getParcelableExtra(it, Intent.EXTRA_STREAM, Uri::class.java) }
        assertNotNull("The share intent should attach a content URI", uri)
        assertTrue(uri.toString().startsWith("content://"))

        val exportedText = context.contentResolver.openInputStream(uri!!)?.bufferedReader().use {
            it?.readText()
        }
        assertTrue(exportedText.orEmpty().contains("Canover crash log"))
        assertTrue(exportedText.orEmpty().contains("Canover sample crash-log export verification"))
    }
}
