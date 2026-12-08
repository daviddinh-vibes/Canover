/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.metrics

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.assertNotNull
import mozilla.components.browser.state.search.SearchAccessPoint
import mozilla.components.browser.state.search.SearchEngine
import mozilla.components.browser.state.search.SearchEngineAccessPoint
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.experiments.nimbus.NimbusEventStore
import org.mozilla.fenix.components.metrics.MetricsUtilsTest.Companion.ENGINE_SOURCE_IDENTIFIER
import org.robolectric.RobolectricTestRunner

/**
 * Just the Robolectric tests for MetricsUtil. Splitting these files out means our other tests will run more quickly.
 */
@RunWith(RobolectricTestRunner::class) // for gleanTestRule
class MetricsUtilsTestRobolectric {


    @Test
    fun `given a CUSTOM engine, when the search source is a ACTION the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.CUSTOM

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.ACTION,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a CUSTOM engine, when the search source is a SHORTCUT the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.CUSTOM

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.SHORTCUT,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a CUSTOM engine, when the search source is a SUGGESTION the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.CUSTOM

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.SUGGESTION,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a CUSTOM engine, when the search source is a TOPSITE the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.CUSTOM

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.TOPSITE,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a CUSTOM engine, when the search source is a WIDGET the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.CUSTOM

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.WIDGET,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a BUNDLED engine, when the search source is an ACTION the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.ACTION,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a BUNDLED engine, when the search source is a TOPSITE the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.TOPSITE,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a BUNDLED engine, when the search source is a SHORTCUT the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.SHORTCUT,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a BUNDLED engine, when the search source is a SUGGESTION the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.SUGGESTION,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a BUNDLED engine, when the search source is a WIDGET the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.WIDGET,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a BUNDLED engine with an uppercase id, when recording a new search with that engine then record using lowercase`() {
        val searchEngineId = "Uppercase-Id"

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns searchEngineId
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.WIDGET,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a DEFAULT engine, when the search source is a WIDGET the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            true,
            MetricsUtils.Source.WIDGET,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a NON DEFAULT engine, when the search source is a WIDGET the proper labeled metric is recorded`() {

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns ENGINE_SOURCE_IDENTIFIER
        every { engine.type } returns SearchEngine.Type.BUNDLED

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.WIDGET,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given a search engine with NO telemetry suffix, when recording a search then the telemetry id is the engine id`() {
        val searchEngineId = "engine-id"

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns searchEngineId
        every { engine.type } returns SearchEngine.Type.BUNDLED
        every { engine.telemetrySuffix } returns null

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.SHORTCUT,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }

    @Test
    fun `given an engine with per access point suffixes, when recording a search then the access point suffix is used`() {
        val searchEngineId = "engine-id"

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns searchEngineId
        every { engine.type } returns SearchEngine.Type.BUNDLED
        every { engine.telemetrySuffix } returns "b-m"
        every { engine.accessPoints } returns
            mapOf(
                SearchAccessPoint.DEFAULT to SearchEngineAccessPoint(telemetrySuffix = "b-m"),
                "widget" to SearchEngineAccessPoint(telemetrySuffix = "b-w"),
            )

        MetricsUtils.recordSearchMetrics(engine, false, MetricsUtils.Source.WIDGET, nimbusEventStore)

    }

    @Test
    fun `given an access point the engine does not define, when recording a search then the default suffix is used`() {
        val searchEngineId = "engine-id"

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns searchEngineId
        every { engine.type } returns SearchEngine.Type.BUNDLED
        every { engine.telemetrySuffix } returns "b-m"
        every { engine.accessPoints } returns
            mapOf(SearchAccessPoint.DEFAULT to SearchEngineAccessPoint(telemetrySuffix = "b-m"))

        MetricsUtils.recordSearchMetrics(engine, false, MetricsUtils.Source.TOPSITE, nimbusEventStore)

    }

    @Test
    fun `given an engine with no access points, when recording a search then the engine suffix is used`() {
        val searchEngineId = "engine-id"

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns searchEngineId
        every { engine.type } returns SearchEngine.Type.BUNDLED
        every { engine.telemetrySuffix } returns "b-m"
        every { engine.accessPoints } returns emptyMap()

        MetricsUtils.recordSearchMetrics(engine, false, MetricsUtils.Source.TOPSITE, nimbusEventStore)

    }

    @Test
    fun `given a search engine with a telemetry suffix, when recording a search then the telemetry id is the engine id with the suffix`() {
        val searchEngineId = "engine-id"
        val telemetrySuffix = "telemetry-suffix"

        val engine: SearchEngine = mockk(relaxed = true)
        val nimbusEventStore: NimbusEventStore = mockk(relaxed = true)

        every { engine.id } returns searchEngineId
        every { engine.type } returns SearchEngine.Type.BUNDLED
        every { engine.telemetrySuffix } returns telemetrySuffix

        MetricsUtils.recordSearchMetrics(
            engine,
            false,
            MetricsUtils.Source.SHORTCUT,
            nimbusEventStore,
        )

        verify { nimbusEventStore.recordEvent("performed_search") }
    }
}
