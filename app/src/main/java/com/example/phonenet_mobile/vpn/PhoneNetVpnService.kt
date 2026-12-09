package com.example.phonenet_mobile.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.phonenet_mobile.MainActivity
import hev.htproxy.TProxyService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import java.io.File
import java.io.IOException

class PhoneNetVpnService : VpnService() {
    private var tunInterface: ParcelFileDescriptor? = null
    private var hevConfigFile: File? = null
    private var startupJob: Job? = null
    private var monitorJob: Job? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopVpn()
            ACTION_START, null -> startVpn()
        }
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        startupJob?.cancel()
        monitorJob?.cancel()
        stopEngineAndRelease()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startVpn() {
        if (tunInterface != null || startupJob?.isActive == true) return
        try {
            createNotificationChannel()
            startForegroundCompat()
        } catch (error: Throwable) {
            broadcastState(STATE_ERROR, error.message ?: "Could not start VPN foreground service")
            stopSelf()
            return
        }
        broadcastState(STATE_STARTING)
        startupJob = serviceScope.launch {
            try {
                VpnPreflight.canReachProxy().getOrElse {
                    throw IOException("SOCKS5 proxy unavailable at ${VpnTestConfiguration.PROXY_HOST}:${VpnTestConfiguration.PROXY_PORT}", it)
                }
                broadcastState(STATE_CONNECTING_TO_PROXY)
                val configFile = HevConfiguration.writeTo(File(filesDir, CONFIG_FILE_NAME))
                val tun = Builder()
                    .setSession("PhoneNet HEV tunnel")
                    .setMtu(VpnTestConfiguration.MTU)
                    .setBlocking(false)
                    .addAddress(VpnTestConfiguration.ADDRESS, VpnTestConfiguration.PREFIX_LENGTH)
                    .addRoute(VpnTestConfiguration.ACTIVE_ROUTE, VpnTestConfiguration.ACTIVE_ROUTE_PREFIX_LENGTH)
                    .addDisallowedApplication(packageName)
                    .establish() ?: throw IOException("Android did not establish VPN interface")
                tunInterface = tun
                hevConfigFile = configFile
                broadcastState(STATE_VPN_INTERFACE_READY)
                if (!TProxyService.TProxyStartService(configFile.absolutePath, tun.fd)) {
                    throw IOException("HEV tunnel failed to start")
                }
                delay(200)
                if (!TProxyService.TProxyIsRunning()) throw IOException("HEV tunnel stopped during startup")
                broadcastTunnelState()
                monitorHev()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                stopEngineAndRelease()
                broadcastState(STATE_ERROR, error.message ?: "HEV tunnel failed")
                stopSelf()
            } finally {
                startupJob = null
            }
        }
    }

    private suspend fun monitorHev() {
        monitorJob = serviceScope.launch {
            while (TProxyService.TProxyIsRunning()) {
                broadcastTunnelState()
                delay(STATS_INTERVAL_MS)
            }
            if (tunInterface != null) {
                stopEngineAndRelease()
                broadcastState(STATE_ERROR, "HEV tunnel stopped unexpectedly")
                stopSelf()
            }
        }
    }

    private fun stopVpn() {
        startupJob?.cancel()
        monitorJob?.cancel()
        stopEngineAndRelease()
        broadcastState(STATE_STOPPED)
        stopSelf()
    }

    private fun stopEngineAndRelease() {
        runCatching { if (TProxyService.TProxyIsRunning()) TProxyService.TProxyStopService() }
        runCatching { tunInterface?.close() }
        tunInterface = null
        runCatching { hevConfigFile?.delete() }
        hevConfigFile = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun broadcastTunnelState() {
        val stats = runCatching { TProxyService.TProxyGetStats() }.getOrNull()
        sendBroadcast(
            Intent(ACTION_STATE).setPackage(packageName)
                .putExtra(EXTRA_STATE, STATE_TUNNEL_CONNECTED)
                .putExtra(EXTRA_TX_PACKETS, stats?.getOrNull(0) ?: 0L)
                .putExtra(EXTRA_TX_BYTES, stats?.getOrNull(1) ?: 0L)
                .putExtra(EXTRA_RX_PACKETS, stats?.getOrNull(2) ?: 0L)
                .putExtra(EXTRA_RX_BYTES, stats?.getOrNull(3) ?: 0L)
        )
    }

    private fun broadcastState(state: String, error: String? = null) {
        sendBroadcast(
            Intent(ACTION_STATE)
                .setPackage(packageName)
                .putExtra(EXTRA_STATE, state)
                .putExtra(EXTRA_ERROR, error)
        )
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_warning)
        .setContentTitle("PhoneNet VPN")
        .setContentText("HEV tunnel active; UDP forwarding is not supported")
        .setOngoing(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .build()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "PhoneNet VPN",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)

    companion object {
        const val ACTION_START = "com.example.phonenet_mobile.vpn.START"
        const val ACTION_STOP = "com.example.phonenet_mobile.vpn.STOP"
        const val ACTION_STATE = "com.example.phonenet_mobile.vpn.STATE"
        const val EXTRA_STATE = "state"
        const val EXTRA_ERROR = "error"
        const val STATE_STARTING = "starting"
        const val STATE_VPN_INTERFACE_READY = "vpn_interface_ready"
        const val STATE_CONNECTING_TO_PROXY = "connecting_to_proxy"
        const val STATE_TUNNEL_CONNECTED = "tunnel_connected"
        const val STATE_STOPPED = "stopped"
        const val STATE_ERROR = "error"
        const val EXTRA_TX_PACKETS = "tx_packets"
        const val EXTRA_TX_BYTES = "tx_bytes"
        const val EXTRA_RX_PACKETS = "rx_packets"
        const val EXTRA_RX_BYTES = "rx_bytes"
        const val CONFIG_FILE_NAME = "hev-socks5-tunnel.yaml"
        const val STATS_INTERVAL_MS = 1_000L
        const val NOTIFICATION_CHANNEL_ID = "phonenet_vpn"
        const val NOTIFICATION_ID = 9001
    }
}