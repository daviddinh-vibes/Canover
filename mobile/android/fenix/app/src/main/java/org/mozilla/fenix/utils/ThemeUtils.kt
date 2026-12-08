/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES

/** Determines if dark mode should be enabled based on user settings. */
fun Settings.getAppNightMode(): Int =
    when {
        shouldFollowDeviceTheme -> MODE_NIGHT_FOLLOW_SYSTEM
        shouldUseSepiaDarkerTheme -> MODE_NIGHT_NO
        shouldUseAquaTheme -> MODE_NIGHT_NO
        shouldUseSepiaTheme -> MODE_NIGHT_NO
        shouldUseAstroStardustTheme -> MODE_NIGHT_NO
        shouldUseAquaDarkTheme -> MODE_NIGHT_YES
        shouldUseMidnightTheme -> MODE_NIGHT_YES
        shouldUseVelvetTheme -> MODE_NIGHT_YES
        shouldUseMossTheme -> MODE_NIGHT_YES
        shouldUseSilverPurpleTheme -> MODE_NIGHT_NO
        shouldUseLightTheme -> MODE_NIGHT_NO
        else -> MODE_NIGHT_YES
    }
