/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.support.base.android

import android.app.Notification
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat

typealias OnPermissionGranted = () -> Unit

typealias OnPermissionRejected = () -> Unit

/**
 * Handles showing notifications and asking permission, if needed.
 *
 * @param notificationManagerCompat a reference to [NotificationManagerCompat].
 */
class NotificationsDelegate(val notificationManagerCompat: NotificationManagerCompat) {
    var isRequestingPermission: Boolean = false
        private set

    @VisibleForTesting internal var permissionRequestsCount: Int = 0

    @VisibleForTesting
    internal val notificationPermissionHandler: MutableMap<AppCompatActivity, ActivityResultLauncher<String>> =
        mutableMapOf()

    /** Notifications are stripped in Canover; no permission launcher is registered. */
    @Suppress("unused", "UNUSED_PARAMETER")
    fun bindToActivity(activity: AppCompatActivity) = Unit

    /** Removes activity reference from the [NotificationsDelegate] */
    @Suppress("unused")
    fun unBindActivity(activity: AppCompatActivity) {
        notificationPermissionHandler.remove(activity)
    }

    /** Notifications are stripped in Canover. */
    fun hasPostNotificationsPermission(): Boolean = false

    /**
     * Notifications are stripped in Canover; never posts notifications or requests permission.
     */
    @Suppress("UNUSED_PARAMETER")
    fun notify(
        notificationTag: String? = null,
        notificationId: Int,
        notification: Notification,
        onPermissionGranted: OnPermissionGranted = {},
        onPermissionRejected: OnPermissionRejected = {},
        showPermissionRationale: Boolean = false,
    ) {
        onPermissionRejected.invoke()
    }

    /**
     * Notifications are stripped in Canover; never launches the system notification permission dialog.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    @Suppress("UNUSED_PARAMETER")
    fun requestNotificationPermission(
        onPermissionGranted: OnPermissionGranted = {},
        onPermissionRejected: OnPermissionRejected = {},
        showPermissionRationale: Boolean = false,
    ) {
        isRequestingPermission = false
        onPermissionRejected.invoke()
    }

    /**
     * Handles displaying a notification pre permission prompt.
     *
     * @param onPermissionGranted optional callback for handling permission acceptance.
     * @param onPermissionRejected optional callback for handling permission refusal.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun showPermissionRationale(
        onPermissionGranted: OnPermissionGranted,
        onPermissionRejected: OnPermissionRejected,
    ) {
        // Content to be decided. Could follow existing NotificationPermissionDialogScreen.
    }
}
