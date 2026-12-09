package com.example.phonenet_mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.phonenet_mobile.data.network.PhoneNetTcpClient
import com.example.phonenet_mobile.presentation.ConnectionStatus
import com.example.phonenet_mobile.presentation.InternetConnectionStatus
import com.example.phonenet_mobile.presentation.PhoneNetUiState
import com.example.phonenet_mobile.presentation.VpnConnectionStatus
import com.example.phonenet_mobile.ui.theme.PhoneNet_MobileTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: PhoneNetUiState,
    onPingClick: () -> Unit,
    onHelloClick: () -> Unit,
    onHttpClick: () -> Unit,
    onHttpsClick: () -> Unit,
    onVpnStartClick: () -> Unit,
    onVpnStopClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text("PhoneNet") }) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StatusCard(uiState.connectionStatus)
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("Server", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("${PhoneNetTcpClient.DEFAULT_HOST}:${PhoneNetTcpClient.DEFAULT_PORT}")
                    Text("ADB reverse port forwarding", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Connection tests", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = onPingClick, enabled = !uiState.isLoading, modifier = Modifier.weight(1f)) { Text("PING") }
                        OutlinedButton(onClick = onHelloClick, enabled = !uiState.isLoading, modifier = Modifier.weight(1f)) { Text("HELLO") }
                    }
                    if (uiState.isLoading) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Communicating with server…", Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
            InternetConnectionCard(
                uiState = uiState,
                onHttpClick = onHttpClick,
                onHttpsClick = onHttpsClick,
                onClearClick = onClearClick
            )
            VpnConnectionCard(
                uiState = uiState,
                onStartClick = onVpnStartClick,
                onStopClick = onVpnStopClick
            )
            uiState.errorMessage?.let { message ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            uiState.lastResponse?.let { response ->
                Card {
                    Column(Modifier.padding(16.dp)) {
                        Text("Result", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        Text("${uiState.lastCommand}: $response", fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (uiState.lastResponse != null || uiState.errorMessage != null) {
                TextButton(onClick = onClearClick, enabled = !uiState.isLoading, modifier = Modifier.align(Alignment.End)) {
                    Text("Clear results")
                }
            }
        }
    }
}

@Composable
private fun InternetConnectionCard(
    uiState: PhoneNetUiState,
    onHttpClick: () -> Unit,
    onHttpsClick: () -> Unit,
    onClearClick: () -> Unit
) {
    val statusLabel = when (uiState.internetStatus) {
        InternetConnectionStatus.DISCONNECTED -> "Disconnected"
        InternetConnectionStatus.CONNECTING -> "Connecting…"
        InternetConnectionStatus.SOCKS5_CONNECTED -> "SOCKS5 Connected"
        InternetConnectionStatus.HTTP_SUCCESS -> "HTTP Test Successful"
        InternetConnectionStatus.HTTPS_SUCCESS -> "HTTPS Test Successful"
        InternetConnectionStatus.ERROR -> "Connection Failed"
    }
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("PhoneNet Internet Connection", style = MaterialTheme.typography.titleMedium)
            Text("SOCKS5: 127.0.0.1:27184", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(statusLabel)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onHttpClick, enabled = !uiState.internetIsLoading, modifier = Modifier.weight(1f)) { Text("HTTP") }
                OutlinedButton(onClick = onHttpsClick, enabled = !uiState.internetIsLoading, modifier = Modifier.weight(1f)) { Text("HTTPS") }
            }
            if (uiState.internetIsLoading) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Testing through SOCKS5…", Modifier.padding(start = 10.dp))
                }
            }
            uiState.httpResult?.let { Text("HTTP response: $it") }
            uiState.httpsResult?.let { Text("HTTPS response: $it") }
            uiState.internetErrorMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
            if (uiState.httpResult != null || uiState.httpsResult != null || uiState.internetErrorMessage != null) {
                TextButton(onClick = onClearClick, enabled = !uiState.internetIsLoading, modifier = Modifier.align(Alignment.End)) {
                    Text("Clear results")
                }
            }
        }
    }
}

@Composable
private fun VpnConnectionCard(
    uiState: PhoneNetUiState,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit
) {
    val statusLabel = when (uiState.vpnStatus) {
        VpnConnectionStatus.STOPPED -> "STOPPED"
        VpnConnectionStatus.STARTING -> "STARTING"
        VpnConnectionStatus.VPN_INTERFACE_READY -> "VPN_INTERFACE_READY"
        VpnConnectionStatus.CONNECTING_TO_PROXY -> "CONNECTING_TO_PROXY"
        VpnConnectionStatus.TUNNEL_CONNECTED -> "TUNNEL_CONNECTED"
        VpnConnectionStatus.ERROR -> "ERROR"
    }
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("PhoneNet VPN Connection", style = MaterialTheme.typography.titleMedium)
            Text("VPN interface test only; internet forwarding is not enabled.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Status: $statusLabel")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onStartClick,
                    enabled = uiState.vpnStatus == VpnConnectionStatus.STOPPED || uiState.vpnStatus == VpnConnectionStatus.ERROR,
                    modifier = Modifier.weight(1f)
                ) { Text("Start VPN") }
                OutlinedButton(
                    onClick = onStopClick,
                    enabled = uiState.vpnStatus == VpnConnectionStatus.STARTING ||
                        uiState.vpnStatus == VpnConnectionStatus.VPN_INTERFACE_READY ||
                        uiState.vpnStatus == VpnConnectionStatus.CONNECTING_TO_PROXY ||
                        uiState.vpnStatus == VpnConnectionStatus.TUNNEL_CONNECTED,
                    modifier = Modifier.weight(1f)
                ) { Text("Stop VPN") }
            }
            if (uiState.vpnStatus == VpnConnectionStatus.STARTING) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Establishing test interface…", Modifier.padding(start = 10.dp))
                }
            }
            uiState.vpnErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (uiState.vpnStatus == VpnConnectionStatus.TUNNEL_CONNECTED) {
                Text("TX: ${uiState.vpnTxPackets} packets / ${uiState.vpnTxBytes} bytes")
                Text("RX: ${uiState.vpnRxPackets} packets / ${uiState.vpnRxBytes} bytes")
            }
        }
    }
}

@Composable
private fun StatusCard(status: ConnectionStatus) {
    val (label, color) = when (status) {
        ConnectionStatus.DISCONNECTED -> "Not connected" to MaterialTheme.colorScheme.outline
        ConnectionStatus.CONNECTING -> "Connecting…" to MaterialTheme.colorScheme.primary
        ConnectionStatus.CONNECTED -> "Connected" to Color(0xFF2E7D32)
        ConnectionStatus.ERROR -> "Connection error" to MaterialTheme.colorScheme.error
    }
    Card {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(12.dp).background(color, CircleShape)
                    .semantics { contentDescription = "Connection status indicator" }
            )
            Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    PhoneNet_MobileTheme {
        HomeScreen(
            uiState = PhoneNetUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                lastCommand = "PING",
                lastResponse = "PONG"
            ),
            onPingClick = {},
            onHelloClick = {},
            onHttpClick = {},
            onHttpsClick = {},
            onVpnStartClick = {},
            onVpnStopClick = {},
            onClearClick = {}
        )
    }
}
