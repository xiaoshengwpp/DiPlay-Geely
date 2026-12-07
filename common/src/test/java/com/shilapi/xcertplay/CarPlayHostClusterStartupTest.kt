package com.shilapi.xcertplay

import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import com.shilapi.xcertplay.airplay.AirPlayDisplayConfig
import com.shilapi.xcertplay.airplay.AirPlaySession
import com.shilapi.xcertplay.airplay.AirPlaySessionListener
import com.shilapi.xcertplay.display.GeelyClusterCapability
import java.util.concurrent.ExecutorService
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.*
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowBuild
import org.robolectric.shadows.ShadowDisplayManager
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@LooperMode(LooperMode.Mode.PAUSED)
class CarPlayHostClusterStartupTest {
    private lateinit var activity: CarPlayHostActivity
    private lateinit var session: AirPlaySession
    private var displayId = 0

    @Before fun setUp() {
        ShadowBuild.setDevice("msmnile_gvmq")
        ShadowBuild.setProduct("geely_fx11")
        ShadowBuild.setModel("CS11_A4")
        activity = Robolectric.buildActivity(CarPlayHostActivity::class.java).get()
        displayId = ShadowDisplayManager.addDisplay("w1920dp-h720dp-mdpi", 5)
        shadowOf(activity.getSystemService(DisplayManager::class.java).getDisplay(displayId))
            .setFlags(Display.FLAG_PRESENTATION)
        session = mock(AirPlaySession::class.java)
        ReflectionHelpers.setField(activity, "activeAirPlaySession", session)
        ReflectionHelpers.setField(activity, "isActivityStarted", true)
    }

    @After fun tearDown() {
        invoke<Unit>("dismissGeelyClusterPresentation")
        GeelyClusterCapability.setOptedIn(activity, false)
        ReflectionHelpers.getField<Handler>(activity, "mainHandler").removeCallbacksAndMessages(null)
        ShadowDisplayManager.removeDisplay(displayId)
        for (name in listOf("teardownExecutor", "airPlayCommandExecutor")) {
            ReflectionHelpers.getField<ExecutorService>(activity, name).shutdownNow()
        }
        MapMirrors.streamAspect = MapMirrors.PHYSICAL_STREAM_ASPECT
    }

    @Test fun legacyClusterConsentCannotAdvertiseOrOpenAGeelyPresentation() {
        activity.getSharedPreferences("xcertplay_airplay", 0).edit()
            .putBoolean("cluster_map_enabled", true).putBoolean("adb_cluster_activity_enabled", true).commit()
        assertNull(invoke<AirPlayDisplayConfig?>("clusterDisplayConfig"))
        mockConstruction(ClusterMapPresentation::class.java).use { windows ->
            firstFrame()
            assertTrue(windows.constructed().isEmpty())
        }
    }

    @Test fun optedInWindowWaitsForTheActiveSessionsMainFrame() {
        GeelyClusterCapability.setOptedIn(activity, true)
        assertEquals(1920, invoke<AirPlayDisplayConfig>("clusterDisplayConfig").widthPixels)
        mockConstruction(ClusterMapPresentation::class.java).use { windows ->
            invoke<Unit>("ensureClusterPresentation")
            listener().onVideoFrameRendered(mock(AirPlaySession::class.java))
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(windows.constructed().isEmpty())

            firstFrame()
            verify(windows.constructed().single()).show()
            firstFrame()
            assertEquals(1, windows.constructed().size)
        }
    }

    @Test fun backgroundHostAndRevokedConsentCannotOpenTheNegotiatedWindow() {
        GeelyClusterCapability.setOptedIn(activity, true)
        assertNotNull(invoke<AirPlayDisplayConfig?>("clusterDisplayConfig"))
        mockConstruction(ClusterMapPresentation::class.java).use { windows ->
            ReflectionHelpers.setField(activity, "isActivityStarted", false)
            firstFrame()
            ReflectionHelpers.setField(activity, "isActivityStarted", true)
            GeelyClusterCapability.setOptedIn(activity, false)
            firstFrame()
            assertTrue(windows.constructed().isEmpty())
        }
    }

    private fun firstFrame() {
        `when`(session.hasRenderedMainFrame).thenReturn(true)
        listener().onVideoFrameRendered(session)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun listener(): AirPlaySessionListener =
        ReflectionHelpers.callInstanceMethod(activity, "createSessionListener",
            ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, 0))

    private fun <T> invoke(name: String): T = ReflectionHelpers.callInstanceMethod(activity, name)
}
