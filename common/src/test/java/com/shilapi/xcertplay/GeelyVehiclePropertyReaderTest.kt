package com.shilapi.xcertplay

import android.os.SystemClock
import com.shilapi.xcertplay.host.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class GeelyVehiclePropertyReaderTest {
    @Test fun presetContainsOnlyKx11SensorsAndConvertsSpeed() {
        val sensors = RuntimeEnvironment.getApplication().resources
            .openRawResource(R.raw.xingyue_l_kx11_properties).bufferedReader().use { Kx11Sensor.parse(it.readText()) }
        assertEquals(5, sensors.size)
        assertEquals(mapOf(
            "SPEED" to 1048832, "ODOMETER" to 1050368, "RANGE" to 1050624,
            "AMBIENT_TEMPERATURE" to 1051392, "CABIN_TEMPERATURE" to 1051648,
        ), sensors.associate { it.field to it.id })
        assertEquals(ProjectionVehicleValue(36.0, "km/h"), sensors.single { it.field == "SPEED" }.decode(10.0))
        assertEquals(ProjectionVehicleValue(-5.0, "°C"), sensors.single { it.field == "AMBIENT_TEMPERATURE" }.decode(-5.0))
    }

    @Test fun vendorSentinelsAreNotReadingsButStationarySpeedIsValid() {
        val speed = Kx11Sensor("SPEED", 1048832, 3.6, 0.0, "km/h")
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1e-30, -1e-30,
            255.0, 65535.0, Double.MAX_VALUE).forEach { assertNull(speed.decode(it)) }
        assertEquals(ProjectionVehicleValue(0.0, "km/h"), speed.decode(0.0))
    }

    @Test fun delayedFramesCannotReviveOldValues() {
        val value = ProjectionVehicleValue(18.0, "km/h")
        val frame = ProjectionVehicleFrame(SystemClock.elapsedRealtime(), mapOf("SPEED" to value))
        assertEquals(value, frame.value("SPEED"))
        assertNull(frame.copy(sampledAt = frame.sampledAt - 3001L).value("SPEED"))
    }

    @Test fun unchangedFramesHeartbeatPerSubscriberAndChangesAreImmediate() {
        val dispatch = Kx11FrameDispatch()
        val frame = ProjectionVehicleFrame(0L, mapOf("SPEED" to ProjectionVehicleValue(0.0, "km/h")))
        assertTrue(dispatch.shouldSend(frame, "READ_OK"))
        assertFalse(dispatch.shouldSend(frame.copy(sampledAt = 1000), "READ_OK"))
        assertTrue(Kx11FrameDispatch().shouldSend(frame.copy(sampledAt = 1000), "READ_OK"))
        assertTrue(dispatch.shouldSend(frame.copy(sampledAt = 2000), "READ_OK"))
        val moving = ProjectionVehicleFrame(3000L, mapOf("SPEED" to ProjectionVehicleValue(12.0, "km/h")))
        assertTrue(dispatch.shouldSend(moving, "READ_OK"))
        assertTrue(dispatch.shouldSend(ProjectionVehicleFrame(4000L), "NO_VALUES"))
        assertTrue(dispatch.shouldSend(ProjectionVehicleFrame(5000L), "READ_ERROR"))
    }

    class FakeSensors {
        var latest: Double? = 1.0
        fun getSensorLatestValue(id: Int): Double? {
            check(id > 0)
            return latest
        }
        fun getSensorValue(id: Int) = if (id > 0) 3.0 else 4.0
    }

    @Test fun cachedMethodsReadFreshValuesAndFallBackOnNullOrFailure() {
        val manager = FakeSensors()
        val getters = Kx11SensorGetters(manager)
        val binding = Kx11Sensor("RANGE", 1050624, 1.0, 0.0, "km")
        assertEquals(ProjectionVehicleValue(1.0, "km"), getters.read(binding))
        manager.latest = 2.0
        assertEquals(ProjectionVehicleValue(2.0, "km"), getters.read(binding))
        manager.latest = null
        assertEquals(ProjectionVehicleValue(3.0, "km"), getters.read(binding))
        assertEquals(ProjectionVehicleValue(4.0, "km"), getters.read(binding.copy(id = -1)))
        assertNull(Kx11SensorGetters(Any()).read(binding))
    }

    @Test fun closingLastSubscriberStopsSharedPoller() {
        val app = RuntimeEnvironment.getApplication()
        val a = GeelyVehiclePropertyReader(app) {}
        val b = GeelyVehiclePropertyReader(app) {}
        try {
            a.close()
            a.close()
            assertEquals("STOPPED", a.stage)
            assertTrue(!GeelyVehiclePropertyReader.diagnosticSummary().contains("STOPPED"))
        } finally {
            b.close()
        }
        assertTrue(GeelyVehiclePropertyReader.diagnosticSummary().contains("STOPPED"))
    }
}
