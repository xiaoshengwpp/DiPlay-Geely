package com.shilapi.xcertplay.network

import java.net.Inet4Address
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EcarxClientRouteTest {
    private fun ip(text: String) = EcarxHotspotReader.numericAddress(text) as Inet4Address
    private val source = ip("198.18.34.2")
    private val peer = ip("192.168.43.20")
    private val factory = HotspotInterfaceSnapshot("eth1.2", 7, true, listOf(source), false)
    private val legacy = HotspotInterfaceSnapshot("eth0.3", 8, true, listOf(ip("198.18.35.2")), false)
    private val sample = HotspotNetworkSnapshot(listOf(legacy, factory), emptySet(), emptySet(), null,
        apEnabled = false, vendorHostAddresses = mapOf(factory.name to source))
    private fun select(value: HotspotNetworkSnapshot) = selectHotspotInterface(value) {}

    @Test fun verifiedClientRouteNotLegacyNameCanOverrideAndroidOff() {
        val selected = checkNotNull(select(sample))
        assertEquals(factory.name, selected.name)
        assertTrue(selected.factoryRoute)
        assertFalse(selected.sameAddress(selected.copy(factoryRoute = false)))
        assertNull(select(sample.copy(vendorHostAddresses = emptyMap())))
        assertNull(select(sample.copy(vendorHostAddresses = mapOf(factory.name to source,
            legacy.name to legacy.addresses.first()))))
    }

    @Test fun staleAndUnownedUpstreamRoutesAreNotEvidence() {
        assertNull(select(sample.copy(vendorHostAddresses = mapOf(factory.name to ip("198.18.34.3")))))
        assertNull(select(sample.copy(wifiUpstreams = setOf(factory.name))))
        assertNull(select(sample.copy(consistent = false)))
        assertNull(select(sample.copy(interfaces = listOf(factory.copy(up = false)))))
    }

    @Test fun gatewayMustMatchUniqueLongestRouteAndTable() {
        val resolved = EcarxClientRoute.parseIpv4Route(
            "192.168.43.20 via 198.18.34.1 dev eth1.2 src 198.18.34.2 table 254")
        val route = checkNotNull(EcarxClientRoute.parseIpv4Route("192.168.43.0/24 via 198.18.34.1 dev eth1.2"))
        fun decide(vararg entries: EcarxIpv4Route) = EcarxClientRoute.routedDecision(
            peer, source, factory.name, 24, resolved, entries.toList())
        assertEquals("verified_factory_gateway", decide(route))
        assertEquals("no_specific_client_route", decide(route.copy(table = "other")))
        assertEquals("ambiguous_specific_client_routes", decide(route, route.copy(interfaceName = legacy.name)))
        assertNull(EcarxClientRoute.parseIpv4Route("default via 198.18.34.1 dev eth0.3"))
        assertFalse(EcarxClientRoute.kx11Source(28, "KX11-A3", "kx11", legacy.name, source))
        assertTrue(EcarxClientRoute.matchingMultipathRoute(listOf("192.168.43.0/24",
            "  nexthop via 198.18.34.1 dev eth1.2", "  nexthop via 198.18.35.1 dev eth0.3"), peer, "main"))
    }

    @Test fun onlyNumericClientsAndKnownNeighborMacAreAccepted() {
        assertNull(EcarxHotspotReader.numericAddress("client.invalid"))
        assertNull(EcarxHotspotReader.numericAddress("10.0.0.256"))
        val mac = "02:01:02:03:04:05"
        val line = "fe80::1 dev eth1.2 lladdr $mac REACHABLE"
        assertNull(EcarxHotspotReader.neighborEntry(line, emptySet()))
        assertNull(EcarxHotspotReader.neighborEntry(line.replace("REACHABLE", "FAILED"), setOf(mac)))
        assertEquals("fe80::1" to factory.name, EcarxHotspotReader.neighborEntry(line, setOf(mac)))
    }
}
