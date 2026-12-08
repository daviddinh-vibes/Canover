/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.support.rusterrors

import org.junit.Assert.assertEquals
import org.junit.Test

class RustErrorsTest {
    @Test
    fun `message in fields is preferred`() {
        val message = decodeBreadcrumbMessage(
            """{"message":"legacy breadcrumb","module":"fxa_client"}""",
            "event breadcrumb",
        )

        assertEquals("legacy breadcrumb", message)
    }

    @Test
    fun `event message is used when fields omit message`() {
        val message = decodeBreadcrumbMessage(
            """{"column":9,"line":36,"module":"fxa_client::state_machine","tracing_support":true}""",
            "event breadcrumb",
        )

        assertEquals("event breadcrumb", message)
    }

    @Test
    fun `missing messages do not fail decoding`() {
        val message = decodeBreadcrumbMessage(
            """{"column":9,"module":"fxa_client::state_machine"}""",
            null,
        )

        assertEquals(null, message)
    }
}
