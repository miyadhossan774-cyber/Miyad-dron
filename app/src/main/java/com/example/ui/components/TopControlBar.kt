package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ConnectionStatus
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedDark
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CockpitAbyss
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitBorderBright
import com.example.ui.theme.CockpitPanel
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.InkInverse
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan

@Composable
fun TopControlBar(
    endpointInput: String,
    connectionStatus: ConnectionStatus,
    connectedWifiSsid: String?,
    isArmed: Boolean,
    isCompactWidth: Boolean,
    onOpenWifiPicker: () -> Unit,
    onEndpointChanged: (String) -> Unit,
    onToggleConnection: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleArm: () -> Unit,
    onCalibrateGyro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    val statusColor by animateColorAsState(
        targetValue = when (connectionStatus) {
            ConnectionStatus.CONNECTED -> EmeraldSafe
            ConnectionStatus.CONNECTING -> AmberWarn
            ConnectionStatus.DISCONNECTED -> AlertRed
        },
        label = "statusColor",
    )

    val statusLabel = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> stringResource(R.string.status_connected)
        ConnectionStatus.CONNECTING -> stringResource(R.string.status_connecting)
        ConnectionStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
    }

    val statusPulseTransition = rememberInfiniteTransition(label = "statusPulse")
    val pulseAlpha by statusPulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha",
    )

    val armedContainerColor by animateColorAsState(
        targetValue = if (isArmed) EmeraldSafe.copy(alpha = 0.2f) else CockpitAbyss,
        label = "armedContainer",
    )
    val armedBorderColor by animateColorAsState(
        targetValue = if (isArmed) EmeraldSafe else CockpitBorderBright,
        label = "armedBorder",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CockpitPanel.copy(alpha = 0.94f))
            .border(1.dp, CockpitBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // LEFT: Wi-Fi picker + Status indicator + WebSocket IP input + Connect button
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // Wi-Fi AP Selector button (opens scanner + password dialog)
            val wifiCd = stringResource(R.string.cd_wifi_button)
            val wifiLinked = !connectedWifiSsid.isNullOrBlank()
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (wifiLinked) EmeraldSafe.copy(alpha = 0.16f) else NeonCyan.copy(alpha = 0.12f))
                    .border(
                        1.dp,
                        if (wifiLinked) EmeraldSafe.copy(alpha = 0.7f) else NeonCyan.copy(alpha = 0.55f),
                        RoundedCornerShape(10.dp),
                    )
                    .clickable {
                        focusManager.clearFocus()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenWifiPicker()
                    }
                    .semantics { contentDescription = wifiCd }
                    .testTag("wifi_picker_button")
                    .padding(horizontal = if (isCompactWidth) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = if (wifiLinked) EmeraldSafe else NeonCyan,
                    modifier = Modifier.size(16.dp),
                )
                if (!isCompactWidth) {
                    Text(
                        text = connectedWifiSsid?.take(8) ?: stringResource(R.string.action_wifi),
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 10.sp,
                        color = if (wifiLinked) EmeraldSafe else NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Live status indicator pill
            val statusCd = stringResource(R.string.cd_connection_status)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.14f))
                    .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .semantics { contentDescription = "$statusCd: $statusLabel" }
                    .testTag("connection_status_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(if (connectionStatus == ConnectionStatus.CONNECTING) pulseAlpha else 1f)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                if (!isCompactWidth && connectedWifiSsid == null) {
                    Text(
                        text = if (connectionStatus == ConnectionStatus.CONNECTED) "OK" else "OFF",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = statusColor,
                        maxLines = 1,
                    )
                }
            }

            // IP:PORT input field
            val endpointCd = stringResource(R.string.cd_endpoint_input)
            Row(
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .widthIn(min = 110.dp, max = 162.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CockpitAbyss)
                    .border(1.dp, CockpitBorderBright, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ws://",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = InkMuted,
                )
                BasicTextField(
                    value = endpointInput,
                    onValueChange = onEndpointChanged,
                    singleLine = true,
                    enabled = connectionStatus == ConnectionStatus.DISCONNECTED,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (connectionStatus == ConnectionStatus.DISCONNECTED) InkPrimary else InkSecondary,
                    ),
                    cursorBrush = SolidColor(NeonCyan),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            if (connectionStatus == ConnectionStatus.DISCONNECTED) {
                                onToggleConnection()
                            }
                        },
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = endpointCd }
                        .testTag("endpoint_input"),
                )
            }

            // Connect / Disconnect button (48dp touch height)
            val isConnectedOrConnecting = connectionStatus != ConnectionStatus.DISCONNECTED
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isConnectedOrConnecting) CockpitBorder.copy(alpha = 0.7f)
                        else NeonCyan.copy(alpha = 0.16f),
                    )
                    .border(
                        1.dp,
                        if (isConnectedOrConnecting) InkMuted else NeonCyan,
                        RoundedCornerShape(10.dp),
                    )
                    .clickable {
                        focusManager.clearFocus()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleConnection()
                    }
                    .testTag("connect_toggle_button")
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (connectionStatus) {
                    ConnectionStatus.CONNECTING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = AmberWarn,
                        )
                    }
                    ConnectionStatus.CONNECTED -> {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            tint = InkPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    ConnectionStatus.DISCONNECTED -> {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = if (isConnectedOrConnecting) {
                        stringResource(R.string.action_disconnect)
                    } else {
                        stringResource(R.string.action_connect)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 11.sp,
                    color = if (isConnectedOrConnecting) InkPrimary else NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // CENTER: Prominent EMERGENCY STOP Kill Switch
        val eStopCd = stringResource(R.string.cd_emergency_stop)
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(12.dp),
                    ambientColor = AlertRed,
                    spotColor = AlertRed,
                )
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(AlertRedDark, AlertRed, AlertRedDark),
                    ),
                )
                .border(1.5.dp, Color(0xFFFF8C96), RoundedCornerShape(12.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEmergencyStop()
                }
                .semantics { contentDescription = eStopCd }
                .testTag("emergency_stop_button")
                .padding(horizontal = if (isCompactWidth) 12.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = InkPrimary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (isCompactWidth) "E-STOP" else stringResource(R.string.action_emergency_stop),
                style = MaterialTheme.typography.labelLarge,
                color = InkPrimary,
                fontSize = 13.sp,
                letterSpacing = 1.2.sp,
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // RIGHT: ARM / DISARM toggle + Calibrate Gyro button
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        ) {
            // Calibrate Gyro button (CMD:CAL)
            val calCd = stringResource(R.string.cd_calibrate_gyro)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonCyan.copy(alpha = 0.1f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCalibrateGyro()
                    }
                    .semantics { contentDescription = calCd }
                    .testTag("calibrate_gyro_button")
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Balance,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (isCompactWidth) "CAL" else stringResource(R.string.action_calibrate_gyro),
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 11.sp,
                    color = NeonCyan,
                    maxLines = 1,
                )
            }

            // ARM / DISARM Toggle Pill
            val armCd = stringResource(R.string.cd_arm_switch)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(armedContainerColor)
                    .border(1.3.dp, armedBorderColor, RoundedCornerShape(10.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleArm()
                    }
                    .semantics { contentDescription = armCd }
                    .testTag("arm_toggle_button")
                    .padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (isArmed) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (isArmed) EmeraldSafe else InkSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (isArmed) stringResource(R.string.label_armed) else stringResource(R.string.label_disarmed),
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 11.sp,
                    color = if (isArmed) EmeraldSafe else InkSecondary,
                    maxLines = 1,
                )
                Switch(
                    checked = isArmed,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = InkInverse,
                        checkedTrackColor = EmeraldSafe,
                        uncheckedThumbColor = InkSecondary,
                        uncheckedTrackColor = CockpitPanel,
                        uncheckedBorderColor = CockpitBorderBright,
                    ),
                )
            }
        }
    }
}
