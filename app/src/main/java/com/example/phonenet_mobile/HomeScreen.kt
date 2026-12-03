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
import com.example.phonenet_mobile.presentation.PhoneNetUiState
import com.example.phonenet_mobile.ui.theme.PhoneNet_MobileTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: PhoneNetUiState,
    onPingClick: () -> Unit,
    onHelloClick: () -> Unit,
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
            onClearClick = {}
        )
    }
}
