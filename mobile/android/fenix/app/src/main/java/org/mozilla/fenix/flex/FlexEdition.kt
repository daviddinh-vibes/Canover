/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex

import org.mozilla.fenix.BuildConfig

/**
 * Edition and feature-gate checks for Canover Flex.
 * Flagship builds keep [isWorkspacesEnabled] false so flagship paths never touch Flex data or UI.
 */
object FlexEdition {
    const val EDITION_FLAGSHIP = "flagship"
    const val EDITION_FLEX = "flex"
    const val APP_DISPLAY_NAME = "Canover Flex"

    /** Owner-approved MVP pane limit (F0.1 decision #3). */
    const val MAX_PANES = 3

    val currentEdition: String
        get() = BuildConfig.CANOVER_EDITION

    val isFlexEdition: Boolean
        get() = currentEdition == EDITION_FLEX

    val isWorkspacesEnabled: Boolean
        get() = BuildConfig.CANOVER_WORKSPACES
}
