package com.shilapi.xcertplay.vehicle

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.Closeable

/** Never select a device by name, preference, a phone command, or position in the bond list. */
internal fun handoffPeer(kx11: Boolean, carBluetooth: Boolean, rfcomm: String?, airPlay: String): String? {
    if (!kx11 || carBluetooth || rfcomm == null || !rfcomm.equals(airPlay, true)) return null
    val address = rfcomm.uppercase()
    return address.takeIf {
        it.matches(Regex("[0-9A-F]{2}(:[0-9A-F]{2}){5}")) &&
            it !in setOf("00:00:00:00:00:00", "02:00:00:00:00:00", "FF:FF:FF:FF:FF:FF")
    }
}

/** Shared by overlapping controllers for the same address. All access is on the main looper. */
internal class HandoffLease {
    var owners = 0
    var disconnected = false
        private set

    fun suppress(connected: Boolean, disconnect: () -> Boolean) {
        if (owners > 0 && connected) disconnected = disconnect()
    }

    /** False means the disconnect is still settling, or the stack rejected a reconnect. */
    fun restore(bonded: Boolean, state: Int, connect: () -> Boolean): Boolean {
        if (!disconnected || owners > 0 || !bonded) return true
        return when (state) {
            BluetoothProfile.STATE_DISCONNECTING -> false
            BluetoothProfile.STATE_DISCONNECTED -> connect()
            else -> true
        }
    }
}

/** KX11 firmware may expose A2DP sink control. Never change pairing, radio, HFP or source profiles. */
@SuppressLint("MissingPermission")
internal class BluetoothAudioHandoff(
    private val app: Context,
    private val address: String,
    private val current: () -> Boolean,
    private val report: (String) -> Unit,
) : Closeable, BluetoothProfile.ServiceListener {
    private val main = Handler(Looper.getMainLooper())
    private var adapter: BluetoothAdapter? = null
    private var proxy: BluetoothProfile? = null
    private var lease: HandoffLease? = null
    @Volatile private var closed = false

    private fun permitted() = if (Build.VERSION.SDK_INT >= 31) {
        app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else {
        app.checkSelfPermission(Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
            app.checkSelfPermission(Manifest.permission.BLUETOOTH_ADMIN) == PackageManager.PERMISSION_GRANTED
    }

    fun start() {
        main.post {
            if (closed || !current() || !permitted() || lease != null) return@post
            try {
                adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
                if (bondedPeer() == null) return@post
                if (adapter?.getProfileProxy(app, this, A2DP_SINK) != true) {
                    report("Audio: Bluetooth sink profile unavailable")
                }
            } catch (e: Exception) { unavailable(e) }
        }
    }

    private fun bondedPeer() = adapter?.takeIf { permitted() && it.isEnabled }
        ?.getRemoteDevice(address)?.takeIf { it.bondState == BluetoothDevice.BOND_BONDED }

    override fun onServiceConnected(profile: Int, connected: BluetoothProfile) {
        main.post {
            if (closed || profile != A2DP_SINK || !current()) {
                release(connected)
                return@post
            }
            if (lease == null) lease = leases.getOrPut(address) { HandoffLease() }.also { it.owners++ }
            proxy = connected
            try {
                val device = bondedPeer() ?: return@post
                // Require both public firmware operations before changing anything. Android may
                // hide or deny them; do not relax reflection or Bluetooth permission checks.
                connected.javaClass.getMethod("connect", BluetoothDevice::class.java)
                val disconnect = connected.javaClass.getMethod("disconnect", BluetoothDevice::class.java)
                lease?.suppress(connected.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED) {
                    !closed && current() && permitted() && disconnect.invoke(connected, device) == true
                }
            } catch (e: Exception) { unavailable(e) }
        }
    }

    override fun onServiceDisconnected(profile: Int) {
        // Retain the proxy for closeProfileProxy; Android may rebind the service.
    }

    override fun close() {
        closed = true
        main.post {
            val owned = lease ?: return@post
            lease = null
            owned.owners--
            val connected = proxy
            proxy = null
            restore(owned, connected, 20)
        }
    }

    private fun restore(owned: HandoffLease, profile: BluetoothProfile?, retries: Int) {
        if (owned.owners == 0 && leases[address] === owned) {
            try {
                val device = if (owned.disconnected) bondedPeer() else null
                if (profile != null) {
                    val state = device?.let { profile.getConnectionState(it) } ?: BluetoothProfile.STATE_DISCONNECTED
                    val done = owned.restore(device != null, state) {
                        device != null && permitted() && profile.javaClass.getMethod("connect", BluetoothDevice::class.java)
                            .invoke(profile, device) == true
                    }
                    if (!done && retries > 0) {
                        main.postDelayed({ restore(owned, profile, retries - 1) }, 250L)
                        return
                    }
                    if (!done) report("Audio: Bluetooth sink reconnect timed out")
                }
            } catch (e: Exception) { unavailable(e) }
            leases.remove(address)
        }
        if (profile != null) release(profile)
    }

    private fun release(profile: BluetoothProfile) {
        runCatching { adapter?.closeProfileProxy(A2DP_SINK, profile) }
    }

    private fun unavailable(error: Exception) = report("Audio: Bluetooth handoff unavailable: ${error.javaClass.simpleName}")

    private companion object {
        const val A2DP_SINK = 11
        val leases = mutableMapOf<String, HandoffLease>()
    }
}
