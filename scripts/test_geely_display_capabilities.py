#!/usr/bin/env python3
"""Source safety boundaries; Kotlin/Robolectric tests cover behavior when the SDK is available."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
COMMON = ROOT / "common/src/main/java/com/shilapi/xcertplay"


class GeelyDisplaySourceContract(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.capabilities = (COMMON / "GeelyDisplayCapabilities.kt").read_text()
        cls.policy = (COMMON / "GeelyDisplayPolicy.kt").read_text()
        cls.hud = (COMMON / "GeelyHudProjection.kt").read_text()
        cls.map = (COMMON / "VehicleMapProjection.kt").read_text()
        cls.layout = (COMMON / "GeelyProjectionLayout.kt").read_text()
        cls.host = (COMMON / "CarPlayHostActivity.kt").read_text()

    def test_enumeration_uses_public_read_only_android_interfaces(self):
        self.assertIn("manager.displays", self.capabilities)
        self.assertIn("DISPLAY_CATEGORY_PRESENTATION", self.capabilities)
        self.assertIn("Display.FLAG_PRIVATE == 0", self.capabilities)
        for forbidden in ("createVirtualDisplay", "getDeclaredMethod", "setDisplay", "Settings.Secure",
                          "Runtime.getRuntime", "ProcessBuilder", "adb ", "service call"):
            self.assertNotIn(forbidden, self.capabilities)

    def test_roles_and_oem_limitations_are_explicit(self):
        self.assertIn('get() = "unconfirmed"', self.policy)
        self.assertIn("no verified Geely IPC/service contract, permission model, or screen-role mapping", self.capabilities)
        self.assertIn("physical visibility is unverified", self.capabilities)

    def test_overlays_require_opt_in_and_cannot_receive_touch_or_focus(self):
        for source in (self.hud, self.map):
            for forbidden in ("sendBroadcast", "getDeclaredMethod", "BydNavigationOutputs",
                              "BydHudProtocol", "ProjectionVehicleReader", "VehicleProjectionClient"):
                self.assertNotIn(forbidden, source)
            for required in ("TYPE_APPLICATION_OVERLAY", "Settings.canDrawOverlays", "FLAG_NOT_TOUCHABLE",
                             "FLAG_NOT_FOCUSABLE", "FLAG_HARDWARE_ACCELERATED", "createDisplayContext(display)"):
                self.assertIn(required, source)
        self.assertIn("if (!AirPlayPersistence.loadGeelyHudEnabled(activity))", self.hud)
        self.assertIn("VehicleMapSettings.enabled(context)", self.map)
        self.assertIn("GeelyVehiclePropertyReader(activity)", self.hud)

    def test_saved_selection_matches_id_and_name_of_public_secondary_display(self):
        for source in (self.hud, self.map):
            self.assertNotIn('contains("hud"', source)
            self.assertIn("it.id == id && it.name == name", source)
            self.assertIn(".isProjectionTarget(", source)
        for guard in ("displayId != Display.DEFAULT_DISPLAY", "flags and Display.FLAG_PRIVATE == 0",
                      "state == Display.STATE_ON", "saveGeelyHudDisplay("):
            self.assertIn(guard, self.hud)

    def test_route_gaps_do_not_destroy_the_hud_or_take_the_widget_listener(self):
        self.assertIn("setHudNavigationListener(GeelyHudProjection::update)", self.host)
        self.assertNotRegex(self.hud, r"CarPlayGlance\.listener\s*=")
        self.assertNotIn("guidance == null && visible.all", self.hud)
        self.assertIn("this.guidance = GeelyHudProjection.guidance", self.hud)
        self.assertIn("event.pointerCount == 3 && GeelyHudProjection.threeFingerEnabled(this)", self.host)

    def test_foreground_lifecycle_starts_and_cleans_up_both_readers(self):
        for hook in ("geelyWindowDiagnostics.start()", "GeelyHudProjection.attach(this)",
                     "geelyWindowDiagnostics.stop()", "GeelyHudProjection.detach(this)",
                     "setHudNavigationListener(null)", "VehicleMapProjection.close(controller)"):
            self.assertIn(hook, self.host)
        self.assertIn("unregisterDisplayListener(this)", self.hud)
        self.assertIn("mainHandler.removeCallbacks(refreshValues)", self.hud)
        self.assertIn("vehicleReader?.close()", self.hud)
        self.assertRegex(self.hud, r"if \(!CarPlayGlance.snapshot\(\).connected\) \{[^}]*detachWindow\(\)")
        self.assertRegex(self.hud, r"private fun detachWindow\(\) \{[^}]*stopVehicleReader\(\)")

    def test_map_poll_reuses_listener_target_and_deduplicates_visibility(self):
        poll = self.map.split("private fun refresh()", 1)[1].split("private fun createWindow(", 1)[0]
        for call in ("availableDisplays(", "getDisplay(", "createDisplayContext(", "VehicleMapSettings.screen("):
            self.assertNotIn(call, poll)
        for token in ("registerDisplayListener(this, main)", "unregisterDisplayListener(this)",
                      "main.postDelayed(this, 500L)", "if (outputVisible == visible) return",
                      "display.name != selection.name", "screen.id == GeelyHudProjection.hostDisplayId()",
                      "VehicleMapSettings.matches(context, selection.screen)"):
            self.assertIn(token, self.map)
        self.assertEqual(1, self.map.count("setDashboardMapOutputVisible("))

    def test_hud_clock_only_and_draw_reuses_objects(self):
        self.assertIn("val showClock = elements.any { it.visible && it.field == ProjectionField.CLOCK }", self.hud)
        self.assertIn("if (showClock) mainHandler.postDelayed(refreshValues, 1_000L)", self.hud)
        self.assertIn("if (clockRunning) mainHandler.postDelayed(this, 1_000L)", self.hud)
        self.assertIn("cachedDisplayContext?.takeIf", self.hud)
        self.assertIn("if (json != cachedJson)", self.layout)
        self.assertRegex(self.host, r"activeAirPlaySession = null\s+GeelyHudProjection.applyLayout\(\)")
        draw = self.layout.split("private fun contentArea()", 1)[1].split("override fun onTouchEvent", 1)[0]
        for call in (".filter {", "RectF(", "Date("):
            self.assertNotIn(call, draw)

    def test_window_measurements_never_sum_physical_screens(self):
        self.assertIn("GeelyWindowGeometry(decor.width, decor.height", self.capabilities)
        self.assertIn("ViewCompat.getRootWindowInsets(decor)", self.capabilities)
        self.assertNotRegex(self.capabilities, r"\.sum(?:Of)?\s*\(")
        self.assertNotIn("setOnApplyWindowInsetsListener", self.capabilities)


if __name__ == "__main__":
    unittest.main()
