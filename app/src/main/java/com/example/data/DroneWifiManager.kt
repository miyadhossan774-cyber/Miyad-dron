package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.net.Inet4Address
import java.util.Locale

/**
 * Real Android Wi-Fi scanner and connector for ESP32 drone access points.
 * - Uses WifiManager scan broadcasts for live nearby networks.
 * - Uses WifiNetworkSpecifier + ConnectivityManager.bindProcessToNetwork() on API 29+
 *   so WebSocket traffic (ws://192.168.4.1:81) routes directly over a no-internet drone AP.
 */
class DroneWifiManager(
    context: Context,
    private val onScanResultsUpdated: (List<WifiNetworkItem>) -> Unit,
    private val onScanStateChanged: (Boolean) -> Unit,
    private val onConnectionStateChanged: (
        status: WifiConnectionStatus,
        ssid: String?,
        gatewayIp: String?,
        error: String?,
    ) -> Unit,
) {
    private val appContext = context.applicationContext
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeCallback: ConnectivityManager.NetworkCallback? = null
    private var receiverRegistered = false
    private var currentTargetSsid: String? = null
    private var isConnecting = false

    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                onScanStateChanged(false)
                emitLatestScanResults()
            }
        }
    }

    fun hasScanPermissions(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val nearbyGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.NEARBY_WIFI_DEVICES,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return fineGranted && nearbyGranted
    }

    fun isWifiEnabled(): Boolean = wifiManager?.isWifiEnabled == true

    fun isLocationEnabled(): Boolean {
        val lm = locationManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    fun registerReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(scanReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(scanReceiver, filter)
        }
        receiverRegistered = true
    }

    fun unregisterReceiver() {
        if (!receiverRegistered) return
        try {
            appContext.unregisterReceiver(scanReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was already unregistered.
        }
        receiverRegistered = false
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!hasScanPermissions() || wifiManager == null || !isWifiEnabled()) {
            onScanStateChanged(false)
            return
        }
        registerReceiver()
        onScanStateChanged(true)

        // Emit cached results immediately so list feels responsive while fresh scan finishes.
        emitLatestScanResults()

        @Suppress("DEPRECATION")
        val started = try {
            wifiManager.startScan()
        } catch (_: SecurityException) {
            false
        }
        if (!started) {
            // Android throttles repeated scans; fall back to most recent system results gracefully.
            mainHandler.postDelayed({
                onScanStateChanged(false)
                emitLatestScanResults()
            }, 350L)
        }
    }

    @SuppressLint("MissingPermission")
    fun emitLatestScanResults() {
        if (!hasScanPermissions() || wifiManager == null) {
            onScanResultsUpdated(emptyList())
            return
        }
        val rawResults = try {
            wifiManager.scanResults.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
        onScanResultsUpdated(mapAndSortResults(rawResults))
    }

    fun connectToWifi(
        ssid: String,
        password: String,
        security: WifiSecurityType,
    ) {
        val cleanSsid = ssid.trim()
        if (cleanSsid.isEmpty()) {
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                "Please select or enter a Wi-Fi SSID.",
            )
            return
        }
        if (security.requiresPassword && password.length < 8 && security != WifiSecurityType.WEP) {
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                "WPA password must be at least 8 characters.",
            )
            return
        }
        if (!isWifiEnabled()) {
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                "Wi-Fi is turned off. Enable Wi-Fi on your phone first.",
            )
            return
        }

        // Release any previous network request before opening a new one.
        disconnectDroneWifi(notifyIdle = false)
        currentTargetSsid = cleanSsid
        isConnecting = true
        onConnectionStateChanged(WifiConnectionStatus.CONNECTING, cleanSsid, null, null)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            connectApi29Plus(cleanSsid, password, security)
        } else {
            connectLegacy(cleanSsid, password, security)
        }
    }

    private fun connectApi29Plus(
        ssid: String,
        password: String,
        security: WifiSecurityType,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val cm = connectivityManager ?: run {
            isConnecting = false
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                "ConnectivityManager unavailable on this device.",
            )
            return
        }

        val specifierBuilder = WifiNetworkSpecifier.Builder().setSsid(ssid)
        when (security) {
            WifiSecurityType.OPEN -> Unit
            WifiSecurityType.WPA3 -> {
                if (password.isNotEmpty()) {
                    specifierBuilder.setWpa3Passphrase(password)
                }
            }
            WifiSecurityType.WPA2, WifiSecurityType.WEP -> {
                if (password.isNotEmpty()) {
                    specifierBuilder.setWpa2Passphrase(password)
                }
            }
        }

        val request = try {
            NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .setNetworkSpecifier(specifierBuilder.build())
                .build()
        } catch (e: IllegalArgumentException) {
            isConnecting = false
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                e.message ?: "Invalid Wi-Fi credentials format.",
            )
            return
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (activeCallback !== this) return
                isConnecting = false
                // Bind app traffic to the drone AP so ws://192.168.4.1:81 works with no internet.
                cm.bindProcessToNetwork(network)
                val gateway = extractGatewayIp(cm.getLinkProperties(network)) ?: readDhcpGateway()
                mainHandler.post {
                    onConnectionStateChanged(
                        WifiConnectionStatus.CONNECTED,
                        ssid,
                        gateway,
                        null,
                    )
                }
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                if (activeCallback !== this) return
                val gateway = extractGatewayIp(linkProperties)
                if (gateway != null) {
                    mainHandler.post {
                        onConnectionStateChanged(
                            WifiConnectionStatus.CONNECTED,
                            ssid,
                            gateway,
                            null,
                        )
                    }
                }
            }

            override fun onUnavailable() {
                if (activeCallback !== this) return
                isConnecting = false
                activeCallback = null
                mainHandler.post {
                    onConnectionStateChanged(
                        WifiConnectionStatus.FAILED,
                        null,
                        null,
                        "Could not join \"$ssid\". Check password or approval dialog.",
                    )
                }
            }

            override fun onLost(network: Network) {
                if (activeCallback !== this) return
                isConnecting = false
                activeCallback = null
                cm.bindProcessToNetwork(null)
                mainHandler.post {
                    onConnectionStateChanged(
                        WifiConnectionStatus.IDLE,
                        null,
                        null,
                        "Disconnected from \"$ssid\".",
                    )
                }
            }
        }

        activeCallback = callback
        try {
            cm.requestNetwork(request, callback, mainHandler, CONNECT_TIMEOUT_MS)
        } catch (e: SecurityException) {
            isConnecting = false
            activeCallback = null
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                "Permission denied while requesting Wi-Fi connection.",
            )
        } catch (e: IllegalArgumentException) {
            isConnecting = false
            activeCallback = null
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                e.message ?: "Unable to request Wi-Fi network.",
            )
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun connectLegacy(
        ssid: String,
        password: String,
        security: WifiSecurityType,
    ) {
        val wm = wifiManager ?: run {
            isConnecting = false
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                "WifiManager unavailable on this device.",
            )
            return
        }

        val config = WifiConfiguration().apply {
            SSID = "\"$ssid\""
            when (security) {
                WifiSecurityType.OPEN -> {
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                }
                WifiSecurityType.WEP -> {
                    wepKeys[0] = "\"$password\""
                    wepTxKeyIndex = 0
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                }
                WifiSecurityType.WPA2, WifiSecurityType.WPA3 -> {
                    preSharedKey = "\"$password\""
                }
            }
        }

        val netId = wm.addNetwork(config)
        if (netId == -1) {
            isConnecting = false
            onConnectionStateChanged(
                WifiConnectionStatus.FAILED,
                null,
                null,
                "Failed to save Wi-Fi profile for \"$ssid\".",
            )
            return
        }

        wm.disconnect()
        val enabled = wm.enableNetwork(netId, true)
        wm.reconnect()

        mainHandler.postDelayed({
            isConnecting = false
            if (enabled) {
                val gateway = readDhcpGateway()
                onConnectionStateChanged(WifiConnectionStatus.CONNECTED, ssid, gateway, null)
            } else {
                onConnectionStateChanged(
                    WifiConnectionStatus.FAILED,
                    null,
                    null,
                    "Could not enable \"$ssid\".",
                )
            }
        }, 2500L)
    }

    fun disconnectDroneWifi(notifyIdle: Boolean = true) {
        isConnecting = false
        val cm = connectivityManager
        val cb = activeCallback
        activeCallback = null
        if (cb != null && cm != null) {
            try {
                cm.unregisterNetworkCallback(cb)
            } catch (_: IllegalArgumentException) {
                // Already unregistered.
            }
        }
        cm?.bindProcessToNetwork(null)
        currentTargetSsid = null
        if (notifyIdle) {
            onConnectionStateChanged(WifiConnectionStatus.IDLE, null, null, null)
        }
    }

    fun cleanup() {
        unregisterReceiver()
        disconnectDroneWifi(notifyIdle = false)
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun extractGatewayIp(linkProperties: LinkProperties?): String? {
        val routes = linkProperties?.routes.orEmpty()
        for (route in routes) {
            val gw = route.gateway
            if (route.isDefaultRoute && gw is Inet4Address && !gw.isAnyLocalAddress) {
                return gw.hostAddress
            }
        }
        // Fallback: check DHCP server or any IPv4 non-zero gateway route.
        for (route in routes) {
            val gw = route.gateway
            if (gw is Inet4Address && !gw.isAnyLocalAddress) {
                return gw.hostAddress
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun readDhcpGateway(): String? {
        val gwInt = wifiManager?.dhcpInfo?.gateway ?: return null
        if (gwInt == 0) return null
        return String.format(
            Locale.US,
            "%d.%d.%d.%d",
            gwInt and 0xff,
            gwInt shr 8 and 0xff,
            gwInt shr 16 and 0xff,
            gwInt shr 24 and 0xff,
        )
    }

    private fun mapAndSortResults(results: List<ScanResult>): List<WifiNetworkItem> {
        val bySsid = linkedMapOf<String, WifiNetworkItem>()
        for (result in results) {
            val rawSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.wifiSsid?.toString()?.removeSurrounding("\"").orEmpty()
            } else {
                @Suppress("DEPRECATION")
                result.SSID.orEmpty()
            }
            val ssid = rawSsid.trim()
            if (ssid.isEmpty()) continue

            val level = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                wifiManager?.calculateSignalLevel(result.level) ?: calculateFallbackLevel(result.level)
            } else {
                calculateFallbackLevel(result.level)
            }.coerceIn(0, 4)

            val caps = result.capabilities.orEmpty().uppercase(Locale.US)
            val security = when {
                "SAE" in caps || "WPA3" in caps -> WifiSecurityType.WPA3
                "WPA" in caps || "RSN" in caps || "PSK" in caps -> WifiSecurityType.WPA2
                "WEP" in caps -> WifiSecurityType.WEP
                else -> WifiSecurityType.OPEN
            }

            val item = WifiNetworkItem(
                ssid = ssid,
                bssid = result.BSSID.orEmpty(),
                rssiDbm = result.level,
                signalLevel = level,
                frequencyMhz = result.frequency,
                security = security,
                isLikelyDroneAp = isLikelyDroneSsid(ssid),
            )

            val existing = bySsid[ssid]
            if (existing == null || item.rssiDbm > existing.rssiDbm) {
                bySsid[ssid] = item
            }
        }

        return bySsid.values.sortedWith(
            compareByDescending<WifiNetworkItem> { it.isLikelyDroneAp }
                .thenByDescending { it.rssiDbm }
                .thenBy { it.ssid.lowercase(Locale.US) },
        )
    }

    private fun calculateFallbackLevel(rssiDbm: Int): Int = when {
        rssiDbm >= -55 -> 4
        rssiDbm >= -67 -> 3
        rssiDbm >= -75 -> 2
        rssiDbm >= -85 -> 1
        else -> 0
    }

    private fun isLikelyDroneSsid(ssid: String): Boolean {
        val lower = ssid.lowercase(Locale.US)
        return DRONE_KEYWORDS.any { it in lower }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 25_000
        private val DRONE_KEYWORDS = listOf(
            "esp", "drone", "quad", "uav", "fpv", "copter", "flight", "aerolink", "mini", "wifi-cam",
        )

        fun requiredScanPermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.NEARBY_WIFI_DEVICES,
                )
            } else {
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            }
    }
}
