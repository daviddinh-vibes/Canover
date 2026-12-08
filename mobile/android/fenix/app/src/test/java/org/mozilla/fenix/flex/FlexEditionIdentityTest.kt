/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.BuildConfig

/**
 * Verifies exact application IDs, edition flags, and deep-link schemes for both
 * `flagship` and `flex` flavors (Phase F6 release identity guard).
 */
class FlexEditionIdentityTest {

    @Test
    fun `application ID and workspace flags match active canoverEdition flavor`() {
        assertEquals(3, FlexEdition.MAX_PANES)
        assertEquals("Canover Flex", FlexEdition.APP_DISPLAY_NAME)

        if (BuildConfig.CANOVER_EDITION == FlexEdition.EDITION_FLEX) {
            assertTrue(FlexEdition.isFlexEdition)
            assertTrue(FlexEdition.isWorkspacesEnabled)
            assertTrue(
                "Flex applicationId must start with com.canover.flex, got ${BuildConfig.APPLICATION_ID}",
                BuildConfig.APPLICATION_ID == "com.canover.flex" ||
                    BuildConfig.APPLICATION_ID == "com.canover.flex.debug",
            )
            assertTrue(
                "Flex deep link scheme must start with canover-flex, got ${BuildConfig.DEEP_LINK_SCHEME}",
                BuildConfig.DEEP_LINK_SCHEME.startsWith("canover-flex"),
            )
        } else {
            assertEquals(FlexEdition.EDITION_FLAGSHIP, BuildConfig.CANOVER_EDITION)
            assertFalse(FlexEdition.isFlexEdition)
            assertFalse(FlexEdition.isWorkspacesEnabled)
            assertTrue(
                "Flagship applicationId must remain com.canover.browser*, got ${BuildConfig.APPLICATION_ID}",
                BuildConfig.APPLICATION_ID.startsWith("com.canover.browser"),
            )
        }
    }
}
