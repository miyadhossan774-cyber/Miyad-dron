package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DroneWifiManager
import com.example.data.WifiConnectionStatus
import com.example.data.WifiNetworkItem
import com.example.data.WifiSecurityType
import com.example.data.WifiUiState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedDark
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CockpitAbyss
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitBorderBright
import com.example.ui.theme.CockpitPanel
import com.example.ui.theme.CockpitPanelElevated
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.InkInverse
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan

@Composable
fun WifiScannerDialog(
    wifiState: WifiUiState,
    onDismiss: () -> Unit,
    onPermissionsResult: () -> Unit,
    onScan: () -> Unit,
    onSelectNetwork: (WifiNetworkItem) -> Unit,
    onManualSsidChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSecurityChanged: (WifiSecurityType) -> Unit,
    onWsPortChanged: (String) -> Unit,
    onAutoConnectChanged: (Boolean) -> Unit,
    onConnect: () -> Unit,
    onDisconnectWifi: () -> Unit,
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        onPermissionsResult()
    }

    // Automatically request Wi-Fi scan permissions once when the picker opens if not yet granted.
    LaunchedEffect(Unit) {
        if (!wifiState.hasPermissions) {
            permissionLauncher.launch(DroneWifiManager.requiredScanPermissions())
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xAA040810))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val isLandscapeModal = maxWidth >= 560.dp
            val dialogModifier = Modifier
                .widthIn(max = if (isLandscapeModal) 760.dp else 440.dp)
                .fillMaxWidth()
                .heightIn(max = if (isLandscapeModal) 430.dp else 640.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(CockpitPanel)
                .border(1.3.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                .padding(14.dp)

            Column(modifier = dialogModifier) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiFind,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.wifi_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        if (wifiState.status == WifiConnectionStatus.CONNECTED && wifiState.connectedSsid != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(EmeraldSafe.copy(alpha = 0.18f))
                                    .border(1.dp, EmeraldSafe.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = wifiState.connectedSsid,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = EmeraldSafe,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.testTag("wifi_open_system_settings"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.wifi_settings_cd),
                                tint = InkSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("wifi_close_dialog"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.wifi_close_cd),
                                tint = InkPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isLandscapeModal) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WifiScanListPane(
                            wifiState = wifiState,
                            onRequestPermission = {
                                permissionLauncher.launch(DroneWifiManager.requiredScanPermissions())
                            },
                            onOpenLocationSettings = {
                                val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            onOpenWifiSettings = {
                                val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            onScan = onScan,
                            onSelectNetwork = onSelectNetwork,
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight(),
                        )

                        WifiCredentialsPane(
                            wifiState = wifiState,
                            onManualSsidChanged = onManualSsidChanged,
                            onPasswordChanged = onPasswordChanged,
                            onSecurityChanged = onSecurityChanged,
                            onWsPortChanged = onWsPortChanged,
                            onAutoConnectChanged = onAutoConnectChanged,
                            onConnect = onConnect,
                            onDisconnectWifi = onDisconnectWifi,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WifiScanListPane(
                            wifiState = wifiState,
                            onRequestPermission = {
                                permissionLauncher.launch(DroneWifiManager.requiredScanPermissions())
                            },
                            onOpenLocationSettings = {
                                val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            onOpenWifiSettings = {
                                val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            onScan = onScan,
                            onSelectNetwork = onSelectNetwork,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )

                        WifiCredentialsPane(
                            wifiState = wifiState,
                            onManualSsidChanged = onManualSsidChanged,
                            onPasswordChanged = onPasswordChanged,
                            onSecurityChanged = onSecurityChanged,
                            onWsPortChanged = onWsPortChanged,
                            onAutoConnectChanged = onAutoConnectChanged,
                            onConnect = onConnect,
                            onDisconnectWifi = onDisconnectWifi,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiScanListPane(
    wifiState: WifiUiState,
    onRequestPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onScan: () -> Unit,
    onSelectNetwork: (WifiNetworkItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CockpitAbyss)
            .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.wifi_nearby_networks),
                style = MaterialTheme.typography.titleSmall,
                color = InkSecondary,
            )

            Row(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeonCyan.copy(alpha = 0.14f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onScan)
                    .testTag("wifi_scan_button")
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (wifiState.isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 2.dp,
                        color = NeonCyan,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = if (wifiState.isScanning) {
                        stringResource(R.string.wifi_scanning)
                    } else {
                        stringResource(R.string.wifi_scan_button)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
            }
        }

        when {
            !wifiState.hasPermissions -> {
                InfoActionCard(
                    icon = Icons.Rounded.WifiFind,
                    accent = NeonCyan,
                    title = stringResource(R.string.wifi_permission_title),
                    body = stringResource(R.string.wifi_permission_body),
                    actionLabel = stringResource(R.string.wifi_permission_grant),
                    onAction = onRequestPermission,
                )
            }
            !wifiState.isWifiEnabled -> {
                InfoActionCard(
                    icon = Icons.Rounded.WifiOff,
                    accent = AlertRed,
                    title = "Wi-Fi Disabled",
                    body = stringResource(R.string.wifi_disabled_hint),
                    actionLabel = stringResource(R.string.wifi_turn_on_location),
                    onAction = onOpenWifiSettings,
                )
            }
            !wifiState.isLocationEnabled -> {
                InfoActionCard(
                    icon = Icons.Rounded.Warning,
                    accent = AmberWarn,
                    title = "Location Off",
                    body = stringResource(R.string.wifi_location_off),
                    actionLabel = stringResource(R.string.wifi_turn_on_location),
                    onAction = onOpenLocationSettings,
                )
            }
            wifiState.networks.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.wifi_empty_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                    Text(
                        text = stringResource(R.string.wifi_empty_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(
                        items = wifiState.networks,
                        key = { "${it.ssid}_${it.bssid}" },
                    ) { network ->
                        val isSelected = wifiState.selectedSsid == network.ssid
                        val isConnected = wifiState.status == WifiConnectionStatus.CONNECTED &&
                            wifiState.connectedSsid == network.ssid
                        WifiNetworkRow(
                            item = network,
                            isSelected = isSelected,
                            isConnected = isConnected,
                            onClick = { onSelectNetwork(network) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiNetworkRow(
    item: WifiNetworkItem,
    isSelected: Boolean,
    isConnected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = when {
        isConnected -> EmeraldSafe
        isSelected -> NeonCyan
        item.isLikelyDroneAp -> NeonCyan.copy(alpha = 0.45f)
        else -> CockpitBorder
    }
    val bgColor = when {
        isConnected -> EmeraldSafe.copy(alpha = 0.12f)
        isSelected -> NeonCyan.copy(alpha = 0.12f)
        else -> CockpitPanelElevated.copy(alpha = 0.7f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SignalBars(level = item.signalLevel, isDrone = item.isLikelyDroneAp || isConnected)

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.ssid,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isConnected) {
                        TagChip(stringResource(R.string.wifi_connected_tag), EmeraldSafe)
                    } else if (item.isLikelyDroneAp) {
                        TagChip(stringResource(R.string.wifi_drone_tag), NeonCyan)
                    }
                }
                Text(
                    text = "${item.rssiDbm} dBm • ${item.bandLabel} • ${item.security.label}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = InkMuted,
                    maxLines = 1,
                )
            }
        }

        Icon(
            imageVector = if (item.security.requiresPassword) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            contentDescription = item.security.label,
            tint = if (item.security.requiresPassword) InkSecondary else EmeraldSafe,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SignalBars(level: Int, isDrone: Boolean) {
    val activeColor = if (isDrone) NeonCyan else EmeraldSafe
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(18.dp),
    ) {
        for (bar in 1..4) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((4 + bar * 3.5f).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (bar <= level) activeColor else CockpitBorder),
            )
        }
    }
}

@Composable
private fun TagChip(label: String, color: Color) {
    Text(
        text = label,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .border(0.8.dp, color.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

@Composable
private fun InfoActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CockpitPanel)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = accent)
        }
        Text(text = body, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = InkInverse),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.height(42.dp),
        ) {
            Text(text = actionLabel, style = MaterialTheme.typography.labelLarge, fontSize = 11.sp)
        }
    }
}

@Composable
private fun WifiCredentialsPane(
    wifiState: WifiUiState,
    onManualSsidChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSecurityChanged: (WifiSecurityType) -> Unit,
    onWsPortChanged: (String) -> Unit,
    onAutoConnectChanged: (Boolean) -> Unit,
    onConnect: () -> Unit,
    onDisconnectWifi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val isConnecting = wifiState.status == WifiConnectionStatus.CONNECTING
    val isConnected = wifiState.status == WifiConnectionStatus.CONNECTED

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CockpitAbyss)
            .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp))
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // SSID field (selectable from list or manual entry)
        FieldLabel(stringResource(R.string.wifi_ssid_label))
        StyledMonoField(
            value = wifiState.selectedSsid,
            onValueChange = onManualSsidChanged,
            placeholder = stringResource(R.string.wifi_ssid_placeholder),
            enabled = !isConnecting,
            testTag = "wifi_ssid_input",
        )

        // Security toggle + WS Port row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val securedSelected = wifiState.selectedSecurity.requiresPassword
                SecurityOptionChip(
                    label = stringResource(R.string.wifi_secured_label),
                    selected = securedSelected,
                    onClick = { onSecurityChanged(WifiSecurityType.WPA2) },
                    modifier = Modifier.weight(1f),
                )
                SecurityOptionChip(
                    label = stringResource(R.string.wifi_open_label),
                    selected = !securedSelected,
                    onClick = { onSecurityChanged(WifiSecurityType.OPEN) },
                    modifier = Modifier.weight(1f),
                )
            }

            Column(modifier = Modifier.width(74.dp)) {
                FieldLabel(stringResource(R.string.wifi_ws_port_label))
                StyledMonoField(
                    value = wifiState.wsPortInput,
                    onValueChange = onWsPortChanged,
                    placeholder = "81",
                    enabled = !isConnecting,
                    keyboardType = KeyboardType.Number,
                    testTag = "wifi_ws_port_input",
                )
            }
        }

        // Password field (hidden/disabled for open networks)
        if (wifiState.selectedSecurity.requiresPassword) {
            FieldLabel(stringResource(R.string.wifi_password_label))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CockpitPanel)
                    .border(1.dp, CockpitBorderBright, RoundedCornerShape(10.dp))
                    .padding(start = 10.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (wifiState.passwordInput.isEmpty()) {
                        Text(
                            text = stringResource(R.string.wifi_password_placeholder),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = InkMuted,
                        )
                    }
                    BasicTextField(
                        value = wifiState.passwordInput,
                        onValueChange = onPasswordChanged,
                        singleLine = true,
                        enabled = !isConnecting,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = InkPrimary,
                        ),
                        cursorBrush = SolidColor(NeonCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wifi_password_input"),
                    )
                }
                IconButton(
                    onClick = { passwordVisible = !passwordVisible },
                    modifier = Modifier.testTag("wifi_toggle_password_visibility"),
                ) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(
                            if (passwordVisible) R.string.wifi_hide_password else R.string.wifi_show_password,
                        ),
                        tint = InkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.wifi_open_network),
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldSafe,
            )
        }

        // Auto-connect WebSocket toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onAutoConnectChanged(!wifiState.autoConnectWebSocket) }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.wifi_auto_connect_ws),
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = wifiState.autoConnectWebSocket,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = InkInverse,
                    checkedTrackColor = NeonCyan,
                    uncheckedThumbColor = InkSecondary,
                    uncheckedTrackColor = CockpitPanel,
                ),
            )
        }

        // Error or gateway status readout
        if (!wifiState.errorMessage.isNullOrBlank()) {
            Text(
                text = wifiState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = AlertRed,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(AlertRedDark.copy(alpha = 0.5f))
                    .border(1.dp, AlertRed.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        } else if (isConnected && wifiState.detectedGatewayIp != null) {
            Text(
                text = "Gateway: ${wifiState.detectedGatewayIp}:${wifiState.wsPortInput.ifBlank { "81" }}",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = EmeraldSafe,
            )
        }

        // Primary action button(s)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onConnect,
                enabled = !isConnecting && wifiState.selectedSsid.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSafe,
                    contentColor = InkInverse,
                    disabledContainerColor = CockpitBorder,
                    disabledContentColor = InkMuted,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("wifi_connect_button"),
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = InkPrimary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.wifi_connecting),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.wifi_connect_fly),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            if (isConnected) {
                OutlinedButton(
                    onClick = onDisconnectWifi,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wifi_disconnect_button"),
                ) {
                    Text(
                        text = "Drop",
                        style = MaterialTheme.typography.labelLarge,
                        color = AlertRed,
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = InkMuted,
    )
}

@Composable
private fun StyledMonoField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CockpitPanel)
            .border(1.dp, CockpitBorderBright, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                color = InkMuted,
                maxLines = 1,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = InkPrimary,
            ),
            cursorBrush = SolidColor(NeonCyan),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}

@Composable
private fun SecurityOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) NeonCyan.copy(alpha = 0.16f) else CockpitPanel)
            .border(1.dp, if (selected) NeonCyan else CockpitBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) NeonCyan else InkSecondary,
            maxLines = 1,
        )
    }
}
