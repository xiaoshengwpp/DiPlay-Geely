package com.shilapi.xcertplay.network

/** Pure capability rules. A brand name alone is never a compatibility claim. */
object GeelyCapability {
    // The KX11-A3 engineering page labels this as the SOC Android build. It may not be
    // published in Build.*. An exact match is diagnostic evidence only, never a permission.
    private const val KX11_A3_BUILD = "rb-geely-idc20_oneos_kx11-a3-sop_bosch_dev_2026.12.3"

    fun matchesObservedKx11A3Build(display: String?, incremental: String?): Boolean =
        display.equals(KX11_A3_BUILD, ignoreCase = true) || incremental.equals(KX11_A3_BUILD, ignoreCase = true)

    fun knownHardware(product: String?, model: String?, manufacturer: String?, sdkInt: Int): Boolean =
        product.equals("geely_fx11", ignoreCase = true) &&
            model.equals("CS11_A4", ignoreCase = true) &&
            manufacturer.equals("DesaySV", ignoreCase = true) && sdkInt == 30

    fun inputAllowed(knownHardware: Boolean, manualEnabled: Boolean): Boolean =
        knownHardware || manualEnabled

    fun inputServiceUsable(
        resolved: Boolean,
        enabled: Boolean,
        applicationEnabled: Boolean,
        exported: Boolean,
        permissionGranted: Boolean,
    ): Boolean = resolved && enabled && applicationEnabled && exported && permissionGranted
}
