/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar.ui

import android.text.Spanned
import mozilla.components.compose.browser.toolbar.concept.PageOrigin
import mozilla.components.support.ktx.util.RegistrableDomainSpan
import org.junit.Assert.assertEquals
import org.junit.Test

class MinimalDisplayToolbarTest {
    @Test
    fun `split origin displays full host when toolbar is collapsed`() {
        val origin = PageOrigin(title = "login.example.org:8443", url = "/path?query=1", onClick = null)

        assertEquals("login.example.org:8443", origin.minimalAddressText())
    }

    @Test
    fun `ordinary absolute URL keeps existing registrable domain behavior`() {
        val spannedUrl = RegistrableUrl("https://shop.example.org/path", "example.org")
        val origin = PageOrigin(title = "Example page", url = spannedUrl, onClick = null)

        assertEquals("example.org", origin.minimalAddressText())
    }

    @Test
    fun `unrecognized address falls back to the URL`() {
        val origin = PageOrigin(title = "Unused title", url = "about:config", onClick = null)

        assertEquals("about:config", origin.minimalAddressText())
    }

    private class RegistrableUrl(
        private val value: String,
        private val domain: String,
    ) : Spanned {
        private val domainStart = value.indexOf(domain)
        private val domainSpan = RegistrableDomainSpan()

        override val length: Int get() = value.length

        override fun get(index: Int): Char = value[index]

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = value.subSequence(startIndex, endIndex)

        override fun toString(): String = value

        override fun <T : Any?> getSpans(start: Int, end: Int, type: Class<T>): Array<T> =
            if (type.isInstance(domainSpan) && start <= domainStart && end >= domainStart + domain.length) {
                @Suppress("UNCHECKED_CAST")
                (java.lang.reflect.Array.newInstance(type, 1).also {
                    java.lang.reflect.Array.set(it, 0, domainSpan)
                } as Array<T>)
            } else {
                @Suppress("UNCHECKED_CAST")
                (java.lang.reflect.Array.newInstance(type, 0) as Array<T>)
            }

        override fun getSpanStart(tag: Any): Int = if (tag === domainSpan) domainStart else -1

        override fun getSpanEnd(tag: Any): Int = if (tag === domainSpan) domainStart + domain.length else -1

        override fun getSpanFlags(tag: Any): Int = if (tag === domainSpan) Spanned.SPAN_EXCLUSIVE_INCLUSIVE else 0

        override fun nextSpanTransition(start: Int, limit: Int, type: Class<*>?): Int = limit
    }
}
