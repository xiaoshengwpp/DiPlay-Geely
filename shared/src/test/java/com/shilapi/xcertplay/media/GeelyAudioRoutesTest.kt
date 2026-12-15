package com.shilapi.xcertplay.media

import android.media.AudioAttributes
import com.shilapi.xcertplay.vehicle.GeelyFactoryCarPlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class GeelyAudioRoutesTest {
    @Test fun vehicleSelectsWiredAndWirelessMicrophonesByRoleAndBandwidth() {
        val factory = GeelyFactoryCarPlay.parse("""{
            "ManufacturerInfo":{"Model":"KX11"}, "OemIconInfo":{"OemIconLabel":"Geely"},
            "AudioAttrs":{
                "AudioUsage":{"AUDIO_USAGE_CP_GUIDANCE":1,"AUDIO_USAGE_CP_PHONE":101},
                "AudioSource":{"AUDIO_SOURCE_CP_SIRI":11,"AUDIO_SOURCE_WIRELESS_CP_SIRI":12,
                    "AUDIO_SOURCE_CP_PHONE_NB":13,"AUDIO_SOURCE_WIRELESS_CP_PHONE_WB":14}
            }
        }""")
        assertEquals("KX11", factory.model)
        assertEquals(11, factory.microphoneSource("speechrecognition", 16000, false))
        assertEquals(12, factory.microphoneSource("speechrecognition", 16000, true))
        assertEquals(13, factory.microphoneSource("telephony", 8000, false))
        assertEquals(14, factory.microphoneSource("telephony", 16000, true))
        assertNull(factory.microphoneSource("telephony", 24000, true))
        assertEquals(101, factory.audioUsage("PHONE", 2))
        val guidance = AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
        assertEquals(guidance, factory.audioUsage("GUIDANCE", guidance))
        assertEquals(guidance, GeelyFactoryCarPlay.parse("{").audioUsage("GUIDANCE", guidance))
    }

    @Test fun devicePreferencesNeverOverridePhoneOrSiri() {
        val music = AudioOutputDevice(1, 21, "bus1", "Music")
        val guidance = AudioOutputDevice(2, 21, "bus2", "Guidance")
        val routes = AudioOutputRoutes(AudioOutputDevice.decode(music.encode()), guidance)
        assertEquals(music, routes.device(AudioChannel.MEDIA))
        assertEquals(guidance, routes.device(AudioChannel.NAVIGATION))
        assertNull(routes.device(AudioChannel.PHONE))
        assertNull(routes.device(AudioChannel.ASSISTANT))
        assertNull(AudioOutputDevice.decode("{}"))
    }
}
