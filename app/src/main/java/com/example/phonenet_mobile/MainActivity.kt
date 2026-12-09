package com.example.phonenet_mobile

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.collectAsState
import com.example.phonenet_mobile.presentation.PhoneNetViewModel
import com.example.phonenet_mobile.ui.theme.PhoneNet_MobileTheme
import com.example.phonenet_mobile.vpn.PhoneNetVpnService

class MainActivity : ComponentActivity() {
    private val phoneNetViewModel: PhoneNetViewModel by lazy {
        ViewModelProvider(this)[PhoneNetViewModel::class.java]
    }

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startVpnService()
        } else {
            phoneNetViewModel.onVpnStartCancelled()
        }
    }

    private val vpnStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            phoneNetViewModel.onVpnStateChanged(
                intent.getStringExtra(PhoneNetVpnService.EXTRA_STATE),
                intent.getStringExtra(PhoneNetVpnService.EXTRA_ERROR),
                intent.getLongExtra(PhoneNetVpnService.EXTRA_TX_PACKETS, 0),
                intent.getLongExtra(PhoneNetVpnService.EXTRA_TX_BYTES, 0),
                intent.getLongExtra(PhoneNetVpnService.EXTRA_RX_PACKETS, 0),
                intent.getLongExtra(PhoneNetVpnService.EXTRA_RX_BYTES, 0)
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhoneNet_MobileTheme {
                val uiState = phoneNetViewModel.uiState.collectAsState().value
                HomeScreen(
                    uiState = uiState,
                    onPingClick = phoneNetViewModel::sendPing,
                    onHelloClick = phoneNetViewModel::sendHello,
                    onHttpClick = phoneNetViewModel::testHttp,
                    onHttpsClick = phoneNetViewModel::testHttps,
                    onVpnStartClick = ::requestVpnStart,
                    onVpnStopClick = ::stopVpnService,
                    onClearClick = phoneNetViewModel::clearResults
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(PhoneNetVpnService.ACTION_STATE)
        ContextCompat.registerReceiver(
            this,
            vpnStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        unregisterReceiver(vpnStateReceiver)
        super.onStop()
    }

    private fun requestVpnStart() {
        phoneNetViewModel.requestVpnStart()
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            startVpnService()
        } else {
            vpnPermissionLauncher.launch(prepareIntent)
        }
    }

    private fun startVpnService() {
        val intent = Intent(this, PhoneNetVpnService::class.java).setAction(PhoneNetVpnService.ACTION_START)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopVpnService() {
        startService(Intent(this, PhoneNetVpnService::class.java).setAction(PhoneNetVpnService.ACTION_STOP))
    }
}