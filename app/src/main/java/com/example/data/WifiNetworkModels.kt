package com.example.data

import androidx.compose.runtime.Immutable

enum class WifiSecurityType(val label: String, val requiresPassword: Boolean) {
    OPEN("OPEN", false),
    WEP("WEP", true),
    WPA2("WPA2", true),
    WPA3("WPA3", true),
}

enum class WifiConnectionStatus {
    IDLE,
    CONNECTING,
    CONNECTED,
    FAILED,
}

@Immutable
data class WifiNetworkItem(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val signalLevel: Int, // 0..4
    val frequencyMhz: Int,
    val security: WifiSecurityType,
    val isLikelyDroneAp: Boolean,
) {
    val bandLabel: String
        get() = when {
            frequencyMhz >= 5925 -> "6G"
            frequencyMhz >= 4900 -> "5G"
            else -> "2.4G"
        }
}

@Immutable
data class WifiUiState(
    val isDialogOpen: Boolean = false,
    val hasPermissions: Boolean = false,
    val isWifiEnabled: Boolean = true,
    val isLocationEnabled: Boolean = true,
    val isScanning: Boolean = false,
    val networks: List<WifiNetworkItem> = emptyList(),
    val selectedSsid: String = "",
    val selectedSecurity: WifiSecurityType = WifiSecurityType.WPA2,
    val passwordInput: String = "",
    val wsPortInput: String = "81",
    val autoConnectWebSocket: Boolean = true,
    val status: WifiConnectionStatus = WifiConnectionStatus.IDLE,
    val connectedSsid: String? = null,
    val detectedGatewayIp: String? = null,
    val errorMessage: String? = null,
)
