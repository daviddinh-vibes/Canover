/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Site security & connection info popup opened from the sidebar HTTPS/HTTP lock icon
 * (never toggles the address bar).
 */
@Composable
fun FlexSecurityInfoDialog(
    url: String,
    isSecureHttps: Boolean,
    onDismiss: () -> Unit,
) {
    val host = url
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .ifBlank { "New tab" }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isSecureHttps) "Connection is secure" else "Connection is not secure") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = androidx.compose.ui.Modifier.testTag("flex_security_info_dialog"),
            ) {
                Text(
                    text = "Site: $host",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = if (isSecureHttps) {
                        "Your connection to this site is encrypted over HTTPS."
                    } else if (url.isBlank() || url == "about:blank") {
                        "This is a local blank/new tab page."
                    } else {
                        "This site is using plain HTTP. Information sent to or from this page is not encrypted."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        },
    )
}
