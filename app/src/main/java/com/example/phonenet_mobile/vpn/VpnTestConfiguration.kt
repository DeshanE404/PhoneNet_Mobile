package com.example.phonenet_mobile.vpn

object VpnTestConfiguration {
    const val ADDRESS = "10.123.0.1"
    const val PREFIX_LENGTH = 24
    const val TEST_ROUTE = "10.123.0.0"
    const val TEST_ROUTE_PREFIX_LENGTH = 24
    const val ACTIVE_ROUTE = TEST_ROUTE
    const val ACTIVE_ROUTE_PREFIX_LENGTH = TEST_ROUTE_PREFIX_LENGTH
    const val DEFAULT_ROUTE = "0.0.0.0"
    const val DEFAULT_ROUTE_PREFIX_LENGTH = 0
    const val MTU = 1500
    const val PROXY_HOST = "127.0.0.1"
    const val PROXY_PORT = 27184
    const val PROXY_PREFLIGHT_TIMEOUT_MS = 1_000

    fun hevConfiguration(): String = """
        tunnel:
          mtu: $MTU
          ipv4:
            address: $ADDRESS
          icmp: 'off'
        # Omit socks5.udp deliberately: HEV defaults to UDP-in-TCP when omitted;
        # current Windows SOCKS5 server supports TCP CONNECT only.
        socks5:
          address: '$PROXY_HOST'
          port: $PROXY_PORT
    """.trimIndent() + "\n"

    fun usesDefaultRoute(): Boolean = ACTIVE_ROUTE_PREFIX_LENGTH == 0
}