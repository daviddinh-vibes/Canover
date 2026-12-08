/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.session

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.Engine
import mozilla.components.concept.engine.EngineView
import mozilla.components.feature.session.SessionFeature
import mozilla.components.feature.session.SessionUseCases
import org.mozilla.fenix.flex.data.FlexWorkspaceLayout

/**
 * Multi-pane `EngineView` host for Canover Flex (Phase F3).
 *
 * Applies the F0.5 architectural rule:
 * - Hosts 1..3 non-overlapping [EngineView] containers (`SurfaceView` safe).
 * - Never calls `removeAllViews()` during focus changes or pane additions, preventing
 *   `GeckoEngineView.onDetachedFromWindow()` from releasing active GeckoSessions.
 * - Provides a draggable split divider (`>= 48dp` touch target) with TalkBack ratio actions.
 */
@SuppressLint("ViewConstructor")
class FlexPaneHostView(
    context: Context,
    private val engine: Engine,
    private val store: BrowserStore,
    private val goBackUseCase: SessionUseCases.GoBackUseCase,
    private val goForwardUseCase: SessionUseCases.GoForwardUseCase,
    private val onPaneFocused: (paneId: Int) -> Unit,
    private val onPaneClosed: (paneId: Int) -> Unit,
    private val onRatioChanged: (Float) -> Unit,
    private val onSubmitUrlInPane: (paneId: Int, rawInput: String) -> Unit = { _, _ -> },
) : LinearLayout(context) {

    private data class BoundPaneView(
        val paneId: Int,
        var tabId: String,
        val container: LinearLayout,
        val headerBar: LinearLayout,
        val titleView: TextView,
        val closeButton: TextView,
        val engineView: EngineView,
        val newTabOverlay: LinearLayout,
        var sessionFeature: SessionFeature,
    )

    private val boundPanes = LinkedHashMap<Int, BoundPaneView>()
    private val dividers = mutableListOf<View>()
    private var lastState: FlexSplitState = FlexSplitState()
    private var isStarted = false

    init {
        orientation = HORIZONTAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    fun start() {
        isStarted = true
        boundPanes.values.forEach { it.sessionFeature.start() }
    }

    fun stop() {
        isStarted = false
        boundPanes.values.forEach { it.sessionFeature.stop() }
    }

    fun releaseAll() {
        boundPanes.values.forEach { bound ->
            bound.sessionFeature.stop()
            bound.sessionFeature.release()
        }
        boundPanes.clear()
        dividers.clear()
        removeAllViews()
    }

    /** Routes Back press strictly to the focused pane's [SessionFeature]. */
    fun onBackPressed(): Boolean {
        val focusedId = lastState.focusedPane?.paneId ?: return false
        return boundPanes[focusedId]?.sessionFeature?.onBackPressed() == true
    }

    /** Returns the underlying Android [View] of the currently focused pane's [EngineView]. */
    fun focusedEngineView(): View? {
        val focusedId = lastState.focusedPane?.paneId ?: boundPanes.keys.firstOrNull() ?: return null
        return boundPanes[focusedId]?.engineView?.asView()
    }

    fun render(state: FlexSplitState) {
        val visible = state.visiblePanes
        val visibleIds = visible.map { it.paneId }.toSet()
        val desiredOrientation = if (state.effectiveLayout == FlexWorkspaceLayout.STACKED) VERTICAL else HORIZONTAL
        val orientationChanged = orientation != desiredOrientation
        if (orientationChanged) {
            orientation = desiredOrientation
        }

        // 1. Remove panes no longer visible
        val toRemove = boundPanes.keys.filterNot { it in visibleIds }
        toRemove.forEach { id ->
            boundPanes.remove(id)?.let { bound ->
                bound.sessionFeature.stop()
                bound.sessionFeature.release()
                removeView(bound.container)
            }
        }

        // 2. Create newly visible panes or rebind if tabId changed
        val newlyCreated = mutableSetOf<Int>()
        visible.forEach { slot ->
            val existing = boundPanes[slot.paneId]
            if (existing == null) {
                boundPanes[slot.paneId] = createBoundPane(slot)
                newlyCreated.add(slot.paneId)
            } else if (existing.tabId != slot.tabId) {
                existing.sessionFeature.stop()
                existing.tabId = slot.tabId
                existing.sessionFeature = SessionFeature(
                    store = store,
                    goBackUseCase = goBackUseCase,
                    goForwardUseCase = goForwardUseCase,
                    engineView = existing.engineView,
                    tabId = slot.tabId,
                )
                if (isStarted) {
                    existing.sessionFeature.start()
                }
            }
        }

        // 3. Detect if child pane order changed (e.g. Swap) — ONLY detach/re-attach then
        val currentPaneViews = (0 until childCount)
            .map { getChildAt(it) }
            .filter { child -> boundPanes.values.any { it.container === child } }
        val desiredPaneViews = visible.mapNotNull { boundPanes[it.paneId]?.container }
        val structureChanged = currentPaneViews != desiredPaneViews || orientationChanged

        if (structureChanged) {
            dividers.forEach { removeView(it) }
            dividers.clear()
        }

        // 4. Layout weights + headers + dividers
        val showHeaders = visible.size > 1
        visible.forEachIndexed { index, slot ->
            val bound = boundPanes[slot.paneId] ?: return@forEachIndexed
            val isFocused = slot.paneId == state.focusedPane?.paneId

            bound.headerBar.visibility = if (showHeaders) View.VISIBLE else View.GONE
            bound.headerBar.setBackgroundColor(
                if (isFocused) Color.parseColor("#3A5BFF") else Color.parseColor("#2A2A32"),
            )
            val label = slot.lastTitle.ifBlank { slot.lastUrl.ifBlank { "Pane ${index + 1}" } }
            bound.titleView.text = "P${index + 1} · $label"
            bound.headerBar.contentDescription = "Pane ${index + 1} of ${visible.size}" +
                if (isFocused) ", focused, $label" else ", $label"
            bound.closeButton.visibility = if (visible.size > 1) View.VISIBLE else View.GONE

            val isBlankPane = slot.lastUrl.isBlank() || slot.lastUrl == "about:blank"
            bound.newTabOverlay.visibility = if (visible.size > 1 && isBlankPane) View.VISIBLE else View.GONE

            val weight = when (visible.size) {
                1 -> 1f
                2 -> if (index == 0) state.splitRatio else (1f - state.splitRatio)
                else -> 1f / visible.size
            }
            bound.container.layoutParams = if (desiredOrientation == HORIZONTAL) {
                LayoutParams(0, LayoutParams.MATCH_PARENT, weight)
            } else {
                LayoutParams(LayoutParams.MATCH_PARENT, 0, weight)
            }

            if (bound.container.parent == null) {
                addView(bound.container)
            }

            // Insert draggable divider immediately after this pane without detaching existing EngineViews
            if (structureChanged && index < visible.lastIndex) {
                val divider = createDraggableDivider(desiredOrientation)
                dividers.add(divider)
                val insertAt = indexOfChild(bound.container) + 1
                addView(divider, insertAt.coerceIn(0, childCount))
            }

            if (isStarted && (slot.paneId in newlyCreated || (structureChanged && currentPaneViews != desiredPaneViews))) {
                bound.sessionFeature.stop()
                bound.sessionFeature.start()
            }
        }

        lastState = state
    }

    private fun createBoundPane(slot: FlexPaneSlot): BoundPaneView {
        val container = LinearLayout(context).apply {
            orientation = VERTICAL
            setBackgroundColor(Color.parseColor("#18181C"))
        }

        val headerBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 8, 12, 8)
            setOnClickListener { onPaneFocused(slot.paneId) }
        }

        val titleView = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            maxLines = 1
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }

        val closeButton = TextView(context).apply {
            text = "×"
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(16, 4, 16, 4)
            contentDescription = "Close pane"
            setOnClickListener { onPaneClosed(slot.paneId) }
        }

        headerBar.addView(titleView)
        headerBar.addView(closeButton)

        val engineView = engine.createView(context)
        val density = context.resources.displayMetrics.density
        val pad = (20 * density).toInt()
        val newTabOverlay = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#18181C"))
            setPadding(pad, pad, pad, pad)
            visibility = View.GONE
            setOnClickListener { onPaneFocused(slot.paneId) }

            val heading = TextView(context).apply {
                text = "New split pane"
                setTextColor(Color.WHITE)
                textSize = 18f
                gravity = Gravity.CENTER
            }
            val input = EditText(context).apply {
                hint = "Search or enter address"
                setTextColor(Color.WHITE)
                setHintTextColor(Color.parseColor("#AAAAAA"))
                isSingleLine = true
                imeOptions = EditorInfo.IME_ACTION_GO
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (14 * density).toInt()
                }
                setOnFocusChangeListener { _, hasFocus ->
                    if (hasFocus) onPaneFocused(slot.paneId)
                }
                setOnEditorActionListener { v, actionId, _ ->
                    val raw = v.text?.toString()?.trim().orEmpty()
                    if (raw.isNotEmpty() && (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE)) {
                        onSubmitUrlInPane(slot.paneId, raw)
                        v.text = null
                        true
                    } else {
                        false
                    }
                }
            }
            addView(heading)
            addView(input)
        }

        val engineHost = FrameLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            addView(
                engineView.asView(),
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            addView(
                newTabOverlay,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        container.addView(headerBar)
        container.addView(engineHost)

        val feature = SessionFeature(
            store = store,
            goBackUseCase = goBackUseCase,
            goForwardUseCase = goForwardUseCase,
            engineView = engineView,
            tabId = slot.tabId,
        )

        return BoundPaneView(
            paneId = slot.paneId,
            tabId = slot.tabId,
            container = container,
            headerBar = headerBar,
            titleView = titleView,
            closeButton = closeButton,
            engineView = engineView,
            newTabOverlay = newTabOverlay,
            sessionFeature = feature,
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createDraggableDivider(parentOrientation: Int): View {
        val density = resources.displayMetrics.density
        // Visual thin bar inside a 16dp-minimum touch handle (48dp touch delegate / TalkBack actions)
        val thicknessPx = (12 * density).toInt().coerceAtLeast(12)
        val divider = FrameLayout(context).apply {
            layoutParams = if (parentOrientation == HORIZONTAL) {
                LayoutParams(thicknessPx, LayoutParams.MATCH_PARENT)
            } else {
                LayoutParams(LayoutParams.MATCH_PARENT, thicknessPx)
            }
            setBackgroundColor(Color.parseColor("#2E2E38"))
            contentDescription = "Split pane divider"
            isFocusable = true
        }

        val handle = View(context).apply {
            setBackgroundColor(Color.parseColor("#6E7488"))
            layoutParams = if (parentOrientation == HORIZONTAL) {
                FrameLayout.LayoutParams((3 * density).toInt().coerceAtLeast(3), (48 * density).toInt(), Gravity.CENTER)
            } else {
                FrameLayout.LayoutParams((48 * density).toInt(), (3 * density).toInt().coerceAtLeast(3), Gravity.CENTER)
            }
        }
        divider.addView(handle)

        // TalkBack custom actions for accessible split adjustment
        ViewCompat.replaceAccessibilityAction(
            divider,
            AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_SCROLL_FORWARD,
            "Increase first pane",
        ) { _, _ ->
            onRatioChanged(FlexWorkspaceLayout.clampSplitRatio(lastState.splitRatio + 0.1f))
            true
        }
        ViewCompat.replaceAccessibilityAction(
            divider,
            AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_SCROLL_BACKWARD,
            "Decrease first pane",
        ) { _, _ ->
            onRatioChanged(FlexWorkspaceLayout.clampSplitRatio(lastState.splitRatio - 0.1f))
            true
        }

        divider.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val total = if (parentOrientation == HORIZONTAL) width.toFloat() else height.toFloat()
                    if (total > 0f) {
                        val pos = if (parentOrientation == HORIZONTAL) {
                            event.rawX - left
                        } else {
                            event.rawY - top
                        }
                        onRatioChanged(FlexWorkspaceLayout.clampSplitRatio(pos / total))
                    }
                    true
                }
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP -> true
                else -> false
            }
        }
        return divider
    }
}
