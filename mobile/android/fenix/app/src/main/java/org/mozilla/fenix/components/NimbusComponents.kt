/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import mozilla.components.service.nimbus.NimbusApi
import mozilla.components.service.nimbus.NimbusDisabled
import mozilla.components.service.nimbus.messaging.FxNimbusMessaging
import mozilla.components.service.nimbus.messaging.NimbusMessagingControllerInterface
import mozilla.components.service.nimbus.messaging.NimbusMessagingStorage
import mozilla.components.service.nimbus.messaging.OnDiskMessageMetadataStorage
import org.mozilla.experiments.nimbus.NimbusEventStore
import org.mozilla.experiments.nimbus.NimbusMessagingHelperInterface
import org.mozilla.experiments.nimbus.internal.EnrollmentSlugs
import android.content.Context
import org.mozilla.fenix.messaging.CustomAttributeProvider

/** Component group for access to Nimbus and other Nimbus services. */
class NimbusComponents(private val context: Context) {

    /**
     * The main entry point for the Nimbus SDK. Note that almost all access to feature configuration should be mediated
     * through a FML generated class, e.g. [FxNimbus].
     */
    val sdk: NimbusApi by lazy {
        NimbusDisabled(context)
    }

    /**
     * Convenience method for getting the event store from the SDK.
     *
     * Before EXP-4354, this is the main write API for recording events to drive messaging, experiments and onboarding.
     *
     * Following EXP-4354, clients will not need to write these events themselves.
     *
     * Read access to the event store should be done through the JEXL helper available from [createJexlHelper].
     */
    val events: NimbusEventStore by lazy {
        sdk.events
    }

    /**
     * Create a new JEXL evaluator suitable for use by any feature.
     *
     * JEXL evaluator context is provided by the app and changes over time.
     *
     * For this reason, an evaluator should be not be stored or cached.
     *
     * Since it has a native peer, to avoid leaking memory, the helper's [destroy] method should be called after
     * finishing the set of evaluations.
     *
     * This can be done automatically using the interface's `use` method, e.g.
     *
     * ```
     * val isEligible = nimbus.createJexlHelper().use { helper ->
     *    expressions.all { exp -> helper.evalJexl(exp) }
     * }
     * ```
     *
     * The helper has access to all context needed to drive decisions about messaging, onboarding and experimentation.
     *
     * It also has a built-in cache.
     */
    fun createJexlHelper(): NimbusMessagingHelperInterface = messagingStorage.createMessagingHelper()

    /**
     * The main entry point for UI surfaces to interact with (get, click, dismiss) messages from the Nimbus Messaging
     * component.
     *
     * Canover disables the messaging system entirely: the FML default messages cannot be safely built without the
     * Nimbus SDK's initialized context, so any message evaluation would crash. Surfaces asking for messages always
     * get none.
     */
    val messaging: NimbusMessagingControllerInterface by lazy {
        NimbusMessagingDisabled()
    }

    /**
     * Low level access to the messaging component.
     *
     * The app should access this through a [mozilla.components.service.nimbus.messaging.NimbusMessagingController].
     */
    private val messagingStorage by lazy {
        NimbusMessagingStorage(
            context = context,
            metadataStorage = OnDiskMessageMetadataStorage(context),
            nimbus = sdk,
            messagingFeature = FxNimbusMessaging.features.messaging,
            attributeProvider = CustomAttributeProvider,
        )
    }

    /** Canover has no Nimbus enrollments. */
    fun getEnrollmentsForCrashReporter(): List<EnrollmentSlugs> = emptyList()
}
