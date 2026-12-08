/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.support.utils

import android.content.ContentResolver
import android.content.ContentUris
import android.database.MatrixCursor
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.support.test.any
import mozilla.components.support.test.eq
import mozilla.components.support.test.mock
import mozilla.components.support.utils.DownloadUtils.findFileInMediaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.argThat
import org.mockito.Mockito.doReturn
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(AndroidJUnit4::class)
class DownloadUtilsTest {

    @Test
    fun sanitizeMimeType() {
        assertEquals("application/pdf", DownloadUtils.sanitizeMimeType("application/pdf; qs=0.001"))
        assertEquals("application/pdf", DownloadUtils.sanitizeMimeType("application/pdf"))
        assertEquals(null, DownloadUtils.sanitizeMimeType(null))
    }

    @Test
    fun makePdfContentDisposition() {
        assertEquals("attachment; filename=foo.pdf;", DownloadUtils.makePdfContentDisposition("foo"))
        assertEquals("attachment; filename=foo.html.pdf;", DownloadUtils.makePdfContentDisposition("foo.html"))
        assertEquals("attachment; filename=foo.pdf;", DownloadUtils.makePdfContentDisposition("foo.pdf"))
        assertEquals(
            "attachment; filename=${"a".repeat(251)}.pdf;",
            DownloadUtils.makePdfContentDisposition("a".repeat(260)),
        )
        assertEquals(
            "attachment; filename=${"a".repeat(251)}.pdf;",
            DownloadUtils.makePdfContentDisposition("a".repeat(260) + ".pdf"),
        )
    }

    @Test
    fun truncateFileNameTest() {
        val path = "/storage/emulated/0/Download"
        val customPath = "/storage/emulated/0/MyCustomFolder"
        // Construct long file names with a specific number of characters
        val longBaseName = "a".repeat(300)

        // Standard cases
        assertEquals(Pair("foo", ".txt"), DownloadUtils.truncateFileName("foo", ".txt", path))
        assertEquals(Pair("foo", ""), DownloadUtils.truncateFileName("foo", "", path))
        assertEquals(Pair("foo.txt", "txt"), DownloadUtils.truncateFileName("foo.txt", "txt", path))
        assertEquals(
            Pair("a".repeat(30), "b".repeat(30)),
            DownloadUtils.truncateFileName("a".repeat(30), "b".repeat(30), customPath),
        )

        // When the base filename is too long
        assertEquals(
            Pair("a".repeat(218), "txt"),
            DownloadUtils.truncateFileName(longBaseName, "txt", path),
        )
        assertEquals(
            Pair("a".repeat(222), ""),
            DownloadUtils.truncateFileName(longBaseName, "", path),
        )
        assertEquals(
            Pair("a".repeat(212), "txt"),
            DownloadUtils.truncateFileName(longBaseName, "txt", customPath),
        )

        // Multi dot name cases
        // Keep the full filename if it is not too long
        assertEquals(
            Pair("multi.dot.filename", "superlongextension"),
            DownloadUtils.truncateFileName("multi.dot.filename", "superlongextension", path),
        )
        // When a full multi-dot file name length is too long and the extension is too long, only keep what is before
        // the first dot
        assertEquals(
            Pair("a".repeat(100), ""),
            DownloadUtils.truncateFileName("${"a".repeat(100)}.${"b".repeat(100)}", "c".repeat(100), customPath),
        )

        // When the extension is too long and the base file name exceeds total characters allowed,
        // remove the extension and truncate the base file name
        assertEquals(
            Pair("a".repeat(222), ""),
            DownloadUtils.truncateFileName(longBaseName, "b".repeat(50), path),
        )
        assertEquals(
            Pair("a".repeat(216), ""),
            DownloadUtils.truncateFileName(longBaseName, "b".repeat(50), customPath),
        )
    }

    @Test
    fun `WHEN calling createFileName with any set of parameters THEN it constructs the fileName correctly`() {
        assertEquals("a", DownloadUtils.createFileName("a"))
        assertEquals("a.c", DownloadUtils.createFileName("a", null, "c"))
        assertEquals("a(1).c", DownloadUtils.createFileName("a", 1, "c"))
        assertEquals("a(1)", DownloadUtils.createFileName("a", 1))
        assertEquals("a(1)", DownloadUtils.createFileName("a", 1, ""))
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `WHEN findFileInMediaStore misses regular query on Q THEN it queries pending entries and returns item URI against base collection`() {
        val resolver = mock<ContentResolver>()
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        @Suppress("DEPRECATION")
        val pendingCollection = MediaStore.setIncludePending(collection)
        val emptyCursor = MatrixCursor(arrayOf(MediaStore.Downloads._ID))
        val pendingCursor = MatrixCursor(arrayOf(MediaStore.Downloads._ID)).apply {
            addRow(arrayOf(42L))
        }

        doReturn(emptyCursor)
            .`when`(resolver)
            .query(eq(collection), any(), any(), any(), eq(null))
        doReturn(pendingCursor)
            .`when`(resolver)
            .query(eq(pendingCollection), any(), any(), any(), eq(null))

        val originalSdk = Build.VERSION.SDK_INT
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", Build.VERSION_CODES.Q)
        try {
            val result = resolver.findFileInMediaStore(collection, "archive.bin")
            assertEquals(ContentUris.withAppendedId(collection, 42L), result)
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", originalSdk)
        }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `WHEN findFileInMediaStore misses regular query on R+ THEN it queries QUERY_ARG_MATCH_PENDING and returns item URI`() {
        val resolver = mock<ContentResolver>()
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val emptyCursor = MatrixCursor(arrayOf(MediaStore.Downloads._ID))
        val pendingCursor = MatrixCursor(arrayOf(MediaStore.Downloads._ID)).apply {
            addRow(arrayOf(77L))
        }

        doReturn(emptyCursor)
            .`when`(resolver)
            .query(eq(collection), any(), any(), any(), eq(null))
        doReturn(pendingCursor)
            .`when`(resolver)
            .query(
                eq(collection),
                any(),
                argThat<Bundle> { bundle ->
                    bundle.getInt(MediaStore.QUERY_ARG_MATCH_PENDING) == MediaStore.MATCH_INCLUDE
                },
                eq(null),
            )

        val result = resolver.findFileInMediaStore(collection, "archive.bin")

        assertEquals(ContentUris.withAppendedId(collection, 77L), result)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `WHEN findFileInMediaStore finds nothing in regular or pending queries THEN it returns null`() {
        val resolver = mock<ContentResolver>()
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        doReturn(MatrixCursor(arrayOf(MediaStore.Downloads._ID)))
            .`when`(resolver)
            .query(eq(collection), any(), any(), any(), eq(null))
        doReturn(MatrixCursor(arrayOf(MediaStore.Downloads._ID)))
            .`when`(resolver)
            .query(eq(collection), any(), argThat<Bundle> { true }, eq(null))

        assertNull(resolver.findFileInMediaStore(collection, "missing.bin"))
    }
}
