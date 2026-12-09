package com.example.phonenet_mobile.presentation

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

enum class InternetConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    SOCKS5_CONNECTED,
    HTTP_SUCCESS,
    HTTPS_SUCCESS,
    ERROR
}

enum class VpnConnectionStatus {
    STOPPED,
    STARTING,
    VPN_INTERFACE_READY,
    CONNECTING_TO_PROXY,
    TUNNEL_CONNECTED,
    ERROR
}

data class PhoneNetUiState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val isLoading: Boolean = false,
    val lastCommand: String? = null,
    val lastResponse: String? = null,
    val errorMessage: String? = null,
    val internetStatus: InternetConnectionStatus = InternetConnectionStatus.DISCONNECTED,
    val internetIsLoading: Boolean = false,
    val httpResult: String? = null,
    val httpsResult: String? = null,
    val internetErrorMessage: String? = null,
    val vpnStatus: VpnConnectionStatus = VpnConnectionStatus.STOPPED,
    val vpnErrorMessage: String? = null,
    val vpnTxPackets: Long = 0,
    val vpnTxBytes: Long = 0,
    val vpnRxPackets: Long = 0,
    val vpnRxBytes: Long = 0
)