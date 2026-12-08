/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import android.content.Intent
import mozilla.components.service.nimbus.messaging.Message
import mozilla.components.service.nimbus.messaging.MessageSurfaceId
import mozilla.components.service.nimbus.messaging.NimbusMessagingControllerInterface

/**
 * Canover disables the Nimbus in-app messaging system along with the rest of Nimbus: the SDK never
 * initializes, and building a [Message] from the FML defaults needs a [android.content.Context] that
 * is never set in this configuration, so evaluating any message would crash. This controller never
 * produces messages and performs no telemetry.
 */
internal class NimbusMessagingDisabled : NimbusMessagingControllerInterface {
    override suspend fun getMessages(): List<Message> = emptyList()

    override fun getNextMessage(
        surfaceId: MessageSurfaceId,
        messages: List<Message>,
        triggerContext: Map<String, Any?>?,
    ): Message? = null

    override suspend fun getNextMessage(surfaceId: MessageSurfaceId): Message? = null

    override suspend fun onMessageDisplayed(displayedMessage: Message, bootIdentifier: String?): Message = displayedMessage

    override suspend fun onMessageDismissed(message: Message) = Unit

    override suspend fun onMicrosurveyCompleted(message: Message, answer: String) = Unit

    override suspend fun onMicrosurveyShown(id: String) = Unit

    override suspend fun onMicrosurveyPrivacyNoticeTapped(id: String) = Unit

    override suspend fun onMicrosurveyDismissed(message: Message) = Unit

    override suspend fun onMicrosurveySentConfirmationShown(id: String) = Unit

    override suspend fun onMessageClicked(message: Message) = Unit

    override suspend fun onMicrosurveyStarted(id: String) = Unit

    override fun getIntentForMessage(message: Message): Intent = Intent()

    override suspend fun getMessage(id: String): Message? = null
}
