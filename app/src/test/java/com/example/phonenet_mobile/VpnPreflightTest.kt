package com.example.phonenet_mobile

import com.example.phonenet_mobile.vpn.VpnPreflight
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

class VpnPreflightTest {
    @Test
    fun reachableProxyPasses() {
        ServerSocket(0).use { server ->
            val result = VpnPreflight.canReachProxy(port = server.localPort)
            assertTrue(result.isSuccess)
        }
    }

    @Test
    fun unavailableProxyFails() {
        val port = ServerSocket(0).use { it.localPort }
        val result = VpnPreflight.canReachProxy(port = port, timeoutMs = 100)
        assertFalse(result.isSuccess)
    }
}