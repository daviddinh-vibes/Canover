/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

/**
 * Arrangement of browser panes within a Flex workspace.
 */
enum class FlexWorkspaceLayout {
    SINGLE,
    SIDE_BY_SIDE,
    STACKED,
    ;

    companion object {
        const val MIN_SPLIT_RATIO = 0.2f
        const val MAX_SPLIT_RATIO = 0.8f
        const val DEFAULT_SPLIT_RATIO = 0.5f

        fun fromStorage(raw: String?): FlexWorkspaceLayout =
            entries.firstOrNull { it.name == raw } ?: SINGLE

        fun clampSplitRatio(ratio: Float): Float =
            if (ratio.isNaN() || ratio.isInfinite()) {
                DEFAULT_SPLIT_RATIO
            } else {
                ratio.coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO)
            }
    }
}

/**
 * Configurable sidebar placement for Flex (owner decision #9: Left or Right, default Left).
 */
enum class FlexSidebarSide {
    LEFT,
    RIGHT,
    ;

    companion object {
        fun fromStorage(raw: String?): FlexSidebarSide =
            entries.firstOrNull { it.name == raw } ?: LEFT
    }
}
