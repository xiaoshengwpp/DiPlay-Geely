package com.shilapi.xcertplay

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Looper
import android.view.Display
import com.shilapi.xcertplay.airplay.CarPlayClusterDisplay
import com.shilapi.xcertplay.hud.CarPlayHudGuidance
import com.shilapi.xcertplay.glance.CarPlayGlance
import com.shilapi.xcertplay.host.R
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowDisplayManager
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
class GeelyHudProjectionLifecycleTest {
    private lateinit var activity: Activity
    private var displayId = -1
    private val target get() = GeelyHudProjection.availableDisplays(activity).single { it.id == displayId }
    private val panel get() = activity.getSystemService(DisplayManager::class.java).getDisplay(displayId)
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Before fun setup() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        displayId = ShadowDisplayManager.addDisplay("w1280dp-h480dp-mdpi", 5)
        shadowOf(panel).setFlags(Display.FLAG_PRESENTATION)
        ShadowSettings.setCanDrawOverlays(false)
        CarPlayGlance.setConnected(true)
        GeelyHudProjection.attach(activity)
        idle()
    }

    @After fun cleanup() {
        GeelyHudProjection.detach(activity)
        idle()
        CarPlayGlance.setConnected(false)
        ShadowDisplayManager.removeDisplay(displayId)
        activity.finish()
    }

    @Test fun explicitSelectionPersistsAcrossDetachButCannotMatchReusedIdsOrNames() {
        assertNull(GeelyHudProjection.selectedDisplay(activity))
        GeelyHudProjection.selectDisplay(activity, target)
        GeelyHudProjection.detach(activity)
        idle()
        assertEquals(target, GeelyHudProjection.selectedDisplay(activity))
        AirPlayPersistence.saveGeelyHudDisplay(activity, displayId, "other")
        assertNull(GeelyHudProjection.selectedDisplay(activity))
        AirPlayPersistence.saveGeelyHudDisplay(activity, -1, target.name)
        assertNull(GeelyHudProjection.selectedDisplay(activity))
        GeelyHudProjection.selectDisplay(activity, null)
        assertNull(GeelyHudProjection.selectedDisplay(activity))
    }

    @Test fun neitherProjectionCanUseTheDefaultOrAPrivateDisplay() {
        assertFalse(GeelyHudProjection.availableDisplays(activity).any { it.id == Display.DEFAULT_DISPLAY })
        GeelyHudProjection.selectDisplay(activity, target)
        VehicleMapSettings.select(activity, target)
        shadowOf(panel).setFlags(Display.FLAG_PRIVATE or Display.FLAG_PRESENTATION)
        assertNull(GeelyHudProjection.selectedDisplay(activity))
        assertNull(VehicleMapSettings.screen(activity))
    }

    @Test fun permissionIsRequiredAndDetachClearsGuidanceNotConsent() {
        GeelyHudProjection.selectDisplay(activity, target)
        AirPlayPersistence.saveGeelyHudEnabled(activity, true)
        val turn = CarPlayHudGuidance(45, 2, "Road", 123456789L, 400L)
        GeelyHudProjection.update(turn)
        idle()
        assertTrue(GeelyHudProjection.diagnosticReport(activity).contains("stage=OVERLAY_PERMISSION_REQUIRED"))
        assertEquals(turn, GeelyHudProjection.currentGuidance())
        assertEquals(R.string.projection_permission_required, GeelyHudProjection.flyNavigation(activity))
        GeelyHudProjection.update(null)
        idle()
        assertNull(GeelyHudProjection.currentGuidance())
        GeelyHudProjection.update(turn)
        GeelyHudProjection.detach(activity)
        idle()
        assertNull(GeelyHudProjection.currentGuidance())
        assertTrue(AirPlayPersistence.loadGeelyHudEnabled(activity))
    }

    @Test fun sessionEndClearsGuidanceWithoutWaitingForAClockTick() {
        GeelyHudProjection.selectDisplay(activity, target)
        AirPlayPersistence.saveGeelyHudEnabled(activity, true)
        GeelyHudProjection.update(CarPlayHudGuidance(150, 2, "Road"))
        idle()
        assertNotNull(GeelyHudProjection.currentGuidance())
        CarPlayGlance.setConnected(false)
        GeelyHudProjection.applyLayout()
        idle()
        assertNull(GeelyHudProjection.currentGuidance())
        assertTrue(GeelyHudProjection.diagnosticReport(activity).contains("stage=DISCONNECTED"))
    }

    @Test fun layoutCacheTracksStoredJsonIncludingReset() {
        val first = GeelyProjectionLayout.load(activity)
        assertSame(first, GeelyProjectionLayout.load(activity))
        GeelyProjectionLayout.save(activity, listOf(ProjectionElement(ProjectionField.CLOCK, 0f, 0f, 1f, 1f)))
        val updated = GeelyProjectionLayout.load(activity)
        assertEquals(ProjectionField.CLOCK, updated.single().field)
        assertSame(updated, GeelyProjectionLayout.load(activity))
        activity.getSharedPreferences("geely_projection_layout", 0).edit().remove("layout").apply()
        assertEquals(GeelyProjectionLayout.defaults(), GeelyProjectionLayout.load(activity))
    }

    @Test fun mapRequiresExplicitOptInAndKeepsNegotiatedAndVisibleGeometrySeparate() {
        assertNull(VehicleMapSettings.plan(activity))
        VehicleMapSettings.setEnabled(activity, true)
        assertNull(VehicleMapSettings.plan(activity))
        VehicleMapSettings.select(activity, target)
        val auto = requireNotNull(VehicleMapSettings.plan(activity))
        assertEquals(target.width, auto.width)
        assertEquals(target.height, auto.visibleHeight)
        VehicleMapSettings.saveGeometry(activity, listOf(1600, 900, 720))
        val config = requireNotNull(VehicleMapSettings.plan(activity)).config()
        assertEquals(CarPlayClusterDisplay.MAP_URL, config.initialUrl)
        assertEquals(1600, config.widthPixels)
        assertEquals(900, config.heightPixels)
        assertEquals(180, config.viewArea?.bottom)
        assertTrue(runCatching { VehicleMapSettings.saveGeometry(activity, listOf(640, 480, 481)) }.isFailure)
        VehicleMapSettings.setEnabled(activity, false)
        assertNull(VehicleMapSettings.plan(activity))
    }

    @Test fun editorPersistsVisibilityAndRejectsDuplicatesAndOutOfBoundsCards() {
        val clock = ProjectionElement(ProjectionField.CLOCK, 0.25f, 0.5f, 0.5f, 0.5f, false)
        GeelyProjectionLayout.save(activity, listOf(clock))
        assertEquals(listOf(clock), GeelyProjectionLayout.load(activity))
        assertTrue(runCatching { GeelyProjectionLayout.encode(listOf(clock, clock)) }.isFailure)
        assertTrue(runCatching { clock.copy(x = 0.75f).validated() }.isFailure)
        assertTrue(runCatching { clock.copy(width = Float.NaN).validated() }.isFailure)
        assertEquals(1f, clock.resized(3f).validated().width, 0f)
        assertEquals(0.08f, clock.resized(0.01f).validated().height, 0f)
        assertFalse(GeelyHudProjection.threeFingerEnabled(activity))
        GeelyHudProjection.setThreeFingerEnabled(activity, true)
        assertTrue(GeelyHudProjection.threeFingerEnabled(activity))
    }
}
