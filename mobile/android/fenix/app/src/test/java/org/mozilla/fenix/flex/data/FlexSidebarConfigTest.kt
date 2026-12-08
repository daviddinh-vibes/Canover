/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlexSidebarConfigTest {

    private lateinit var prefs: FlexPreferences

    @Before
    fun setUp() {
        testContext.getSharedPreferences(FlexPreferences.PREFS_NAME, 0).edit().clear().commit()
        prefs = FlexPreferences(testContext)
    }

    @Test
    fun `default sidebar order matches Flex desktop sketch`() {
        val types = FlexSidebarConfig.defaultItems.map { it.type }
        assertEquals(
            listOf(
                FlexSidebarItemType.RELOAD,
                FlexSidebarItemType.BACK_FORWARD,
                FlexSidebarItemType.DEVTOOLS,
                FlexSidebarItemType.CTRL,
                FlexSidebarItemType.WEB_APP,
                FlexSidebarItemType.HISTORY,
                FlexSidebarItemType.WORKSPACES,
                FlexSidebarItemType.SETTINGS,
                FlexSidebarItemType.EXTENSIONS,
                FlexSidebarItemType.SECURITY_LOCK,
            ),
            types,
        )
    }

    @Test
    fun `supports reordering, adding websites and extensions, removing, and JSON round trip`() {
        var items = FlexSidebarConfig.defaultItems
        items = FlexSidebarConfig.reorder(items, 0, 2)
        assertEquals(FlexSidebarItemType.RELOAD, items[2].type)

        val site = FlexSidebarConfig.websiteItem("Docs", "example.com/docs", idSuffix = "docs")
        val ext = FlexSidebarConfig.extensionItem("uBlock", "ublock@raymondhill.net")
        items = FlexSidebarConfig.addItem(items, site)
        items = FlexSidebarConfig.addItem(items, ext)
        assertTrue(items.any { it.type == FlexSidebarItemType.WEBSITE && it.target == "https://example.com/docs" })
        assertTrue(items.any { it.type == FlexSidebarItemType.EXTENSION && it.target == "ublock@raymondhill.net" })

        items = FlexSidebarConfig.removeItem(items, "builtin:devtools")
        assertFalse(items.any { it.type == FlexSidebarItemType.DEVTOOLS })

        val decoded = FlexSidebarConfig.decode(FlexSidebarConfig.encode(items))
        assertEquals(items, decoded)
    }

    @Test
    fun `preferences persist sidebar side (default left), panel state, and custom items`() {
        assertEquals(FlexSidebarSide.LEFT, prefs.sidebarSide)
        assertTrue(prefs.openLastWorkspaceOnLaunch)
        assertFalse(prefs.panelVisible)

        prefs.sidebarSide = FlexSidebarSide.RIGHT
        prefs.lastWorkspaceId = "ws-42"
        prefs.panelVisible = true
        prefs.panelWidthDp = 999 // should clamp to MAX_PANEL_WIDTH_DP
        prefs.activePanel = FlexPanelType.HISTORY
        val custom = FlexSidebarConfig.addItem(
            FlexSidebarConfig.defaultItems,
            FlexSidebarConfig.builtInItem(FlexSidebarItemType.BOOKMARKS),
        )
        prefs.sidebarItems = custom

        val reloaded = FlexPreferences(testContext)
        assertEquals(FlexSidebarSide.RIGHT, reloaded.sidebarSide)
        assertEquals("ws-42", reloaded.lastWorkspaceId)
        assertTrue(reloaded.panelVisible)
        assertEquals(FlexPreferences.MAX_PANEL_WIDTH_DP, reloaded.panelWidthDp)
        assertEquals(FlexPanelType.HISTORY, reloaded.activePanel)
        assertEquals(custom, reloaded.sidebarItems)
    }
}
