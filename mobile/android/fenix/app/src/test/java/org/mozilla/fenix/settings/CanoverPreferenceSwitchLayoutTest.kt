/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R

@RunWith(AndroidJUnit4::class)
class CanoverPreferenceSwitchLayoutTest {

    @Test
    fun `GIVEN summary-less switch row WHEN measuring pill layout THEN widgetFrame does not clip MaterialSwitch vertically`() {
        assertSwitchNotClipped(R.layout.canover_preference_pill)
    }

    @Test
    fun `GIVEN summary-less switch with caption layout WHEN measuring THEN widgetFrame does not clip MaterialSwitch vertically`() {
        assertSwitchNotClipped(R.layout.preference_switch_with_caption)
    }

    private fun assertSwitchNotClipped(rowLayoutRes: Int) {
        val themedContext = ContextThemeWrapper(testContext, R.style.NormalTheme)
        val inflater = LayoutInflater.from(themedContext)
        val root = inflater.inflate(rowLayoutRes, null, false) as ViewGroup

        root.findViewById<TextView>(android.R.id.title).text = "Show tab bar"
        root.findViewById<TextView>(android.R.id.summary).visibility = View.GONE

        val widgetFrame = root.findViewById<ViewGroup>(android.R.id.widget_frame)
        inflater.inflate(R.layout.preference_material_switch, widgetFrame, true)
        val switchWidget = widgetFrame.findViewById<View>(R.id.switchWidget)

        val widthSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        root.measure(widthSpec, heightSpec)
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)

        assertTrue(
            "Expected widgetFrame (${widgetFrame.measuredHeight}px) >= switchWidget (${switchWidget.measuredHeight}px)",
            widgetFrame.measuredHeight >= switchWidget.measuredHeight,
        )
        assertTrue(
            "Expected root (${root.measuredHeight}px) >= switchWidget + vertical padding",
            root.measuredHeight >= switchWidget.measuredHeight + root.paddingTop + root.paddingBottom,
        )
    }
}
