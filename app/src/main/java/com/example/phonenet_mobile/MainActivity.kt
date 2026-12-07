package com.example.phonenet_mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.collectAsState
import com.example.phonenet_mobile.presentation.PhoneNetViewModel
import com.example.phonenet_mobile.ui.theme.PhoneNet_MobileTheme

class MainActivity : ComponentActivity() {
    private val phoneNetViewModel: PhoneNetViewModel by lazy {
        ViewModelProvider(this)[PhoneNetViewModel::class.java]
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
                    onClearClick = phoneNetViewModel::clearResults
                )
            }
        }
    }
}