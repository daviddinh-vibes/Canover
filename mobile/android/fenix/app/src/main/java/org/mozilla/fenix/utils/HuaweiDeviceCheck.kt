/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import android.os.Build

/**
 * Detects Huawei / HarmonyOS devices.
 *
 * On these devices the EMUI/HarmonyOS window manager shifts touch input for dialog windows
 * by the window's surface insets, so bottom-sheet style dialogs (e.g. the add-on permission
 * dialog) render correctly but never receive taps (BUG-020). Extension installation is
 * therefore disabled on such devices.
 */
object HuaweiDeviceCheck {
    val isHarmonyOS: Boolean by lazy {
        Build.MANUFACTURER.equals("HUAWEI", ignoreCase = true) ||
            Build.BRAND.equals("HUAWEI", ignoreCase = true) ||
            Build.BRAND.equals("HONOR", ignoreCase = true) ||
            runCatching {
                val systemProperties = Class.forName("android.os.SystemProperties")
                val get = systemProperties.getMethod("get", String::class.java)
                listOf(
                    "ro.build.version.magic", // HarmonyOS
                    "ro.build.version.emui", // EMUI
                    "ro.build.hw_emui_api_level", // Huawei API level
                ).any { key -> (get.invoke(null, key) as String).isNotBlank() }
            }.getOrDefault(false)
    }
}
