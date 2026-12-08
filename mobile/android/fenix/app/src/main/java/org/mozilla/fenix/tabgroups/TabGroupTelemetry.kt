/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabgroups

import org.mozilla.fenix.components.metrics.MetricsUtils.TabGroupAccessPoint
import org.mozilla.fenix.tabstray.data.TabGroupTheme
import org.mozilla.fenix.tabstray.data.TabsTrayItem
import org.mozilla.fenix.tabstray.redux.state.TabGroupFormState

/** TabGroups Glean telemetry is disabled in Canover. */
@Suppress("UnusedPrivateProperty", "UNUSED_PARAMETER")
class TabGroupTelemetry(private val tabGroupAccessPoint: TabGroupAccessPoint) {
    /** Context interface wrapper preserved for call-site compatibility. */
    interface TabGroupTelemetryContext {
        val groups: List<TabsTrayItem.TabGroup>
        val formState: TabGroupFormState?
    }

    /** No-op in Canover. */
    fun recordSaveClicked(context: TabGroupTelemetryContext) = Unit

    /** No-op in Canover. */
    fun recordThemeChanged(context: TabGroupTelemetryContext, theme: TabGroupTheme) = Unit

    /** No-op in Canover. */
    fun recordTabAddedToGroup(tabCount: Int) = Unit

    /** No-op in Canover. */
    fun recordCreatedFromMenu() = Unit

    /** No-op in Canover. */
    fun recordCreatedFromFab() = Unit

    /** No-op in Canover. */
    fun recordCreatedFromDragAndDrop() = Unit

    /** Enum class preserved for compatibility. */
    enum class CreationMode(val telemetryId: String) {
        TAB_MENU("menu"),
        BROWSER_MENU("browser_menu"),
        FAB("fab"),
        DRAG_AND_DROP("drag_and_drop"),
    }
}
