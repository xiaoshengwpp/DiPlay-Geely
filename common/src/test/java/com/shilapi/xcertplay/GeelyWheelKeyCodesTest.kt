package com.shilapi.xcertplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * With CarPlay audio on the car's Bluetooth, the head unit's own AVRCP already drives the iPhone's
 * music. Registering the wheel's media keys over iAP2 as well makes play/pause and skip double-fire,
 * so only the microphone key (long press -> Siri) may be wired then.
 */
class GeelyWheelKeyCodesTest {

    @Test fun bluetoothAudioLeavesMediaKeysToTheHeadUnit() {
        assertEquals(
            listOf(GeelyWheelKeyCodes.KEY_VOICE_ASSIST),
            GeelyWheelKeyCodes.registeredCodes(bluetoothAudio = true).toList(),
        )
    }

    @Test fun withoutBluetoothAudioAllWheelKeysAreWired() {
        assertEquals(
            listOf(
                GeelyWheelKeyCodes.KEY_PLAY_PAUSE,
                GeelyWheelKeyCodes.KEY_NEXT,
                GeelyWheelKeyCodes.KEY_PREVIOUS,
                GeelyWheelKeyCodes.KEY_VOICE_ASSIST,
                GeelyWheelKeyCodes.KEY_SEEK_NEXT,
                GeelyWheelKeyCodes.KEY_SEEK_PREVIOUS,
            ),
            GeelyWheelKeyCodes.registeredCodes(bluetoothAudio = false).toList(),
        )
    }

    @Test fun theSiriKeyIsAlwaysWired() {
        listOf(true, false).forEach { bluetooth ->
            assertTrue(
                "voice key must be registered when bluetoothAudio=$bluetooth",
                GeelyWheelKeyCodes.KEY_VOICE_ASSIST in
                    GeelyWheelKeyCodes.registeredCodes(bluetooth).toList(),
            )
        }
    }

    @Test fun mediaKeysAreOnlyWiredWithoutBluetoothAudio() {
        val mediaKeys = listOf(
            GeelyWheelKeyCodes.KEY_PLAY_PAUSE,
            GeelyWheelKeyCodes.KEY_NEXT,
            GeelyWheelKeyCodes.KEY_PREVIOUS,
            GeelyWheelKeyCodes.KEY_SEEK_NEXT,
            GeelyWheelKeyCodes.KEY_SEEK_PREVIOUS,
        )
        mediaKeys.forEach { key ->
            assertFalse(
                "media key $key must not double-fire over the car's Bluetooth",
                key in GeelyWheelKeyCodes.registeredCodes(bluetoothAudio = true).toList(),
            )
            assertTrue(
                "media key $key must reach CarPlay when the car's Bluetooth is not used",
                key in GeelyWheelKeyCodes.registeredCodes(bluetoothAudio = false).toList(),
            )
        }
    }

    @Test fun exactKx11VariantsEnableSteeringWithoutTheFx11BuildTuple() {
        val capability = com.shilapi.xcertplay.network.GeelyCapability
        for (model in listOf("KX11", "kx11_a2", "KX11_A3", "kx11-a3", "geely_kx11")) {
            assertTrue(capability.knownHardware(null, model, null, 33))
        }
        assertTrue(capability.knownHardware("geely_kx11", null, null, 30))
        assertFalse(capability.knownHardware(null, "KX11_A30", null, 30))
    }

    @Test fun suppressOnlyInterceptedSameKeyShortClickThrough500ms() {
        val filter = SteeringPressFilter()
        fun accept(code: Int, gesture: SteeringGesture, time: Long, held: Boolean = true) =
            filter.accept(GeelySteeringKeyEvent(code, gesture, time), held)
        assertTrue(accept(1, SteeringGesture.DOWN, 0))
        assertTrue(accept(2, SteeringGesture.SHORT, 10))
        assertFalse(accept(1, SteeringGesture.SHORT, 500))
        assertTrue(accept(1, SteeringGesture.DOWN, 510))
        assertTrue(accept(1, SteeringGesture.SHORT, 1011))
        assertFalse(accept(1, SteeringGesture.DOWN, 1100, false))
        assertTrue(accept(1, SteeringGesture.SHORT, 1150, false))
    }
}
