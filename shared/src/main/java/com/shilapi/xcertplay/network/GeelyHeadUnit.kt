package com.shilapi.xcertplay.network

import android.os.Build

/**
 * Exact known firmware family for upstream Geely input and Siri microphone compatibility.
 * Detection does not enable an integration: each consumer still checks its own capability/setting.
 * Only KX11 product or model IDs are recognized automatically.
 */
object GeelyHeadUnit {
    val detected: Boolean get() = runCatching {
        GeelyCapability.knownHardware(Build.PRODUCT, Build.MODEL, Build.MANUFACTURER, Build.VERSION.SDK_INT)
    }.getOrDefault(false)
}
