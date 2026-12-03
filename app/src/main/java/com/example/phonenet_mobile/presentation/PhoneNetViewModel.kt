package com.example.phonenet_mobile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonenet_mobile.data.network.PhoneNetTcpClient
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
    private val tcpClient: PhoneNetTcpClient = PhoneNetTcpClient()
) : ViewModel() {
    private val _uiState = MutableStateFlow(PhoneNetUiState())
    val uiState: StateFlow<PhoneNetUiState> = _uiState.asStateFlow()

    fun sendPing() = sendCommand(command = "PING") { tcpClient.sendPing() }

    fun sendHello() = sendCommand(command = "HELLO") { tcpClient.sendHello() }

    fun clearResults() {
        if (!_uiState.value.isLoading) {
            _uiState.value = PhoneNetUiState()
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