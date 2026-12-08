/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.util.TypedValue
import android.view.Window
import androidx.annotation.AnyRes
import androidx.annotation.StyleRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import com.google.android.material.R as materialR
import mozilla.components.support.ktx.android.content.getColorFromAttr
import mozilla.components.support.ktx.android.content.getStatusBarColor
import mozilla.components.support.ktx.android.view.createWindowInsetsController
import mozilla.components.support.ktx.android.view.setNavigationBarColorCompat
import mozilla.components.support.ktx.android.view.setStatusBarColorCompat
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.customtabs.ExternalAppBrowserActivity

abstract class ThemeManager {

    abstract var currentTheme: BrowsingMode

    abstract val baseTheme: FenixBaseTheme

    abstract val accentColor: FenixAccentColor

    /** Returns the style resource corresponding to the [currentTheme]. */
    @get:StyleRes
    val currentThemeResource
        get() =
            when (currentTheme) {
                BrowsingMode.Normal -> baseTheme.normalStyleRes
                BrowsingMode.Private ->
                    if (baseTheme.neutralTones != null || baseTheme == FenixBaseTheme.OLED) {
                        baseTheme.normalStyleRes
                    } else {
                        R.style.PrivateTheme
                    }
            }

    /**
     * Handles status bar theme change since the window does not dynamically recreate
     *
     * @param activity The activity to apply the status bar theme to.
     */
    fun applyStatusBarTheme(activity: Activity) = applyStatusBarTheme(activity.window, activity)

    @Suppress("DEPRECATION")
    private fun applyStatusBarTheme(window: Window, context: Context) {
        if (org.mozilla.fenix.flex.FlexEdition.isFlexEdition) {
            val activeKustom = runCatching {
                org.mozilla.fenix.flex.theme.FlexKustomThemeStore(context).getActiveTheme()
            }.getOrNull()
            if (activeKustom != null) {
                val resolved = org.mozilla.fenix.flex.theme.FlexKustomThemeStore.resolveArgbColors(activeKustom)
                window.statusBarColor = resolved.surfaceArgb
                window.setNavigationBarColorCompat(resolved.surfaceArgb)
                window.createWindowInsetsController().apply {
                    isAppearanceLightStatusBars = !resolved.isDarkSurface
                    isAppearanceLightNavigationBars = !resolved.isDarkSurface
                }
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
                    var flags = window.decorView.systemUiVisibility
                    flags = if (resolved.isDarkSurface) {
                        flags and android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and
                            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
                    } else {
                        flags or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    }
                    window.decorView.systemUiVisibility = flags
                }
                return
            }
        }
        when (currentTheme) {
            BrowsingMode.Normal -> {
                when (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) {
                    Configuration.UI_MODE_NIGHT_UNDEFINED, // We assume light here per Android doc's recommendation
                    Configuration.UI_MODE_NIGHT_NO -> {
                        updateLightSystemBars(window, context)
                    }
                    Configuration.UI_MODE_NIGHT_YES -> {
                        clearLightSystemBars(window)
                        setStatusBarColor(window, context)
                        updateNavigationBar(window, context)
                    }
                }
            }
            BrowsingMode.Private -> {
                if (!baseTheme.isDark && baseTheme.neutralTones != null) {
                    updateLightSystemBars(window, context)
                } else {
                    clearLightSystemBars(window)
                    setStatusBarColor(window, context)
                    updateNavigationBar(window, context)
                }
            }
        }
    }

    fun setActivityTheme(activity: Activity) {
        activity.setTheme(currentThemeResource)
        activity.theme.applyStyle(accentColor.styleRes, true)
    }

    companion object {
        /**
         * Resolves the attribute to a resource ID.
         *
         * @param attribute The attribute to resolve.
         * @param context Any context.
         * @return The resource ID of the resolved attribute.
         */
        @AnyRes
        fun resolveAttribute(attribute: Int, context: Context): Int {
            val typedValue = TypedValue()
            val theme = context.theme
            theme.resolveAttribute(attribute, typedValue, true)

            return typedValue.resourceId
        }

        /**
         * Resolves the attribute to a color.
         *
         * @param attribute The attribute to resolve.
         * @return The [Color] of the resolved attribute.
         */
        @Composable
        fun resolveAttributeColor(attribute: Int): Color {
            val resourceId = resolveAttribute(attribute, LocalContext.current)
            return colorResource(resourceId)
        }

        private fun updateLightSystemBars(window: Window, context: Context) {
            setStatusBarColor(window, context)
            window.createWindowInsetsController().isAppearanceLightStatusBars = true

            // display handle light navigation bar color
            window.createWindowInsetsController().isAppearanceLightNavigationBars = true

            updateNavigationBar(window, context)
        }

        private fun clearLightSystemBars(window: Window) {
            window.createWindowInsetsController().isAppearanceLightStatusBars = false

            // display handle light navigation bar color
            window.createWindowInsetsController().isAppearanceLightNavigationBars = false
        }

        private fun updateNavigationBar(window: Window, context: Context) {
            window.setNavigationBarColorCompat(context.getColorFromAttr(materialR.attr.colorSurface))
        }

        private fun setStatusBarColor(window: Window, context: Context) {
            context.getStatusBarColor()?.let { window.setStatusBarColorCompat(it) }
        }
    }
}

class DefaultThemeManager(
    currentTheme: BrowsingMode,
    override val baseTheme: FenixBaseTheme,
    override val accentColor: FenixAccentColor,
    private val activity: Activity,
) : ThemeManager() {
    override var currentTheme: BrowsingMode = currentTheme
        set(value) {
            if (currentTheme != value) {
                // ExternalAppBrowserActivity doesn't need to switch between private and non-private.
                if (activity is ExternalAppBrowserActivity) return
                // Don't recreate if activity is finishing
                if (activity.isFinishing) return

                field = value

                val intent = activity.intent ?: Intent().also { activity.intent = it }
                intent.putExtra(HomeActivity.PRIVATE_BROWSING_MODE, value == BrowsingMode.Private)

                activity.recreate()
            }
        }
}
