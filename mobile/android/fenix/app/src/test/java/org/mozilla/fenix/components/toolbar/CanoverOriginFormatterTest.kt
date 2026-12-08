/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.toolbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CanoverOriginFormatterTest {
    @Test
    fun `preserves www in the full host while removing https prefix`() {
        val presentation = CanoverOriginFormatter.split("https://www.shop.example.org/products/item?id=4")

        assertEquals("www.shop.example.org", presentation?.host)
        assertEquals("/products/item?id=4", presentation?.pathAndQuery)
    }

    @Test
    fun `preserves subdomains and non-default ports`() {
        val presentation = CanoverOriginFormatter.split("http://login.accounts.example.org:8080/sign-in")

        assertEquals("login.accounts.example.org:8080", presentation?.host)
        assertEquals("/sign-in", presentation?.pathAndQuery)
    }

    @Test
    fun `preserves query-only and fragment addresses`() {
        val presentation = CanoverOriginFormatter.split("https://example.org?search=canover#results")

        assertEquals("example.org", presentation?.host)
        assertEquals("?search=canover#results", presentation?.pathAndQuery)
    }

    @Test
    fun `falls back for root pages because there is no second line`() {
        assertNull(CanoverOriginFormatter.split("https://www.example.org/"))
    }

    @Test
    fun `falls back for non-web or credential-bearing URLs`() {
        assertNull(CanoverOriginFormatter.split("about:config"))
        assertNull(CanoverOriginFormatter.split("https://user:secret@example.org/path"))
    }

    @Test
    fun `falls back for malformed and uppercase scheme URLs`() {
        assertNull(CanoverOriginFormatter.split("https://example.org/%zz"))
        assertNull(CanoverOriginFormatter.split("HTTPS://example.org/path"))
    }
}
