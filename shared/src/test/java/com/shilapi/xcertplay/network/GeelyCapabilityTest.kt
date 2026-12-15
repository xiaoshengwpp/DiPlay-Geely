package com.shilapi.xcertplay.network

import org.junit.Assert.*
import org.junit.Test

class GeelyCapabilityTest {
    @Test fun kx11RevisionEvidenceIsSeparateFromSteeringAndClusterSupport() {
        val build = "rb-geely-idc20_oneos_kx11-a3-sop_bosch_dev_2026.12.3"
        assertTrue(GeelyCapability.isKx11A3("KX11_A3", null, null))
        assertTrue(GeelyCapability.isKx11A3("kx11-a3", null, null))
        assertTrue(GeelyCapability.isKx11A3("KX11", null, build))
        assertFalse(GeelyCapability.isKx11A3("KX11_A2", build, null))
        assertFalse(GeelyCapability.isKx11A3("KX11_A30", null, null))
        assertFalse(GeelyCapability.isKx11A3("KX11", null, null))
        assertTrue(GeelyCapability.matchesObservedKx11A3Build(build, null))
        assertTrue(GeelyCapability.matchesObservedKx11A3Build(null, build))
        for (other in listOf(null, "kx11_a2a3_2.5_sop", "DHU6A5G", build + "0", build.replace("a3", "a2"))) {
            assertFalse(GeelyCapability.matchesObservedKx11A3Build(other, null))
        }
        assertTrue(GeelyCapability.knownHardware("geely_kx11", "KX11_A3", "DesaySV", 30))
        assertFalse(com.shilapi.xcertplay.display.GeelyClusterCapability.supported("msmnile_gvmq", "geely_kx11", "KX11_A3"))
    }

    @Test fun automaticDetectionIsLimitedToExactKx11Identifiers() {
        for (model in listOf("KX11", "KX11_A2", "kx11-a3", "geely_kx11")) {
            assertTrue(GeelyCapability.knownHardware(null, model, null, 30))
        }
        assertTrue(GeelyCapability.knownHardware("geely_kx11", null, null, 30))
        for (model in listOf(null, "", "CS11_A4", "KX11_A30", "KX11_A3_other")) {
            assertFalse(GeelyCapability.knownHardware("geely_fx11", model, "DesaySV", 30))
        }
    }

    @Test fun unknownHardwareRequiresExplicitManualOptIn() {
        assertFalse(GeelyCapability.inputAllowed(knownHardware = false, manualEnabled = false))
        assertTrue(GeelyCapability.inputAllowed(knownHardware = false, manualEnabled = true))
        assertFalse(GeelyCapability.inputAllowed(knownHardware = true, manualEnabled = false))
        assertTrue(GeelyCapability.inputAllowed(knownHardware = true, manualEnabled = null))
        assertFalse(GeelyCapability.inputAllowed(knownHardware = false, manualEnabled = null))
    }

    @Test fun consentCannotBypassAnyMissingServiceCapability() {
        for (mask in 0 until 32) {
            assertEquals("capability mask=$mask", mask == 31, GeelyCapability.inputServiceUsable(
                resolved = mask and 1 != 0,
                enabled = mask and 2 != 0,
                applicationEnabled = mask and 4 != 0,
                exported = mask and 8 != 0,
                permissionGranted = mask and 16 != 0,
            ))
        }
    }
}
