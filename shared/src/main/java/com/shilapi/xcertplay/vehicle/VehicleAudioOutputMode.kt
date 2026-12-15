// carlito | Exclusive vehicle audio source; never changes Bluetooth discovery or authentication.
package com.shilapi.xcertplay.vehicle

import android.content.Context

object VehicleAudioOutputMode {
    private fun prefs(context: Context) = context.getSharedPreferences("xcertplay_airplay", Context.MODE_PRIVATE)
    fun bluetooth(context: Context): Boolean = prefs(context).getBoolean("car_bluetooth_audio", false)
    fun setBluetooth(context: Context, value: Boolean) { prefs(context).edit().putBoolean("car_bluetooth_audio", value).apply() }
}
