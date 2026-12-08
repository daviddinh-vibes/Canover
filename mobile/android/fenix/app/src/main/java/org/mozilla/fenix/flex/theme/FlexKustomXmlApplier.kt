/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.theme

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import androidx.compose.ui.platform.AbstractComposeView
import androidx.core.graphics.ColorUtils
import androidx.core.widget.CompoundButtonCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton

/**
 * Applies the active Canover Flex Kustom theme to Android XML View hierarchies:
 * - Canover Settings rounded pill rows (`canover_settings_pill_background`)
 * - Preference category headers (`preference_cat_style.xml`)
 * - SwitchCompat, Switch, RadioButton, CheckBox, MaterialButton, Button, FloatingActionButton
 * - Titles, summaries, EditTexts, preference icons, and Toolbar nav/menu/search icons.
 *
 * Compose subtrees ([AbstractComposeView]) are skipped because they are already themed via `FirefoxTheme`.
 */
object FlexKustomXmlApplier {

    private const val ATTACHED_TAG_KEY = 0x464C4558 // "FLEX"
    private const val LISTENER_REGISTERED_KEY = 0x464C4559

    private class FlexKustomPillDrawable(
        val themeHash: Int,
        rippleColor: ColorStateList,
        content: Drawable,
        mask: Drawable,
    ) : RippleDrawable(rippleColor, content, mask)

    fun applyToToolbar(toolbar: Toolbar, colors: FlexKustomThemeStore.ResolvedKustomColors) {
        toolbar.setBackgroundColor(colors.surfaceArgb)
        toolbar.setTitleTextColor(colors.onSurfaceArgb)
        toolbar.setSubtitleTextColor(colors.onSurfaceVariantArgb)
        toolbar.navigationIcon?.mutate()?.setTint(colors.onSurfaceArgb)
        toolbar.overflowIcon?.mutate()?.setTint(colors.onSurfaceArgb)
        val menu = toolbar.menu
        for (i in 0 until menu.size()) {
            menu.getItem(i)?.icon?.mutate()?.setTint(colors.onSurfaceArgb)
        }
        // Also tint any custom ImageButton / ImageView children added by showToolbarWithIconButton (e.g. search icon)
        tintToolbarChildren(toolbar, colors.onSurfaceArgb)
    }

    private fun tintToolbarChildren(group: ViewGroup, tintColor: Int) {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            when (child) {
                is ImageButton -> {
                    ImageViewCompat.setImageTintList(child, ColorStateList.valueOf(tintColor))
                    child.drawable?.mutate()?.setTint(tintColor)
                }
                is ImageView -> {
                    ImageViewCompat.setImageTintList(child, ColorStateList.valueOf(tintColor))
                    child.drawable?.mutate()?.setTint(tintColor)
                }
                is TextView -> child.setTextColor(tintColor)
                is ViewGroup -> tintToolbarChildren(child, tintColor)
            }
        }
    }

    fun applyToViewTree(root: View, colors: FlexKustomThemeStore.ResolvedKustomColors) {
        if (root is AbstractComposeView) return

        applyToSingleView(root, colors)

        if (root is RecyclerView) {
            root.setBackgroundColor(Color.TRANSPARENT)
            root.setTag(ATTACHED_TAG_KEY, colors)
            if (root.getTag(LISTENER_REGISTERED_KEY) != true) {
                root.setTag(LISTENER_REGISTERED_KEY, true)
                root.addOnChildAttachStateChangeListener(
                    object : RecyclerView.OnChildAttachStateChangeListener {
                        override fun onChildViewAttachedToWindow(view: View) {
                            val currentColors = root.getTag(ATTACHED_TAG_KEY) as? FlexKustomThemeStore.ResolvedKustomColors
                                ?: return
                            applyToRecyclerRow(view, currentColors)
                        }

                        override fun onChildViewDetachedFromWindow(view: View) = Unit
                    },
                )
                // Re-enforce Kustom pill drawables right before every draw frame so
                // androidx.preference.Preference.onBindViewHolder() can never reset a row back
                // to the stock light/dark XML pill drawable after notifyChanged() or rebind.
                root.addItemDecoration(
                    object : RecyclerView.ItemDecoration() {
                        override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
                            val currentColors = parent.getTag(ATTACHED_TAG_KEY) as? FlexKustomThemeStore.ResolvedKustomColors
                                ?: return
                            val expectedHash = currentColors.hashCode()
                            for (i in 0 until parent.childCount) {
                                val row = parent.getChildAt(i)
                                if (row is AbstractComposeView) continue
                                if (row is TextView) {
                                    if (row.currentTextColor != currentColors.onBackgroundArgb) {
                                        row.setTextColor(currentColors.onBackgroundArgb)
                                    }
                                    continue
                                }
                                val bg = row.background
                                if (bg is RippleDrawable) {
                                    val kustomBg = bg as? FlexKustomPillDrawable
                                    if (kustomBg == null || kustomBg.themeHash != expectedHash) {
                                        applyToRecyclerRow(row, currentColors)
                                    }
                                }
                            }
                        }
                    },
                )
            }
            // Immediately style all already-attached children AND post one pass after layout completes
            for (i in 0 until root.childCount) {
                applyToRecyclerRow(root.getChildAt(i), colors)
            }
            root.post {
                val latest = root.getTag(ATTACHED_TAG_KEY) as? FlexKustomThemeStore.ResolvedKustomColors
                    ?: return@post
                for (i in 0 until root.childCount) {
                    applyToRecyclerRow(root.getChildAt(i), latest)
                }
            }
            return
        }

        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                applyToViewTree(root.getChildAt(i), colors)
            }
        }
    }

    private fun applyToRecyclerRow(row: View, colors: FlexKustomThemeStore.ResolvedKustomColors) {
        if (row is AbstractComposeView) return

        // PreferenceCategory header (`preference_cat_style.xml` is a direct TextView child of RecyclerView)
        if (row is TextView) {
            row.setTextColor(colors.onBackgroundArgb)
            return
        }

        // Settings pill row (`canover_settings_pill_background` is a RippleDrawable on a ViewGroup row)
        if (row.background is RippleDrawable || row is ViewGroup) {
            if (row.background is RippleDrawable) {
                row.background = buildSettingsPillDrawable(row, colors)
            }
        }

        applyToViewTree(row, colors)
    }

    private fun buildSettingsPillDrawable(
        view: View,
        colors: FlexKustomThemeStore.ResolvedKustomColors,
    ): FlexKustomPillDrawable {
        val density = view.resources.displayMetrics.density
        val radiusPx = (colors.cornerRadiusDp ?: 32f) * density
        val strokePx = (1f * density).toInt().coerceAtLeast(1)

        val content = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(colors.surfaceContainerArgb)
            setStroke(strokePx, colors.outlineVariantArgb)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(Color.WHITE)
        }
        val rippleColor = ColorUtils.setAlphaComponent(colors.primaryArgb, 56)
        return FlexKustomPillDrawable(colors.hashCode(), ColorStateList.valueOf(rippleColor), content, mask)
    }

    private fun applyToSingleView(view: View, colors: FlexKustomThemeStore.ResolvedKustomColors) {
        val checkedStates = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked),
        )
        val checkedPrimaryColors = intArrayOf(colors.primaryArgb, colors.onSurfaceVariantArgb)
        val checkedTrackColors = intArrayOf(
            ColorUtils.setAlphaComponent(colors.primaryArgb, 120),
            ColorUtils.setAlphaComponent(colors.onSurfaceArgb, 60),
        )

        when (view) {
            is Toolbar -> applyToToolbar(view, colors)

            is FloatingActionButton -> {
                view.backgroundTintList = ColorStateList.valueOf(colors.primaryArgb)
                view.imageTintList = ColorStateList.valueOf(colors.onPrimaryArgb)
            }

            is SwitchCompat -> {
                view.thumbTintList = ColorStateList(checkedStates, checkedPrimaryColors)
                view.trackTintList = ColorStateList(checkedStates, checkedTrackColors)
                view.setTextColor(colors.onSurfaceArgb)
            }

            is Switch -> {
                view.thumbTintList = ColorStateList(checkedStates, checkedPrimaryColors)
                view.trackTintList = ColorStateList(checkedStates, checkedTrackColors)
                view.setTextColor(colors.onSurfaceArgb)
            }

            is RadioButton, is CheckBox -> {
                CompoundButtonCompat.setButtonTintList(view, ColorStateList(checkedStates, checkedPrimaryColors))
                view.setTextColor(colors.onSurfaceArgb)
            }

            is MaterialButton -> {
                val isTextOrOutlined = view.backgroundTintList?.defaultColor == Color.TRANSPARENT ||
                    view.strokeWidth > 0
                if (isTextOrOutlined) {
                    view.setTextColor(colors.primaryArgb)
                    view.iconTint = ColorStateList.valueOf(colors.primaryArgb)
                    if (view.strokeWidth > 0) {
                        view.strokeColor = ColorStateList.valueOf(colors.primaryArgb)
                    }
                } else {
                    view.backgroundTintList = ColorStateList.valueOf(colors.primaryArgb)
                    view.setTextColor(colors.onPrimaryArgb)
                    view.iconTint = ColorStateList.valueOf(colors.onPrimaryArgb)
                }
            }

            is Button -> {
                view.backgroundTintList = ColorStateList.valueOf(colors.primaryArgb)
                view.setTextColor(colors.onPrimaryArgb)
            }

            is EditText -> {
                view.setTextColor(colors.onSurfaceArgb)
                view.setHintTextColor(colors.onSurfaceVariantArgb)
                view.backgroundTintList = ColorStateList.valueOf(colors.primaryArgb)
            }

            is TextView -> {
                when (view.id) {
                    android.R.id.summary -> view.setTextColor(colors.onSurfaceVariantArgb)
                    android.R.id.title -> {
                        val isCategoryHeader = view.parent is RecyclerView
                        view.setTextColor(if (isCategoryHeader) colors.onBackgroundArgb else colors.onSurfaceArgb)
                    }
                    else -> view.setTextColor(colors.onSurfaceArgb)
                }
            }

            is ImageView -> {
                if (view.id == android.R.id.icon) {
                    ImageViewCompat.setImageTintList(view, ColorStateList.valueOf(colors.onSurfaceVariantArgb))
                }
            }
        }
    }
}
