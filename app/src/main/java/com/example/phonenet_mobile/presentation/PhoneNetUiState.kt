package com.example.phonenet_mobile.presentation

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class PhoneNetUiState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val isLoading: Boolean = false,
    val lastCommand: String? = null,
    val lastResponse: String? = null,
    val errorMessage: String? = null
)