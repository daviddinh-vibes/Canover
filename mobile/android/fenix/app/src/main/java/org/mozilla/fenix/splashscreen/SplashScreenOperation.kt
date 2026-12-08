/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.splashscreen

/** An async operation performed during the splash screen. */
interface SplashScreenOperation {
    /** The type of the splash screen operation. */
    val type: String

    /** Indicates whether data was fetched during the operation. */
    val dataFetched: Boolean

    /** Executes the operation. */
    suspend fun run()

    /** Releases any resources associated with the operation. */
    fun dispose()
}

/** Completes immediately because Canover does not fetch or apply Nimbus experiments. */
object NimbusDisabledSplashScreenOperation : SplashScreenOperation {
    override val type = "experiments-disabled"
    override val dataFetched = true
    override suspend fun run() = Unit
    override fun dispose() = Unit
}
