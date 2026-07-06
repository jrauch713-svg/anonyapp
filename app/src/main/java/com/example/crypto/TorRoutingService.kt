package com.example.crypto

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

class TorRoutingService : Service() {

    private val binder = TorBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var statusReceiver: BroadcastReceiver? = null
    private var monitoringJob: Job? = null

    data class TorServiceState(
        val isOrbotInstalled: Boolean = false,
        val connectionState: String = "DISCONNECTED", // "DISCONNECTED", "CONNECTING", "CONNECTED"
        val orbotStatus: String = "OFF", // "OFF", "STARTING", "ON", "STOPPING"
        val socksPort: Int = 9050,
        val httpPort: Int = 8118,
        val isSocksPortOpen: Boolean = false,
        val isHttpPortOpen: Boolean = false,
        val lastMessage: String = "Service initialized",
        val currentTorIp: String? = null,
        val isCheckingIp: Boolean = false
    )

    inner class TorBinder : Binder() {
        fun getService(): TorRoutingService = this@TorRoutingService
    }

    override fun onBind(intent: Intent?): IBinder {
        Log.d(TAG, "onBind called")
        return binder
    }

    companion object {
        private const val TAG = "TorRoutingService"

        // Actions
        const val ACTION_START_ROUTING = "com.example.crypto.action.START_ROUTING"
        const val ACTION_STOP_ROUTING = "com.example.crypto.action.STOP_ROUTING"
        const val ACTION_REFRESH_STATUS = "com.example.crypto.action.REFRESH_STATUS"

        // Global state flow that Compose UI can collect
        private val _serviceState = MutableStateFlow(TorServiceState())
        val serviceState = _serviceState.asStateFlow()

        // Orbot broadcast action and extras
        const val ORBOT_STATUS_ACTION = "org.torproject.android.intent.action.STATUS"
        const val EXTRA_STATUS = "org.torproject.android.intent.extra.STATUS"
        const val EXTRA_SOCKS_PORT = "org.torproject.android.intent.extra.SOCKS_PORT"
        const val EXTRA_HTTP_PORT = "org.torproject.android.intent.extra.HTTP_PORT"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate: Starting TorRoutingService")
        checkOrbotInstallation()
        registerOrbotReceiver()
        startPortMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand action: ${intent?.action}")
        when (intent?.action) {
            ACTION_START_ROUTING -> {
                bootOrbot()
            }
            ACTION_STOP_ROUTING -> {
                shutdownRouting()
            }
            ACTION_REFRESH_STATUS -> {
                refreshRoutingStatus()
            }
        }
        return START_STICKY
    }

    private fun checkOrbotInstallation() {
        val pm = packageManager
        var isInstalled = false
        try {
            pm.getPackageInfo(TorHelper.ORBOT_PACKAGE, PackageManager.GET_ACTIVITIES)
            isInstalled = true
        } catch (e: PackageManager.NameNotFoundException) {
            isInstalled = false
        }
        _serviceState.value = _serviceState.value.copy(
            isOrbotInstalled = isInstalled,
            lastMessage = if (isInstalled) "Orbot detected on device." else "Orbot is not installed."
        )
    }

    private fun registerOrbotReceiver() {
        if (statusReceiver != null) return

        statusReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent == null || intent.action != ORBOT_STATUS_ACTION) return

                val status = intent.getStringExtra(EXTRA_STATUS) ?: "OFF"
                val socks = intent.getIntExtra(EXTRA_SOCKS_PORT, 9050)
                val http = intent.getIntExtra(EXTRA_HTTP_PORT, 8118)

                Log.d(TAG, "Orbot Broadcast - Status: $status, SOCKS: $socks, HTTP: $http")

                val connState = when (status) {
                    "ON" -> "CONNECTED"
                    "STARTING" -> "CONNECTING"
                    "OFF" -> "DISCONNECTED"
                    else -> "DISCONNECTED"
                }

                _serviceState.value = _serviceState.value.copy(
                    orbotStatus = status,
                    socksPort = socks,
                    httpPort = http,
                    connectionState = connState,
                    lastMessage = "Status broadcast received from Orbot: $status"
                )

                if (status == "ON") {
                    verifyTorConnection()
                }
            }
        }

        val filter = IntentFilter(ORBOT_STATUS_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statusReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(statusReceiver, filter)
        }
    }

    private fun startPortMonitoring() {
        monitoringJob?.cancel()
        monitoringJob = serviceScope.launch {
            while (isActive) {
                val state = _serviceState.value
                val socksOpen = TorHelper.isPortOpen("127.0.0.1", state.socksPort)
                val httpOpen = TorHelper.isPortOpen("127.0.0.1", state.httpPort)

                // If ports are open, but broadcast didn't tell us, we can self-heal and assume CONNECTED/CONNECTING
                var connState = state.connectionState
                var orbStatus = state.orbotStatus

                if (socksOpen || httpOpen) {
                    if (connState == "DISCONNECTED") {
                        connState = "CONNECTED"
                        orbStatus = "ON"
                        verifyTorConnection()
                    }
                } else {
                    if (connState == "CONNECTED") {
                        connState = "DISCONNECTED"
                        orbStatus = "OFF"
                    }
                }

                _serviceState.value = _serviceState.value.copy(
                    isSocksPortOpen = socksOpen,
                    isHttpPortOpen = httpOpen,
                    connectionState = connState,
                    orbotStatus = orbStatus
                )

                delay(5000) // check ports every 5 seconds
            }
        }
    }

    private fun bootOrbot() {
        checkOrbotInstallation()
        val state = _serviceState.value
        if (!state.isOrbotInstalled) {
            _serviceState.value = state.copy(
                connectionState = "DISCONNECTED",
                lastMessage = "Cannot boot: Orbot is not installed."
            )
            return
        }

        _serviceState.value = _serviceState.value.copy(
            connectionState = "CONNECTING",
            orbotStatus = "STARTING",
            lastMessage = "Sending boot broadcast/intent to Orbot..."
        )

        try {
            val startIntent = TorHelper.getOrbotStartIntent()
            sendBroadcast(startIntent)
        } catch (e: Exception) {
            // Fallback: Try launch activity
            try {
                val launchIntent = packageManager.getLaunchIntentForPackage(TorHelper.ORBOT_PACKAGE)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launchIntent)
                    _serviceState.value = _serviceState.value.copy(
                        lastMessage = "Launched Orbot UI directly as fallback."
                    )
                } else {
                    _serviceState.value = _serviceState.value.copy(
                        connectionState = "DISCONNECTED",
                        lastMessage = "Failed to launch Orbot: Launcher intent is null."
                    )
                }
            } catch (ex: Exception) {
                _serviceState.value = _serviceState.value.copy(
                    connectionState = "DISCONNECTED",
                    lastMessage = "Failed to boot: ${ex.message}"
                )
            }
        }
    }

    private fun shutdownRouting() {
        _serviceState.value = _serviceState.value.copy(
            connectionState = "DISCONNECTED",
            orbotStatus = "STOPPING",
            currentTorIp = null,
            lastMessage = "Sending shutdown broadcast to Orbot..."
        )

        try {
            val stopIntent = Intent("org.torproject.android.intent.action.STOP").apply {
                setPackage(TorHelper.ORBOT_PACKAGE)
            }
            sendBroadcast(stopIntent)
            _serviceState.value = _serviceState.value.copy(
                orbotStatus = "OFF",
                lastMessage = "Shutdown signal dispatched to Orbot."
            )
        } catch (e: Exception) {
            _serviceState.value = _serviceState.value.copy(
                orbotStatus = "OFF",
                lastMessage = "Orbot shutdown failed or was unhandled: ${e.message}"
            )
        }
    }

    private fun refreshRoutingStatus() {
        checkOrbotInstallation()
        serviceScope.launch {
            val state = _serviceState.value
            val socksOpen = TorHelper.isPortOpen("127.0.0.1", state.socksPort)
            val httpOpen = TorHelper.isPortOpen("127.0.0.1", state.httpPort)

            _serviceState.value = _serviceState.value.copy(
                isSocksPortOpen = socksOpen,
                isHttpPortOpen = httpOpen,
                lastMessage = "Routing status refreshed. Ports SOCKS: $socksOpen, HTTP: $httpOpen."
            )

            if (socksOpen || httpOpen) {
                verifyTorConnection()
            }
        }
    }

    private fun verifyTorConnection() {
        if (_serviceState.value.isCheckingIp) return

        _serviceState.value = _serviceState.value.copy(
            isCheckingIp = true,
            lastMessage = "Verifying outbound IP via Tor network..."
        )

        serviceScope.launch {
            val state = _serviceState.value
            // Try SOCKS first, then HTTP
            val (proxyType, port) = if (state.isSocksPortOpen) {
                Pair("SOCKS", state.socksPort)
            } else {
                Pair("HTTP", state.httpPort)
            }

            val response = TorHelper.fetchUrlViaTor(
                urlStr = "https://check.torproject.org/api/ip",
                proxyType = proxyType,
                proxyPort = port
            )

            if (response.success && response.isTorConfirmed) {
                // Parse IP from Tor response body if it matches: {"IsTor":true,"IP":"..."}
                var extractedIp = "Unknown Tor IP"
                try {
                    val ipRegex = """"IP":"([^"]+)"""".toRegex()
                    val match = ipRegex.find(response.body)
                    if (match != null) {
                        extractedIp = match.groupValues[1]
                    }
                } catch (ignored: Exception) {}

                _serviceState.value = _serviceState.value.copy(
                    connectionState = "CONNECTED",
                    orbotStatus = "ON",
                    currentTorIp = extractedIp,
                    isCheckingIp = false,
                    lastMessage = "Secure Tor circuit active. Confirmed IP: $extractedIp"
                )
            } else {
                _serviceState.value = _serviceState.value.copy(
                    isCheckingIp = false,
                    currentTorIp = null,
                    lastMessage = "Tor routing active, but outbound confirmation IP check failed."
                )
            }
        }
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy: Cleaning up TorRoutingService")
        monitoringJob?.cancel()
        statusReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (ignored: Exception) {}
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
