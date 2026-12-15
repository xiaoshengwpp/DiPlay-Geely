package com.shilapi.xcertplay

import android.content.Context
import com.shilapi.xcertplay.hud.GeelyVendorPolicy
import com.shilapi.xcertplay.network.GeelyCapability

/** Absent means automatic; an explicit off overrides even recognized hardware. */
object GeelyInputSettings {
    private fun prefs(context: Context) =
        context.getSharedPreferences("diplay_geely_input", Context.MODE_PRIVATE)

    fun manualEnabled(context: Context): Boolean = prefs(context).getBoolean("manual_enabled", false)

    fun setManualEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("manual_enabled", enabled).apply()
        CarPlayMediaKeys.refreshWheelKeys()
    }

    fun enabled(context: Context): Boolean = GeelyVendorPolicy.geelyInput &&
        GeelyCapability.inputAllowed(
            GeelySteeringKeyCodes.enabledByDefault(),
            if (prefs(context).contains("manual_enabled")) manualEnabled(context) else null,
        )
}
