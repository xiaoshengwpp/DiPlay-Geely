package com.shilapi.xcertplay

import android.content.Context
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import com.shilapi.xcertplay.display.GeelyClusterCapability

/** The FX11 DIM switch is shared with the factory map and has no owner field. All calls use the UI thread. */
internal object GeelyClusterProjection {
    private const val TAG = "DiPlay-Cluster"
    private const val SERVICE = "DimNaviService"
    private const val DESCRIPTOR = "ecarx.dimprotocol.custom.service.IDimNaviService"
    private const val NOTIFY_PROJECT_SCREEN_SWITCH = 9
    private const val GET_PROJECT_SCREEN_STATUS = 10

    private var owner: ClusterMapPresentation? = null

    fun holdsDisplay(displayId: Int): Boolean = owner?.display?.displayId == displayId

    fun poll(context: Context, presentation: ClusterMapPresentation, watchdog: ClusterProjectionWatchdog): Boolean {
        if (!presentation.geelyProjection ||
            GeelyClusterDisplay.activeDisplay(context)?.displayId != presentation.display.displayId
        ) return false
        if (owner != null && owner !== presentation) return false
        val projecting = status()
        if (projecting == false && (owner === presentation || AirPlayPersistence.loadClusterProjectionHeld(context))) {
            owner = null
            AirPlayPersistence.saveClusterProjectionHeld(context, false)
        }
        if (watchdog.onStatus(projecting) && set(true)) {
            owner = presentation
            watchdog.assertedProjection()
            AirPlayPersistence.saveClusterProjectionHeld(context, true)
        }
        return owner === presentation
    }

    fun handBack(context: Context, presentation: ClusterMapPresentation, watchdog: ClusterProjectionWatchdog) {
        if (owner !== presentation) return
        owner = null
        val projecting = status()
        if (projecting == false || (watchdog.shouldHandBack(projecting) && set(false))) {
            AirPlayPersistence.saveClusterProjectionHeld(context, false)
        }
    }

    /** A previous process can be killed while its last frame is still visible. */
    fun releaseStale(context: Context) {
        val action = staleProjectionAction(
            heldInProcess = owner != null,
            claimed = AirPlayPersistence.loadClusterProjectionHeld(context),
            supported = GeelyClusterCapability.supported(),
            projecting = ::status,
        )
        if (action == StaleProjectionAction.FORGET ||
            (action == StaleProjectionAction.HAND_BACK && set(false))) {
            AirPlayPersistence.saveClusterProjectionHeld(context, false)
        }
    }

    private fun status(): Boolean? = transact(GET_PROJECT_SCREEN_STATUS) { it.readInt() != 0 }

    private fun set(on: Boolean): Boolean =
        transact(NOTIFY_PROJECT_SCREEN_SWITCH, { it.writeInt(if (on) 1 else 0) }) { true } == true

    private fun <T> transact(
        code: Int,
        write: (Parcel) -> Unit = {},
        read: (Parcel) -> T,
    ): T? {
        val binder = service() ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            write(data)
            if (!binder.transact(code, data, reply, 0)) return null
            reply.readException()
            read(reply)
        } catch (error: Exception) {
            Log.w(TAG, "DIM projection transaction $code failed", error)
            null
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun service(): IBinder? = runCatching {
        Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java)
            .invoke(null, SERVICE) as? IBinder
    }.getOrNull()
}

internal enum class StaleProjectionAction { NONE, FORGET, HAND_BACK }

internal fun staleProjectionAction(
    heldInProcess: Boolean,
    claimed: Boolean,
    supported: Boolean,
    projecting: () -> Boolean?,
): StaleProjectionAction {
    if (heldInProcess || !claimed) return StaleProjectionAction.NONE
    if (!supported) return StaleProjectionAction.FORGET
    return when (projecting()) {
        true -> StaleProjectionAction.HAND_BACK
        false -> StaleProjectionAction.FORGET
        null -> StaleProjectionAction.NONE
    }
}
