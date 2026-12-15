package com.shilapi.xcertplay.network

/** Pure capability rules. A brand name alone is never a compatibility claim. */
object GeelyCapability {
    // The KX11-A3 engineering page labels this as the SOC Android build. It may not be
    // published in Build.*. An exact match is diagnostic evidence only, never a permission.
    private const val KX11_A3_BUILD = "rb-geely-idc20_oneos_kx11-a3-sop_bosch_dev_2026.12.3"

    fun matchesObservedKx11A3Build(display: String?, incremental: String?): Boolean =
        display.equals(KX11_A3_BUILD, ignoreCase = true) || incremental.equals(KX11_A3_BUILD, ignoreCase = true)

    // A2 shares the KX11 name. Never infer the A3 revision from that prefix alone.
    fun isKx11A3(model: String?, display: String?, incremental: String?): Boolean =
        model.equals("KX11_A3", true) || model.equals("KX11-A3", true) ||
            (model.equals("KX11", true) || model.isNullOrBlank()) && matchesObservedKx11A3Build(display, incremental)

    fun knownHardware(product: String?, model: String?, manufacturer: String?, sdkInt: Int): Boolean =
        isKx11(product, model)

    fun isKx11(product: String?, model: String?): Boolean =
        product.equals("geely_kx11", true) || model?.uppercase()?.replace('-', '_') in
            setOf("KX11", "KX11_A2", "KX11_A3", "GEELY_KX11")

    fun inputAllowed(knownHardware: Boolean, manualEnabled: Boolean?): Boolean =
        manualEnabled ?: knownHardware

    fun inputServiceUsable(
        resolved: Boolean,
        enabled: Boolean,
        applicationEnabled: Boolean,
        exported: Boolean,
        permissionGranted: Boolean,
    ): Boolean = resolved && enabled && applicationEnabled && exported && permissionGranted
}
