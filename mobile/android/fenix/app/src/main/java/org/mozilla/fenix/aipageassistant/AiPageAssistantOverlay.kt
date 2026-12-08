/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import android.app.Activity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import org.mozilla.fenix.theme.FirefoxTheme

internal class AiPageAssistantOverlay(
    private val activity: Activity,
    private val coordinator: AiPageAssistantCoordinator,
    private val settings: AiPageAssistantSettings,
) {
    private val contentRoot: ViewGroup = activity.findViewById(android.R.id.content)
    private var composeView: ComposeView? = null

    fun show() {
        if (composeView != null) return
        val view = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val state by coordinator.state.collectAsState()
                androidx.compose.runtime.LaunchedEffect(state.visible) {
                    if (!state.visible) dismiss()
                }
                FirefoxTheme {
                    AiPageAssistantSheet(
                        state = state,
                        gatewayBaseUrl = settings.gatewayBaseUrl,
                        model = settings.model,
                        onClose = {
                            coordinator.dismiss()
                            dismiss()
                        },
                        onGrantConsent = coordinator::grantConsent,
                        onAsk = coordinator::ask,
                        onCancelRequest = coordinator::cancelRequest,
                        onApproveAction = coordinator::approveAction,
                        onCancelActionConfirmation = coordinator::cancelActionConfirmation,
                        onUndo = coordinator::undoPageChanges,
                    )
                }
            }
        }
        composeView = view
        contentRoot.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
    }

    fun dismiss() {
        composeView?.let(contentRoot::removeView)
        composeView = null
    }
}
