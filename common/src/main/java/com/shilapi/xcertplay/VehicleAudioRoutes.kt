package com.shilapi.xcertplay

import android.content.Context
import com.shilapi.xcertplay.media.AudioOutputDevice
import com.shilapi.xcertplay.media.AudioOutputRoutes

internal enum class VehicleAudioRole { MEDIA, NAVIGATION }

internal object VehicleAudioRoutes {
    private fun prefs(context: Context) = context.getSharedPreferences("vehicle_audio_routes", Context.MODE_PRIVATE)

    fun get(context: Context, role: VehicleAudioRole): AudioOutputDevice? =
        AudioOutputDevice.decode(prefs(context).getString(role.name, null))

    fun set(context: Context, role: VehicleAudioRole, device: AudioOutputDevice?) {
        prefs(context).edit().putString(role.name, device?.encode()).apply()
        if (device != null) when (role) {
            VehicleAudioRole.MEDIA -> AirPlayPersistence.saveMediaAudioChannel(context, 0)
            VehicleAudioRole.NAVIGATION -> AirPlayPersistence.saveNavigationAudioChannel(context, 0)
        }
    }

    fun load(context: Context) = AudioOutputRoutes(
        media = get(context, VehicleAudioRole.MEDIA),
        navigation = get(context, VehicleAudioRole.NAVIGATION),
    )
}
