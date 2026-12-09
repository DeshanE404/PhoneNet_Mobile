package com.example.phonenet_mobile

import com.example.phonenet_mobile.vpn.VpnTestConfiguration
import org.junit.Assert.assertEquals
import org.junit.Test

class VpnTestConfigurationTest {
    @Test
    fun configurationDoesNotUseDefaultInternetRoute() {
        assertEquals("10.123.0.1", VpnTestConfiguration.ADDRESS)
        assertEquals(24, VpnTestConfiguration.PREFIX_LENGTH)
        assertEquals("10.123.0.0", VpnTestConfiguration.TEST_ROUTE)
        assertEquals(24, VpnTestConfiguration.TEST_ROUTE_PREFIX_LENGTH)
        assertEquals("0.0.0.0", VpnTestConfiguration.DEFAULT_ROUTE)
        assertEquals(0, VpnTestConfiguration.DEFAULT_ROUTE_PREFIX_LENGTH)
        assertEquals("10.123.0.0", VpnTestConfiguration.ACTIVE_ROUTE)
        assertEquals(24, VpnTestConfiguration.ACTIVE_ROUTE_PREFIX_LENGTH)
        assertEquals(false, VpnTestConfiguration.usesDefaultRoute())
        assertEquals(1500, VpnTestConfiguration.MTU)
        assertEquals("127.0.0.1", VpnTestConfiguration.PROXY_HOST)
        assertEquals(27184, VpnTestConfiguration.PROXY_PORT)
        val yaml = VpnTestConfiguration.hevConfiguration()
        assertEquals(true, yaml.contains("address: '127.0.0.1'"))
        assertEquals(true, yaml.contains("port: 27184"))
        assertEquals(false, yaml.contains("udp:"))
    }
}