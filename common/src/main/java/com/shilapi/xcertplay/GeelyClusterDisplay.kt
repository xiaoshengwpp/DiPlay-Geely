package com.shilapi.xcertplay

import android.content.Context
import android.view.Display
import com.shilapi.xcertplay.airplay.AirPlayDisplayConfig
import com.shilapi.xcertplay.airplay.AirPlaySafeArea
import com.shilapi.xcertplay.airplay.CarPlayClusterDisplay
import com.shilapi.xcertplay.airplay.SafeAreaRect
import com.shilapi.xcertplay.display.GeelyClusterCapability

/** Stream geometry for the FX11/CS11_A4 cluster admitted by [GeelyClusterCapability]. */
internal object GeelyClusterDisplay {
    const val STREAM_WIDTH = GeelyClusterCapability.WIDTH
    const val STREAM_HEIGHT = GeelyClusterCapability.HEIGHT

    fun activeDisplay(context: Context): Display? =
        GeelyClusterCapability.activeDisplay(context)
            ?.takeUnless { it.displayId == GeelyHudProjection.selectedDisplay(context)?.id }

    /**
     * A full-panel 1920x720 stream. The cluster keeps its own readouts outside
     * [safeAreaRect], which the cluster-map settings editor produces.
     */
    fun streamConfig(
        content: CarPlayClusterDisplay.Content,
        safeAreaRect: SafeAreaRect? = null,
        markerXPercent: Int? = null,
        markerYPercent: Int? = null,
    ): AirPlayDisplayConfig {
        val config = CarPlayClusterDisplay.config(
            STREAM_WIDTH,
            STREAM_HEIGHT,
            scalePercent = 100,
            horizontalStep = 0,
            verticalStep = 0,
            content = content,
            markerXPercent = markerXPercent,
            markerYPercent = markerYPercent,
        )
        return if (safeAreaRect == null) config else config.copy(safeArea = AirPlaySafeArea.toInsets(
            safeAreaRect, STREAM_WIDTH, STREAM_HEIGHT, STREAM_WIDTH, STREAM_HEIGHT))
    }
}
