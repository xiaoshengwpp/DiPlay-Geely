package com.shilapi.xcertplay

import com.shilapi.xcertplay.network.GeelyHeadUnit

internal enum class SteeringGesture { DOWN, UP, SHORT, LONG, DOUBLE }
internal data class GeelySteeringKeyEvent(val keyCode: Int, val gesture: SteeringGesture, val timeMs: Long)

internal object GeelySteeringKeyCodes {
    fun enabledByDefault(): Boolean = GeelyHeadUnit.detected

    // OneOS passive learning list, adapted from tianwenbro/DiPlay-GeeLy SteeringBridge.
    val learning = setOf(
        5, 6, 17, 19, 20, 21, 22, 23, 300001, 300002, 300003,
        200003, 200004, 200024, 200025, 200082, 200085, 200087, 200088,
        200110, 200164, 200176, 200231, 200400, 200600,
        210001, 210002, 210003, 210004, 210005, 210006, 210007, 210008,
        210009, 210010, 210020, 85, 87, 88, 231, 110005, 110006,
    )
}

/** Owned by one connection and phone session; never suppress a second physical press. */
internal class SteeringPressFilter {
    private val downs = mutableMapOf<Int, Long>()

    fun accept(event: GeelySteeringKeyEvent, intercepted: Boolean): Boolean = when (event.gesture) {
        SteeringGesture.DOWN -> intercepted.also { if (it) downs[event.keyCode] = event.timeMs }
        SteeringGesture.SHORT -> {
            val down = downs.remove(event.keyCode)
            !intercepted || down == null || event.timeMs - down !in 0L..500L
        }
        else -> false
    }
}
