package com.shilapi.xcertplay.display

import android.content.Context
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display

/** Admission for the measured FX11 cluster and its separate, default-off consent. */
object GeelyClusterCapability {
    const val WIDTH = 1920
    const val HEIGHT = 720
    private const val PREFS = "geely_cluster_experiment"
    private const val ENABLED = "projection_enabled"

    fun supported(
        device: String = Build.DEVICE,
        product: String = Build.PRODUCT,
        model: String = Build.MODEL,
    ): Boolean = device.equals("msmnile_gvmq", ignoreCase = true) &&
        product.equals("geely_fx11", ignoreCase = true) &&
        model.equals("CS11_A4", ignoreCase = true)

    fun optedIn(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, false)

    fun setOptedIn(context: Context, enabled: Boolean): Boolean {
        if (enabled && display(context) == null) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(ENABLED, enabled).apply()
        return true
    }

    fun activeDisplay(context: Context): Display? =
        if (optedIn(context)) display(context) else null

    fun display(context: Context): Display? {
        if (!supported()) return null
        return context.getSystemService(DisplayManager::class.java)
            ?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            ?.singleOrNull { display ->
                val size = Point()
                @Suppress("DEPRECATION")
                display.getRealSize(size)
                display.isValid && display.state == Display.STATE_ON &&
                    matches(display.displayId, size.x, size.y, display.flags)
            }
    }

    fun matches(displayId: Int, width: Int, height: Int, flags: Int): Boolean =
        displayId != Display.DEFAULT_DISPLAY &&
            flags and Display.FLAG_PRESENTATION != 0 &&
            flags and Display.FLAG_PRIVATE == 0 &&
            width == WIDTH && height == HEIGHT
}
