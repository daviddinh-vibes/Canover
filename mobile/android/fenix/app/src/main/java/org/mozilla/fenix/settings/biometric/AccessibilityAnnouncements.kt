/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.biometric

import android.view.View

/**
 * Announces [text] to screen readers (TalkBack).
 *
 * The framework's `announceForAccessibility` is deprecated and this project compiles with
 * warnings as errors, so the single suppression lives here instead of at every call site in
 * the app-lock overlays and the PIN keypad. Swap the body for the replacement API in one place
 * when the app-lock accessibility work is revisited.
 */
@Suppress("DEPRECATION")
internal fun View.announceCompat(text: CharSequence?) {
    if (text.isNullOrEmpty()) return
    announceForAccessibility(text)
}
