package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConnectionStatus
import com.example.data.DroneWebSocketClient
import com.example.data.DroneWifiManager
import com.example.data.FailSafeReason
import com.example.data.FlightPacket
import com.example.data.FlightPreferencesRepository
import com.example.data.FlightUiState
import com.example.data.StatusNotice
import com.example.data.WifiConnectionStatus
import com.example.data.WifiNetworkItem
import com.example.data.WifiSecurityType
import com.example.data.WifiUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

class FlightViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = FlightPreferencesRepository(application)
    private val saved = prefsRepo.load()

    private val _uiState = MutableStateFlow(
        FlightUiState(
            endpointInput = saved.endpoint,
            pitchTrim = saved.pitchTrim,
            rollTrim = saved.rollTrim,
        )
    )
    val uiState: StateFlow<FlightUiState> = _uiState.asStateFlow()

    private val _wifiState = MutableStateFlow(
        WifiUiState(
            selectedSsid = saved.lastWifiSsid,
            wsPortInput = extractPort(saved.endpoint),
        )
    )
    val wifiState: StateFlow<WifiUiState> = _wifiState.asStateFlow()

    private val wifiManager = DroneWifiManager(
        context = application,
        onScanResultsUpdated = { networks ->
            _wifiState.update { it.copy(networks = networks) }
        },
        onScanStateChanged = { scanning ->
            _wifiState.update { it.copy(isScanning = scanning) }
        },
        onConnectionStateChanged = { status, ssid, gatewayIp, error ->
            handleWifiConnectionChange(status, ssid, gatewayIp, error)
        },
    )

    // Lock-free snapshot read by the 50Hz WebSocket IO coroutine loop.
    private val livePacketRef = AtomicReference(FlightPacket.SafeZero)
    private var noticeClearJob: Job? = null
    private var lastAutoConnectedSsid: String? = null

    private val wsClient = DroneWebSocketClient(
        packetProvider = { livePacketRef.get() },
        onStatusChanged = { status, error ->
            _uiState.update { state ->
                val newState = state.copy(
                    connectionStatus = status,
                    connectionError = error,
                )
                if (status == ConnectionStatus.CONNECTED) {
                    newState.copy(
                        statusNotice = StatusNotice("Connected to ${state.endpointInput.trim()}"),
                    )
                } else {
                    newState
                }
            }
            if (status == ConnectionStatus.CONNECTED) {
                scheduleNoticeDismiss()
            }
        },
        onLinkLost = { _ ->
            triggerFailSafe(FailSafeReason.DISCONNECTED)
        },
        onTelemetryStats = { hz, sent ->
            _uiState.update { it.copy(txRateHz = hz, packetsSent = sent) }
        },
        onInboundMessage = { message ->
            _uiState.update { it.copy(lastInboundMessage = message) }
        },
    )

    fun updateEndpointInput(value: String) {
        val sanitized = value.replace("\n", "").replace(" ", "")
        _uiState.update { it.copy(endpointInput = sanitized, connectionError = null) }
    }

    fun toggleConnection() {
        val state = _uiState.value
        when (state.connectionStatus) {
            ConnectionStatus.CONNECTED, ConnectionStatus.CONNECTING -> {
                disarmAndZero(clearReason = true)
                wsClient.disconnect()
            }
            ConnectionStatus.DISCONNECTED -> {
                val target = state.endpointInput.trim().ifEmpty { FlightUiState.DEFAULT_ENDPOINT }
                prefsRepo.saveEndpoint(target)
                _uiState.update { it.copy(endpointInput = target, connectionError = null, activeFailSafe = null) }
                wsClient.connect(target)
            }
        }
    }

    fun toggleArm() {
        val current = _uiState.value
        if (current.isArmed) {
            disarmAndZero(clearReason = false)
            wsClient.sendImmediateStop()
            showNotice("Motors disarmed — throttle reset to 0")
        } else {
            // Safety guard: require throttle at 0% before arming so props never jump suddenly.
            if (current.throttleValue > 15) {
                showNotice("Lower Throttle to 0% before arming", isWarning = true)
                return
            }
            updateStateAndPacket {
                it.copy(
                    isArmed = true,
                    throttleValue = 0,
                    activeFailSafe = null,
                    statusNotice = if (it.connectionStatus == ConnectionStatus.CONNECTED) {
                        StatusNotice("ARMED — ready for flight")
                    } else {
                        StatusNotice("ARMED locally (connect drone to fly)", isWarning = true)
                    },
                )
            }
            scheduleNoticeDismiss()
        }
    }

    fun setArmed(armed: Boolean) {
        if (armed != _uiState.value.isArmed) {
            toggleArm()
        }
    }

    fun triggerEmergencyStop() {
        triggerFailSafe(FailSafeReason.EMERGENCY_STOP)
    }

    fun triggerFailSafe(reason: FailSafeReason) {
        val now = System.currentTimeMillis()
        livePacketRef.set(FlightPacket.SafeZero)
        wsClient.sendImmediateStop()
        _uiState.update { state ->
            val wasHot = state.isArmed || state.throttleValue > 0 || state.yawValue != 0 ||
                state.pitchRawValue != 0 || state.rollRawValue != 0
            val shouldShowBanner = reason == FailSafeReason.EMERGENCY_STOP || wasHot ||
                (reason == FailSafeReason.DISCONNECTED && state.activeFailSafe != FailSafeReason.EMERGENCY_STOP)
            state.copy(
                isArmed = false,
                throttleValue = 0,
                yawValue = 0,
                pitchRawValue = 0,
                rollRawValue = 0,
                transmittedPacket = FlightPacket.SafeZero,
                activeFailSafe = if (shouldShowBanner) reason else state.activeFailSafe,
                eStopPulseToken = if (reason == FailSafeReason.EMERGENCY_STOP) now else state.eStopPulseToken,
                stickResetToken = now,
            )
        }
    }

    fun dismissFailSafeBanner() {
        _uiState.update { it.copy(activeFailSafe = null) }
    }

    fun calibrateGyro() {
        val current = _uiState.value
        val sent = current.connectionStatus == ConnectionStatus.CONNECTED && wsClient.sendCommand("CMD:CAL")
        _uiState.update { it.copy(calPulseToken = System.currentTimeMillis()) }
        if (sent) {
            showNotice("Sent CMD:CAL to ESP32")
        } else {
            showNotice("Connect to drone to send CMD:CAL", isWarning = true)
        }
    }

    /**
     * Updates Left Joystick:
     * - throttleNorm: 0f (bottom) .. 1f (top) — STICKY (caller never resets on release)
     * - yawNorm: -1f (left) .. +1f (right) — auto-centers to 0 on release
     */
    fun updateLeftStick(throttleNorm: Float, yawNorm: Float) {
        val throttleInt = (throttleNorm.coerceIn(0f, 1f) * FlightUiState.MAX_THROTTLE).roundToInt()
        val yawInt = (yawNorm.coerceIn(-1f, 1f) * 100f).roundToInt()
        updateStateAndPacket { state ->
            state.copy(throttleValue = throttleInt, yawValue = yawInt)
        }
    }

    /**
     * Updates Right Joystick:
     * - pitchNorm: -1f (back/down) .. +1f (forward/up)
     * - rollNorm: -1f (left) .. +1f (right)
     */
    fun updateRightStick(pitchNorm: Float, rollNorm: Float) {
        val pitchInt = (pitchNorm.coerceIn(-1f, 1f) * 100f).roundToInt()
        val rollInt = (rollNorm.coerceIn(-1f, 1f) * 100f).roundToInt()
        updateStateAndPacket { state ->
            state.copy(pitchRawValue = pitchInt, rollRawValue = rollInt)
        }
    }

    fun zeroThrottle() {
        updateStateAndPacket { state ->
            state.copy(throttleValue = 0, stickResetToken = System.currentTimeMillis())
        }
        if (_uiState.value.isArmed) {
            wsClient.sendImmediateStop()
        }
    }

    fun adjustPitchTrim(delta: Int) {
        updateStateAndPacket { state ->
            val next = (state.pitchTrim + delta).coerceIn(FlightUiState.MIN_TRIM, FlightUiState.MAX_TRIM)
            prefsRepo.saveTrims(next, state.rollTrim)
            state.copy(pitchTrim = next)
        }
    }

    fun adjustRollTrim(delta: Int) {
        updateStateAndPacket { state ->
            val next = (state.rollTrim + delta).coerceIn(FlightUiState.MIN_TRIM, FlightUiState.MAX_TRIM)
            prefsRepo.saveTrims(state.pitchTrim, next)
            state.copy(rollTrim = next)
        }
    }

    fun resetTrims() {
        prefsRepo.saveTrims(0, 0)
        updateStateAndPacket { state ->
            state.copy(pitchTrim = 0, rollTrim = 0)
        }
        showNotice("Pitch & Roll trims reset to 0")
    }

    fun setBypassPortraitOverlay(bypass: Boolean) {
        _uiState.update { it.copy(bypassPortraitOverlay = bypass) }
    }

    fun setLandscapeLocked(locked: Boolean) {
        _uiState.update { it.copy(isLandscapeLocked = locked) }
    }

    fun dismissNotice() {
        noticeClearJob?.cancel()
        _uiState.update { it.copy(statusNotice = null) }
    }

    private fun disarmAndZero(clearReason: Boolean) {
        livePacketRef.set(FlightPacket.SafeZero)
        _uiState.update { state ->
            state.copy(
                isArmed = false,
                throttleValue = 0,
                yawValue = 0,
                pitchRawValue = 0,
                rollRawValue = 0,
                transmittedPacket = FlightPacket.SafeZero,
                activeFailSafe = if (clearReason) null else state.activeFailSafe,
                stickResetToken = System.currentTimeMillis(),
            )
        }
    }

    private fun updateStateAndPacket(transform: (FlightUiState) -> FlightUiState) {
        _uiState.update { prev ->
            val updated = transform(prev)
            val packet = computePacket(updated)
            livePacketRef.set(packet)
            updated.copy(transmittedPacket = packet)
        }
    }

    private fun computePacket(state: FlightUiState): FlightPacket {
        val effectivePitch = (state.pitchRawValue + state.pitchTrim).coerceIn(-100, 100)
        val effectiveRoll = (state.rollRawValue + state.rollTrim).coerceIn(-100, 100)
        val txThrottle = if (state.isArmed) state.throttleValue.coerceIn(0, 1000) else 0
        val txArmed = if (state.isArmed) 1 else 0
        return FlightPacket(
            throttle = txThrottle,
            yaw = state.yawValue.coerceIn(-100, 100),
            pitch = effectivePitch,
            roll = effectiveRoll,
            armed = txArmed,
        )
    }

    private fun showNotice(message: String, isWarning: Boolean = false, isError: Boolean = false) {
        _uiState.update {
            it.copy(statusNotice = StatusNotice(message = message, isWarning = isWarning, isError = isError))
        }
        scheduleNoticeDismiss()
    }

    private fun scheduleNoticeDismiss() {
        noticeClearJob?.cancel()
        noticeClearJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(statusNotice = null) }
        }
    }

    fun openWifiDialog() {
        refreshWifiEnvironment(startScanIfReady = true)
        _wifiState.update { it.copy(isDialogOpen = true, errorMessage = null) }
    }

    fun closeWifiDialog() {
        _wifiState.update { it.copy(isDialogOpen = false) }
        wifiManager.unregisterReceiver()
    }

    fun onWifiPermissionsResult() {
        refreshWifiEnvironment(startScanIfReady = true)
    }

    fun onActivityResumed() {
        if (_wifiState.value.isDialogOpen) {
            refreshWifiEnvironment(startScanIfReady = true)
        }
    }

    fun refreshWifiEnvironment(startScanIfReady: Boolean) {
        val hasPerm = wifiManager.hasScanPermissions()
        val wifiOn = wifiManager.isWifiEnabled()
        val locOn = wifiManager.isLocationEnabled()
        _wifiState.update {
            it.copy(
                hasPermissions = hasPerm,
                isWifiEnabled = wifiOn,
                isLocationEnabled = locOn,
            )
        }
        if (startScanIfReady && hasPerm && wifiOn && locOn) {
            wifiManager.startScan()
        } else if (hasPerm && wifiOn) {
            wifiManager.emitLatestScanResults()
        }
    }

    fun triggerWifiScan() {
        refreshWifiEnvironment(startScanIfReady = true)
    }

    fun selectWifiNetwork(item: WifiNetworkItem) {
        _wifiState.update { prev ->
            val keepPassword = prev.selectedSsid == item.ssid
            prev.copy(
                selectedSsid = item.ssid,
                selectedSecurity = item.security,
                passwordInput = if (keepPassword && item.security.requiresPassword) prev.passwordInput else "",
                errorMessage = null,
            )
        }
    }

    fun updateManualSsid(ssid: String) {
        _wifiState.update { it.copy(selectedSsid = ssid.replace("\n", ""), errorMessage = null) }
    }

    fun updateWifiPassword(password: String) {
        _wifiState.update { it.copy(passwordInput = password, errorMessage = null) }
    }

    fun updateManualSecurity(security: WifiSecurityType) {
        _wifiState.update {
            it.copy(
                selectedSecurity = security,
                passwordInput = if (security.requiresPassword) it.passwordInput else "",
                errorMessage = null,
            )
        }
    }

    fun updateWifiWsPort(port: String) {
        val digits = port.filter { it.isDigit() }.take(5)
        _wifiState.update { it.copy(wsPortInput = digits) }
    }

    fun setAutoConnectWebSocket(enabled: Boolean) {
        _wifiState.update { it.copy(autoConnectWebSocket = enabled) }
    }

    fun connectSelectedWifi() {
        val current = _wifiState.value
        val ssid = current.selectedSsid.trim()
        if (ssid.isNotEmpty()) {
            prefsRepo.saveLastWifiSsid(ssid)
        }
        lastAutoConnectedSsid = null
        // Always disarm and drop throttle before switching Wi-Fi links.
        disarmAndZero(clearReason = true)
        wsClient.disconnect()
        wifiManager.connectToWifi(
            ssid = ssid,
            password = current.passwordInput,
            security = current.selectedSecurity,
        )
    }

    fun disconnectDroneWifi() {
        lastAutoConnectedSsid = null
        disarmAndZero(clearReason = true)
        wsClient.disconnect()
        wifiManager.disconnectDroneWifi(notifyIdle = true)
        showNotice("Disconnected from drone Wi-Fi")
    }

    private fun handleWifiConnectionChange(
        status: WifiConnectionStatus,
        ssid: String?,
        gatewayIp: String?,
        error: String?,
    ) {
        _wifiState.update { prev ->
            prev.copy(
                status = status,
                connectedSsid = if (status == WifiConnectionStatus.CONNECTED) ssid else null,
                detectedGatewayIp = if (status == WifiConnectionStatus.CONNECTED) {
                    gatewayIp ?: prev.detectedGatewayIp
                } else {
                    null
                },
                errorMessage = error,
                // Clear in-memory password right after a successful join.
                passwordInput = if (status == WifiConnectionStatus.CONNECTED) "" else prev.passwordInput,
            )
        }

        when (status) {
            WifiConnectionStatus.CONNECTED -> {
                val safeSsid = ssid ?: return
                val port = _wifiState.value.wsPortInput.ifBlank { "81" }
                val targetHost = gatewayIp ?: extractHost(_uiState.value.endpointInput).ifBlank { "192.168.4.1" }
                val endpoint = "$targetHost:$port"
                prefsRepo.saveEndpoint(endpoint)
                prefsRepo.saveLastWifiSsid(safeSsid)
                _uiState.update { it.copy(endpointInput = endpoint, connectionError = null) }

                val shouldAutoConnect = _wifiState.value.autoConnectWebSocket &&
                    lastAutoConnectedSsid != safeSsid
                if (shouldAutoConnect) {
                    lastAutoConnectedSsid = safeSsid
                    _wifiState.update { it.copy(isDialogOpen = false) }
                    wifiManager.unregisterReceiver()
                    showNotice("Wi-Fi linked to $safeSsid — connecting ws://$endpoint")
                    wsClient.connect(endpoint)
                } else if (gatewayIp != null && _uiState.value.connectionStatus == ConnectionStatus.DISCONNECTED) {
                    showNotice("Wi-Fi linked to $safeSsid ($endpoint)")
                }
            }
            WifiConnectionStatus.IDLE -> {
                if (error != null) {
                    lastAutoConnectedSsid = null
                    triggerFailSafe(FailSafeReason.DISCONNECTED)
                    wsClient.disconnect()
                }
            }
            WifiConnectionStatus.FAILED -> {
                lastAutoConnectedSsid = null
            }
            WifiConnectionStatus.CONNECTING -> Unit
        }
    }

    private fun extractHost(endpoint: String): String {
        val cleaned = endpoint.trim()
            .removePrefix("ws://")
            .removePrefix("wss://")
            .substringBefore("/")
        return cleaned.substringBefore(":").trim()
    }

    private fun extractPort(endpoint: String): String {
        val cleaned = endpoint.trim()
            .removePrefix("ws://")
            .removePrefix("wss://")
            .substringBefore("/")
        val port = cleaned.substringAfter(":", "81").filter { it.isDigit() }
        return port.ifBlank { "81" }
    }

    override fun onCleared() {
        wifiManager.cleanup()
        wsClient.shutdown()
        super.onCleared()
    }
}
