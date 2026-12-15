package com.shilapi.xcertplay.vehicle

import android.bluetooth.BluetoothProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothAudioHandoffTest {
    private val peer = "A0:01:02:03:04:05"

    @Test fun onlyKx11WithCarPlayAudioAndMatchingPeerQualifies() {
        assertEquals(peer, handoffPeer(true, false, peer, peer.lowercase()))
        assertNull(handoffPeer(false, false, peer, peer))
        assertNull(handoffPeer(true, true, peer, peer))
        assertNull(handoffPeer(true, false, null, peer))
        assertNull(handoffPeer(true, false, peer, "A0:01:02:03:04:06"))
        assertNull(handoffPeer(true, false, peer, ""))
        for (invalid in listOf("iPhone", "", "02:00:00:00:00:00", "00:00:00:00:00:00", "FF:FF:FF:FF:FF:FF")) {
            assertNull(handoffPeer(true, false, invalid, invalid))
        }
    }

    @Test fun noReconnectForAbsentOrRejectedDisconnect() {
        val lease = HandoffLease()
        lease.owners++
        lease.suppress(false) { error("not connected") }
        lease.suppress(true) { false }
        lease.owners--
        assertTrue(lease.restore(true, BluetoothProfile.STATE_DISCONNECTED) { error("not ours") })
    }

    @Test fun waitForLastOwnerAndCompletedDisconnect() {
        val lease = HandoffLease()
        lease.owners = 2
        lease.suppress(true) { true }
        lease.suppress(false) { error("already disconnected") }
        lease.owners--
        assertTrue(lease.restore(true, BluetoothProfile.STATE_DISCONNECTED) { error("still in use") })
        lease.owners--
        assertFalse(lease.restore(true, BluetoothProfile.STATE_DISCONNECTING) { error("not yet") })
        var calls = 0
        assertTrue(lease.restore(true, BluetoothProfile.STATE_DISCONNECTED) { calls++; true })
        assertEquals(1, calls)
    }

    @Test fun neverReconnectUnbondedOrAlreadyConnectedPhone() {
        val lease = HandoffLease()
        lease.owners++
        lease.suppress(true) { true }
        lease.owners--
        assertTrue(lease.restore(false, BluetoothProfile.STATE_DISCONNECTED) { error("unbonded") })
        assertTrue(lease.restore(true, BluetoothProfile.STATE_CONNECTED) { error("connected") })
    }
}
