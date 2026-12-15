package com.shilapi.xcertplay

import android.content.Context
import com.shilapi.xcertplay.airplay.CarPlayMediaButton
import com.shilapi.xcertplay.host.R

internal enum class SteeringAction(val title: Int, val media: Int? = null) {
    PLAY_PAUSE(R.string.steering_play_pause, CarPlayMediaButton.PLAY_PAUSE),
    NEXT(R.string.steering_next, CarPlayMediaButton.NEXT),
    PREVIOUS(R.string.steering_previous, CarPlayMediaButton.PREVIOUS),
    SIRI(R.string.steering_siri),
}

/** A single private preferences transaction publishes the entire local profile. */
internal object SteeringProfiles {
    private val defaults = with(GeelyWheelKeyCodes) {
        linkedMapOf(
            KEY_PLAY_PAUSE to SteeringAction.PLAY_PAUSE,
            KEY_NEXT to SteeringAction.NEXT,
            KEY_PREVIOUS to SteeringAction.PREVIOUS,
            KEY_VOICE_ASSIST to SteeringAction.SIRI,
            KEY_SEEK_NEXT to SteeringAction.NEXT,
            KEY_SEEK_PREVIOUS to SteeringAction.PREVIOUS,
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences("geely_steering", Context.MODE_PRIVATE)

    fun load(context: Context): Map<Int, SteeringAction> = defaults.toMutableMap().apply {
        for ((key, value) in prefs(context).all) {
            val code = key.toIntOrNull() ?: continue
            if (code !in GeelySteeringKeyCodes.learning) continue
            if (value == "disabled") remove(code)
            else SteeringAction.values().firstOrNull { it.name == value }?.let { put(code, it) }
        }
    }

    fun bind(context: Context, code: Int, action: SteeringAction?) {
        require(code in GeelySteeringKeyCodes.learning)
        prefs(context).edit().putString(code.toString(), action?.name ?: "disabled").apply()
    }

    fun reset(context: Context) = prefs(context).edit().clear().apply()
}
