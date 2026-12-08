/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.lib.crash.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import mozilla.components.lib.crash.Crash
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GleanCrashReporterServiceTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `GleanCrashReporterService record calls are no-op and do not persist crash files`() {
        val file = File(context.applicationInfo.dataDir, GleanCrashReporterService.CRASH_FILE_NAME)
        file.delete()

        val service = GleanCrashReporterService(context, file)
        service.record(Crash.UncaughtExceptionCrash(0, RuntimeException("Test"), arrayListOf()))
        service.record(RuntimeException("Caught"))
        service.setTelemetryEnabled(false)

        assertFalse(file.exists())
    }
}
