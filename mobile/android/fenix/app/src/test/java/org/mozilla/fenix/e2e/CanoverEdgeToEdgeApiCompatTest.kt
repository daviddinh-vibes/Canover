/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.e2e

import android.view.View
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Verifies API 26–36 compatibility for [CanoverTabletContentWidthCallbacks] and
 * [EdgeToEdgeFragmentLifecycleCallbacks] across Android O through Android 16 (`C-01`, `C-09`).
 */
@RunWith(RobolectricTestRunner::class)
class CanoverEdgeToEdgeApiCompatTest {

    @Test
    @Config(sdk = [26, 29, 34, 36])
    fun `edgeToEdge and tablet width callbacks register safely across API 26 to 36`() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java).create()
        val activity = controller.get()

        EdgeToEdgeFragmentLifecycleCallbacks.register(
            supportFragmentManager = activity.supportFragmentManager,
            window = activity.window,
        )
        CanoverTabletContentWidthCallbacks.register(activity.supportFragmentManager)

        controller.start().resume().visible()

        val rootContainer = FrameLayout(activity)
        val recyclerView =
            RecyclerView(activity).apply {
                layoutManager = LinearLayoutManager(activity)
                setPadding(16, 8, 16, 8)
            }
        rootContainer.addView(recyclerView)

        val callbacks = CanoverTabletContentWidthCallbacks()
        callbacks.onFragmentViewCreated(
            fm = activity.supportFragmentManager,
            f = Fragment(),
            v = rootContainer,
            savedInstanceState = null,
        )

        val hostView = FrameLayout(activity)
        val recyclerChild =
            RecyclerView(activity).apply {
                layoutManager = LinearLayoutManager(activity)
                resources.displayMetrics.density = 2.0f
                setPadding(10, 0, 10, 0)
            }
        hostView.addView(recyclerChild)

        CanoverTabletContentWidthCallbacks.applyCenteredTabletPadding(
            target = recyclerChild,
            containerWidthPx = 2200,
            density = 2.0f,
        )
        // 760dp * 2.0 = 1520px => (2200 - 1520) / 2 = 340px + 10px base padding.
        assertEquals(350, recyclerChild.paddingLeft)
        assertEquals(350, recyclerChild.paddingRight)

        val decorChild = View(activity)
        assertTrue(decorChild.paddingLeft == 0)
        shadowOf(activity.mainLooper).idle()
    }
}
