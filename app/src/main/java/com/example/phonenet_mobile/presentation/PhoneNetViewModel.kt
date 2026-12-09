package com.example.phonenet_mobile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonenet_mobile.data.network.InternetTestResult
import com.example.phonenet_mobile.data.network.PhoneNetTcpClient
import com.example.phonenet_mobile.data.network.Socks5ConnectionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException

open class PhoneNetViewModel(
    private val tcpClient: PhoneNetTcpClient = PhoneNetTcpClient(),
    private val connectionManager: Socks5ConnectionManager = Socks5ConnectionManager()
) : ViewModel() {
    private val _uiState = MutableStateFlow(PhoneNetUiState())
    val uiState: StateFlow<PhoneNetUiState> = _uiState.asStateFlow()

    fun sendPing() = sendCommand(command = "PING") { tcpClient.sendPing() }

    fun sendHello() = sendCommand(command = "HELLO") { tcpClient.sendHello() }

    fun testHttp() = testInternet("HTTP") { connectionManager.testHttp() }

    fun testHttps() = testInternet("HTTPS") { connectionManager.testHttps() }

    fun requestVpnStart() {
        if (_uiState.value.vpnStatus != VpnConnectionStatus.TUNNEL_CONNECTED) {
            _uiState.value = _uiState.value.copy(vpnStatus = VpnConnectionStatus.STARTING, vpnErrorMessage = null)
        }
    }

    fun onVpnStartCancelled() {
        _uiState.value = _uiState.value.copy(
            vpnStatus = VpnConnectionStatus.STOPPED,
            vpnErrorMessage = "VPN permission was not granted"
        )
    }

    fun onVpnStateChanged(
        state: String?,
        error: String?,
        txPackets: Long = 0,
        txBytes: Long = 0,
        rxPackets: Long = 0,
        rxBytes: Long = 0
    ) {
        _uiState.value = when (state) {
            "starting" -> _uiState.value.copy(vpnStatus = VpnConnectionStatus.STARTING, vpnErrorMessage = null)
            "vpn_interface_ready" -> _uiState.value.copy(vpnStatus = VpnConnectionStatus.VPN_INTERFACE_READY, vpnErrorMessage = null)
            "connecting_to_proxy" -> _uiState.value.copy(vpnStatus = VpnConnectionStatus.CONNECTING_TO_PROXY, vpnErrorMessage = null)
            "tunnel_connected" -> _uiState.value.copy(
                vpnStatus = VpnConnectionStatus.TUNNEL_CONNECTED,
                vpnErrorMessage = null,
                vpnTxPackets = txPackets,
                vpnTxBytes = txBytes,
                vpnRxPackets = rxPackets,
                vpnRxBytes = rxBytes
            )
            "stopped" -> _uiState.value.copy(vpnStatus = VpnConnectionStatus.STOPPED, vpnErrorMessage = null)
            "error" -> _uiState.value.copy(
                vpnStatus = VpnConnectionStatus.ERROR,
                vpnErrorMessage = error ?: "HEV tunnel failed"
            )
            else -> _uiState.value
        }
    }

    fun clearResults() {
        if (!_uiState.value.isLoading && !_uiState.value.internetIsLoading) {
            _uiState.value = PhoneNetUiState()
        }
    }

    private fun testInternet(protocol: String, request: suspend () -> InternetTestResult) {
        if (_uiState.value.isLoading || _uiState.value.internetIsLoading) return
        _uiState.value = _uiState.value.copy(
            internetStatus = InternetConnectionStatus.CONNECTING,
            internetIsLoading = true,
            internetErrorMessage = null,
            httpResult = if (protocol == "HTTP") null else _uiState.value.httpResult,
            httpsResult = if (protocol == "HTTPS") null else _uiState.value.httpsResult
        )
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = request()
                _uiState.value = _uiState.value.copy(
                    internetStatus = if (protocol == "HTTP") InternetConnectionStatus.HTTP_SUCCESS else InternetConnectionStatus.HTTPS_SUCCESS,
                    internetIsLoading = false,
                    httpResult = if (protocol == "HTTP") result.statusLine else _uiState.value.httpResult,
                    httpsResult = if (protocol == "HTTPS") result.statusLine else _uiState.value.httpsResult
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    internetStatus = InternetConnectionStatus.ERROR,
                    internetIsLoading = false,
                    internetErrorMessage = exception.message ?: "Internet connection test failed"
                )
            }
        }
    }

    private fun sendCommand(command: String, request: suspend () -> String) {
        if (_uiState.value.isLoading) return

        _uiState.value = _uiState.value.copy(
            connectionStatus = ConnectionStatus.CONNECTING,
            isLoading = true,
            lastCommand = command,
            lastResponse = null,
            errorMessage = null
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = request()
                _uiState.value = PhoneNetUiState(
                    connectionStatus = ConnectionStatus.CONNECTED,
                    lastCommand = command,
                    lastResponse = response
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    connectionStatus = ConnectionStatus.ERROR,
                    isLoading = false,
                    errorMessage = exception.toUserMessage()
                )
            }
        }
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is SocketTimeoutException -> message ?: "Request timed out"
        is ConnectException -> message ?: "Could not connect to PhoneNet server"
        is IOException -> message ?: "Communication with PhoneNet server failed"
        else -> message ?: "Unexpected PhoneNet error"
    }
}