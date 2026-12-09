package com.example.phonenet_mobile.vpn

import java.net.InetSocketAddress
import java.net.Socket

object VpnPreflight {
    fun canReachProxy(
        host: String = VpnTestConfiguration.PROXY_HOST,
        port: Int = VpnTestConfiguration.PROXY_PORT,
        timeoutMs: Int = VpnTestConfiguration.PROXY_PREFLIGHT_TIMEOUT_MS,
        socketFactory: () -> Socket = ::Socket
    ): Result<Unit> = runCatching {
        socketFactory().use { socket ->
            socket.connect(InetSocketAddress(host, port), timeoutMs)
        }
    }
}