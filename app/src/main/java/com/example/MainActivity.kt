package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FailSafeReason
import com.example.ui.CockpitScreen
import com.example.ui.FlightViewModel
import com.example.ui.components.WifiScannerDialog
import com.example.ui.theme.AeroLinkTheme
import com.example.ui.theme.ObsidianSlate

class MainActivity : ComponentActivity() {
    private val flightViewModel: FlightViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen awake while piloting so the phone never sleeps mid-flight.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianSlate.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianSlate.toArgb()),
        )

        setContent {
            AeroLinkTheme {
                val uiState by flightViewModel.uiState.collectAsStateWithLifecycle()
                val wifiState by flightViewModel.wifiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                // Safety fail-safe on pause/background; refresh Wi-Fi state when returning from Settings.
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                                flightViewModel.triggerFailSafe(FailSafeReason.BACKGROUNDED)
                            }
                            Lifecycle.Event.ON_RESUME -> {
                                flightViewModel.onActivityResumed()
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                CockpitScreen(
                    uiState = uiState,
                    connectedWifiSsid = wifiState.connectedSsid,
                    onOpenWifiPicker = flightViewModel::openWifiDialog,
                    onEndpointChanged = flightViewModel::updateEndpointInput,
                    onToggleConnection = flightViewModel::toggleConnection,
                    onEmergencyStop = flightViewModel::triggerEmergencyStop,
                    onToggleArm = flightViewModel::toggleArm,
                    onCalibrateGyro = flightViewModel::calibrateGyro,
                    onLeftStickChanged = flightViewModel::updateLeftStick,
                    onRightStickChanged = flightViewModel::updateRightStick,
                    onZeroThrottle = flightViewModel::zeroThrottle,
                    onAdjustPitchTrim = flightViewModel::adjustPitchTrim,
                    onAdjustRollTrim = flightViewModel::adjustRollTrim,
                    onResetTrims = flightViewModel::resetTrims,
                    onDismissFailSafe = flightViewModel::dismissFailSafeBanner,
                    onDismissNotice = flightViewModel::dismissNotice,
                    onRequestLandscape = {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        flightViewModel.setLandscapeLocked(true)
                    },
                    onBypassPortrait = {
                        flightViewModel.setBypassPortraitOverlay(true)
                    },
                )

                if (wifiState.isDialogOpen) {
                    WifiScannerDialog(
                        wifiState = wifiState,
                        onDismiss = flightViewModel::closeWifiDialog,
                        onPermissionsResult = flightViewModel::onWifiPermissionsResult,
                        onScan = flightViewModel::triggerWifiScan,
                        onSelectNetwork = flightViewModel::selectWifiNetwork,
                        onManualSsidChanged = flightViewModel::updateManualSsid,
                        onPasswordChanged = flightViewModel::updateWifiPassword,
                        onSecurityChanged = flightViewModel::updateManualSecurity,
                        onWsPortChanged = flightViewModel::updateWifiWsPort,
                        onAutoConnectChanged = flightViewModel::setAutoConnectWebSocket,
                        onConnect = flightViewModel::connectSelectedWifi,
                        onDisconnectWifi = flightViewModel::disconnectDroneWifi,
                    )
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            // Safety fail-safe when window loses focus (e.g., notification shade, split screen switch).
            flightViewModel.triggerFailSafe(FailSafeReason.FOCUS_LOST)
        }
    }
}
