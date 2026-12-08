/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.mozilla.fenix.R

/** Explicit, accessible error states for Canover Flex workspace recovery (Phase F5). */
sealed class FlexWorkspaceError {
    data class PageCrashed(val paneNumber: Int) : FlexWorkspaceError()
    data object RendererLost : FlexWorkspaceError()
    data object RestoreFailed : FlexWorkspaceError()
    data object StorageUnavailable : FlexWorkspaceError()
}

/**
 * Accessible text-first error banner (never relies on color alone) with Retry and Dismiss actions.
 */
@Composable
fun FlexErrorBanner(
    error: FlexWorkspaceError,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (error) {
        is FlexWorkspaceError.PageCrashed ->
            stringResource(R.string.flex_error_page_crashed, error.paneNumber)
        FlexWorkspaceError.RendererLost ->
            stringResource(R.string.flex_error_renderer_lost)
        FlexWorkspaceError.RestoreFailed ->
            stringResource(R.string.flex_error_restore_failed)
        FlexWorkspaceError.StorageUnavailable ->
            stringResource(R.string.flex_error_storage_unavailable)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = modifier
            .fillMaxWidth()
            .padding(8.dp)
            .testTag("flex_error_banner"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag("flex_error_retry"),
            ) {
                Text(stringResource(R.string.flex_error_action_retry))
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("flex_error_dismiss"),
            ) {
                Text(stringResource(R.string.flex_error_action_dismiss))
            }
        }
    }
}
