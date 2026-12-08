/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiPageAssistantDirectScriptsTest {
    @Test
    fun `snapshot script bounds page content and excludes sensitive controls`() {
        val script = AiPageAssistantDirectScripts.inspect("document_123")

        assertTrue(script.contains("items.length<${MAX_PAGE_ELEMENTS}"))
        assertTrue(script.contains(".slice(0,${MAX_PAGE_TEXT_CHARS})"))
        assertTrue(script.contains("password|one.time|otp"))
        assertTrue(script.contains("e.getAttribute('autocomplete')"))
        assertFalse(script.contains("window.prompt"))
        assertFalse(script.contains("WebExtension"))
        assertFalse(script.contains("eval("))
        assertFalse(script.contains("input.value"))
        assertFalse(script.contains("return JSON.stringify"))
    }

    @Test
    fun `action arguments are JSON quoted and never interpreted as script`() {
        val value = "x';window.location='https://attacker.invalid'//"
        val script = AiPageAssistantDirectScripts.execute(
            "document_123",
            AssistantAction.FillInput("e0", value, "Fill the search field"),
        )

        assertTrue(script.contains("JSON.parse("))
        assertTrue(script.contains("value\\\":\\\"x'"))
        assertTrue(script.contains("dispatchEvent(new Event('input'"))
        assertFalse(script.contains("eval("))
        assertFalse(script.contains("window.prompt"))
        assertFalse(script.contains("return JSON.stringify"))
    }

    @Test
    fun `reset removes assistant css and restores detached nodes`() {
        val script = AiPageAssistantDirectScripts.reset("document_123")

        assertTrue(script.contains("parent.insertBefore"))
        assertTrue(script.contains("removeChild"))
        assertTrue(script.contains("window['__canoverAiStyles_'"))
        assertTrue(script.contains("return {ok:true}"))
    }

    @Test
    fun `model navigation remains native only`() {
        assertThrows(AssistantRepositoryException::class.java) {
            AiPageAssistantDirectScripts.execute("document_123", AssistantAction.OpenUrl("https://example.com", "Open page"))
        }
    }
}
