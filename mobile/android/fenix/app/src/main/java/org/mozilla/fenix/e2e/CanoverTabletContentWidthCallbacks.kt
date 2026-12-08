/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.e2e

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.annotation.VisibleForTesting
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks
import androidx.navigation.fragment.NavHostFragment
import androidx.preference.PreferenceFragmentCompat
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt
import mozilla.components.feature.qr.QrFragment
import org.mozilla.fenix.R
import org.mozilla.fenix.addons.AddonPopupBaseFragment
import org.mozilla.fenix.bookmarks.BookmarkFragment
import org.mozilla.fenix.bookmarks.EditBookmarkFragment
import org.mozilla.fenix.downloads.listscreen.DownloadFragment
import org.mozilla.fenix.settings.AppPinSetupFragment
import org.mozilla.fenix.settings.address.AddressEditorFragment
import org.mozilla.fenix.settings.autofill.AutofillSettingFragment
import org.mozilla.fenix.settings.creditcards.CreditCardEditorFragment
import org.mozilla.fenix.settings.logins.fragment.SavedLoginsFragment

internal const val CANOVER_TABLET_CONTENT_MAX_WIDTH_DP = 760

/**
 * Observes fragment view creation across all supported Android API levels and constrains
 * Settings, Add-ons, and Library reading columns to [CANOVER_TABLET_CONTENT_MAX_WIDTH_DP]
 * centered horizontally on wide tablet/foldable windows while preserving full-width backgrounds
 * and toolbars.
 */
class CanoverTabletContentWidthCallbacks : FragmentLifecycleCallbacks() {

    override fun onFragmentViewCreated(
        fm: FragmentManager,
        f: Fragment,
        v: View,
        savedInstanceState: Bundle?,
    ) {
        if (!isTabletWidthConstrainedFragment(f)) return

        val target = resolveTargetContentView(f, v)
        if (target is ViewGroup) {
            target.clipToPadding = false
        }
        if (target is RecyclerView) {
            target.scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
        }

        val updatePadding: (Int) -> Unit = { containerWidthPx ->
            applyCenteredTabletPadding(
                target = target,
                containerWidthPx = containerWidthPx,
                density = target.resources.displayMetrics.density,
            )
        }

        val initialWidth = target.width.takeIf { it > 0 } ?: v.width
        if (initialWidth > 0) {
            updatePadding(initialWidth)
        }
        target.addOnLayoutChangeListener { layoutView, left, _, right, _, oldLeft, _, oldRight, _ ->
            val newWidth = right - left
            val oldWidth = oldRight - oldLeft
            if (newWidth > 0 && (newWidth != oldWidth || layoutView.getTag(R.id.canover_tablet_applied_width) != newWidth)) {
                layoutView.setTag(R.id.canover_tablet_applied_width, newWidth)
                // Re-apply outside the active layout pass so child ViewHolders re-measure inside the 760dp column.
                layoutView.post {
                    updatePadding(layoutView.width.takeIf { it > 0 } ?: newWidth)
                }
            }
        }
    }

    private fun resolveTargetContentView(fragment: Fragment, rootView: View): View {
        if (fragment is PreferenceFragmentCompat) {
            return rootView.findViewById<View?>(androidx.preference.R.id.recycler_view)
                ?: rootView
        }
        return rootView.findViewById<View?>(androidx.preference.R.id.recycler_view)
            ?: findFirstRecyclerView(rootView)
            ?: rootView
    }

    private fun findFirstRecyclerView(view: View): RecyclerView? {
        if (view is RecyclerView) return view
        if (view !is ViewGroup) return null
        for (i in 0 until view.childCount) {
            findFirstRecyclerView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    companion object {
        private val ELIGIBLE_PACKAGE_PREFIXES = listOf(
            "org.mozilla.fenix.settings",
            "org.mozilla.fenix.addons",
            "org.mozilla.fenix.library",
        )

        /** Registers [CanoverTabletContentWidthCallbacks] recursively on [supportFragmentManager]. */
        fun register(supportFragmentManager: FragmentManager) {
            supportFragmentManager.registerFragmentLifecycleCallbacks(
                CanoverTabletContentWidthCallbacks(),
                true,
            )
        }

        /** Returns true when [fragment] should receive a centered tablet reading column. */
        @VisibleForTesting
        internal fun isTabletWidthConstrainedFragment(fragment: Fragment): Boolean {
            if (fragment is DialogFragment || fragment.parentFragment is DialogFragment) return false
            if (fragment is NavHostFragment || fragment is QrFragment) return false
            if (
                fragment is AppPinSetupFragment ||
                fragment is AddonPopupBaseFragment ||
                fragment is BookmarkFragment ||
                fragment is EditBookmarkFragment ||
                fragment is DownloadFragment ||
                fragment is AutofillSettingFragment ||
                fragment is CreditCardEditorFragment ||
                fragment is AddressEditorFragment ||
                fragment is SavedLoginsFragment
            ) {
                return false
            }
            if (fragment is PreferenceFragmentCompat) return true
            val className = fragment::class.java.name
            return ELIGIBLE_PACKAGE_PREFIXES.any { className.startsWith(it) }
        }

        /**
         * Returns the symmetric horizontal padding in pixels needed to constrain a container of
         * [containerWidthPx] to [maxWidthPx], or `0` when the container already fits.
         */
        @VisibleForTesting
        internal fun computeCenteredHorizontalPaddingPx(
            containerWidthPx: Int,
            maxWidthPx: Int,
        ): Int {
            if (containerWidthPx <= 0 || maxWidthPx <= 0 || containerWidthPx <= maxWidthPx) {
                return 0
            }
            return (containerWidthPx - maxWidthPx) / 2
        }

        @VisibleForTesting
        internal fun applyCenteredTabletPadding(
            target: View,
            containerWidthPx: Int,
            density: Float,
        ) {
            val basePadding =
                (target.getTag(R.id.canover_tablet_base_padding) as? Pair<*, *>)
                    ?.let { (l, r) -> (l as? Int ?: 0) to (r as? Int ?: 0) }
                    ?: (target.paddingLeft to target.paddingRight).also {
                        target.setTag(R.id.canover_tablet_base_padding, it)
                    }

            val maxWidthPx = (CANOVER_TABLET_CONTENT_MAX_WIDTH_DP * density).roundToInt()
            val extraSidePx = computeCenteredHorizontalPaddingPx(containerWidthPx, maxWidthPx)
            val newLeft = basePadding.first + extraSidePx
            val newRight = basePadding.second + extraSidePx
            if (target.paddingLeft != newLeft || target.paddingRight != newRight) {
                target.setPadding(
                    newLeft,
                    target.paddingTop,
                    newRight,
                    target.paddingBottom,
                )
            }
        }
    }
}
