package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FailSafeReason
import com.example.data.FlightUiState
import com.example.ui.components.PortraitRotateOverlay
import com.example.ui.components.TelemetryStrip
import com.example.ui.components.ThrottleGaugeColumn
import com.example.ui.components.TopControlBar
import com.example.ui.components.TrimClusterPanel
import com.example.ui.components.VirtualJoystickPad
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedDark
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CockpitAbyss
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitPanel
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianSlate

@Composable
fun CockpitScreen(
    uiState: FlightUiState,
    connectedWifiSsid: String?,
    onOpenWifiPicker: () -> Unit,
    onEndpointChanged: (String) -> Unit,
    onToggleConnection: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleArm: () -> Unit,
    onCalibrateGyro: () -> Unit,
    onLeftStickChanged: (throttleNorm: Float, yawNorm: Float) -> Unit,
    onRightStickChanged: (pitchNorm: Float, rollNorm: Float) -> Unit,
    onZeroThrottle: () -> Unit,
    onAdjustPitchTrim: (Int) -> Unit,
    onAdjustRollTrim: (Int) -> Unit,
    onResetTrims: () -> Unit,
    onDismissFailSafe: () -> Unit,
    onDismissNotice: () -> Unit,
    onRequestLandscape: () -> Unit,
    onBypassPortrait: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridColor = CockpitBorder.copy(alpha = 0.24f)
    val glowColor = if (uiState.isArmed) EmeraldSafe.copy(alpha = 0.08f) else NeonCyan.copy(alpha = 0.07f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianSlate)
            .drawBehind {
                // Tactical cockpit micro-grid backdrop + radial horizon glow
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.48f),
                        radius = maxOf(size.width, size.height) * 0.65f,
                    ),
                )
                val step = 32.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.7f)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.7f)
                    y += step
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val isPortrait = maxWidth < maxHeight
        val isCompactLandscape = !isPortrait && maxWidth < 760.dp

        if (isPortrait && !uiState.bypassPortraitOverlay) {
            PortraitRotateOverlay(
                onRequestLandscape = onRequestLandscape,
                onBypassPortrait = onBypassPortrait,
            )
        } else if (isPortrait) {
            // Compact portrait bypass layout so users can inspect/test even in locked portrait view.
            PortraitCockpitFallback(
                uiState = uiState,
                connectedWifiSsid = connectedWifiSsid,
                onOpenWifiPicker = onOpenWifiPicker,
                onEndpointChanged = onEndpointChanged,
                onToggleConnection = onToggleConnection,
                onEmergencyStop = onEmergencyStop,
                onToggleArm = onToggleArm,
                onCalibrateGyro = onCalibrateGyro,
                onLeftStickChanged = onLeftStickChanged,
                onRightStickChanged = onRightStickChanged,
                onZeroThrottle = onZeroThrottle,
                onAdjustPitchTrim = onAdjustPitchTrim,
                onAdjustRollTrim = onAdjustRollTrim,
                onResetTrims = onResetTrims,
                onDismissFailSafe = onDismissFailSafe,
                onDismissNotice = onDismissNotice,
                onRequestLandscape = onRequestLandscape,
            )
        } else {
            // Primary Landscape Two-Thumb Drone Cockpit
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TopControlBar(
                    endpointInput = uiState.endpointInput,
                    connectionStatus = uiState.connectionStatus,
                    connectedWifiSsid = connectedWifiSsid,
                    isArmed = uiState.isArmed,
                    isCompactWidth = isCompactLandscape,
                    onOpenWifiPicker = onOpenWifiPicker,
                    onEndpointChanged = onEndpointChanged,
                    onToggleConnection = onToggleConnection,
                    onEmergencyStop = onEmergencyStop,
                    onToggleArm = onToggleArm,
                    onCalibrateGyro = onCalibrateGyro,
                )

                // Fail-Safe / Error / Status banner strip
                StatusAlertStrip(
                    failSafeReason = uiState.activeFailSafe,
                    connectionError = uiState.connectionError,
                    noticeMessage = uiState.statusNotice?.message,
                    noticeWarning = uiState.statusNotice?.isWarning == true,
                    onDismissFailSafe = onDismissFailSafe,
                    onDismissNotice = onDismissNotice,
                )

                // Main dual-joystick flight deck
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThrottleGaugeColumn(
                        throttleValue = uiState.throttleValue,
                        throttlePercent = uiState.throttlePercent,
                        isArmed = uiState.isArmed,
                        onZeroThrottle = onZeroThrottle,
                        modifier = Modifier.fillMaxHeight(),
                    )

                    VirtualJoystickPad(
                        title = stringResource(R.string.left_stick_title),
                        subtitle = stringResource(R.string.left_stick_subtitle),
                        stickyVertical = true,
                        accentColor = NeonCyan,
                        isArmed = uiState.isArmed,
                        resetToken = uiState.stickResetToken,
                        onValueChanged = { yawNorm, throttleNorm ->
                            onLeftStickChanged(throttleNorm, yawNorm)
                        },
                        testTag = "left_joystick",
                        contentDescriptionText = stringResource(R.string.cd_left_joystick),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )

                    // Center Avionics Readout + Pitch/Roll Trims
                    Column(
                        modifier = Modifier
                            .widthIn(min = 148.dp, max = 186.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AxisReadoutDeck(
                            throttle = uiState.throttleValue,
                            yaw = uiState.yawValue,
                            pitch = uiState.effectivePitch,
                            roll = uiState.effectiveRoll,
                            isArmed = uiState.isArmed,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        TrimClusterPanel(
                            pitchTrim = uiState.pitchTrim,
                            rollTrim = uiState.rollTrim,
                            onAdjustPitchTrim = onAdjustPitchTrim,
                            onAdjustRollTrim = onAdjustRollTrim,
                            onResetTrims = onResetTrims,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    VirtualJoystickPad(
                        title = stringResource(R.string.right_stick_title),
                        subtitle = stringResource(R.string.right_stick_subtitle),
                        stickyVertical = false,
                        accentColor = NeonCyan,
                        isArmed = uiState.isArmed,
                        resetToken = uiState.stickResetToken,
                        onValueChanged = { rollNorm, pitchNorm ->
                            onRightStickChanged(pitchNorm, rollNorm)
                        },
                        testTag = "right_joystick",
                        contentDescriptionText = stringResource(R.string.cd_right_joystick),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }

                TelemetryStrip(
                    packet = uiState.transmittedPacket,
                    txRateHz = uiState.txRateHz,
                    packetsSent = uiState.packetsSent,
                    motorMix = uiState.motorMix,
                    lastInboundMessage = uiState.lastInboundMessage,
                )
            }
        }
    }
}

@Composable
private fun AxisReadoutDeck(
    throttle: Int,
    yaw: Int,
    pitch: Int,
    roll: Int,
    isArmed: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent by animateColorAsState(
        targetValue = if (isArmed) EmeraldSafe else NeonCyan,
        label = "axisAccent",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CockpitPanel.copy(alpha = 0.88f))
            .border(1.dp, if (isArmed) EmeraldSafe.copy(alpha = 0.55f) else CockpitBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.brand_callsign),
                style = MaterialTheme.typography.labelLarge,
                fontSize = 11.sp,
                color = accent,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = if (isArmed) "LIVE" else "SAFE",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (isArmed) EmeraldSafe else InkMuted,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AxisTile(stringResource(R.string.axis_throttle), throttle.toString(), accent, Modifier.weight(1f))
            AxisTile(stringResource(R.string.axis_yaw), formatSigned(yaw), InkPrimary, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AxisTile(stringResource(R.string.axis_pitch), formatSigned(pitch), InkPrimary, Modifier.weight(1f))
            AxisTile(stringResource(R.string.axis_roll), formatSigned(roll), InkPrimary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AxisTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CockpitAbyss)
            .border(1.dp, CockpitBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = InkMuted,
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = valueColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatusAlertStrip(
    failSafeReason: FailSafeReason?,
    connectionError: String?,
    noticeMessage: String?,
    noticeWarning: Boolean,
    onDismissFailSafe: () -> Unit,
    onDismissNotice: () -> Unit,
) {
    val showBanner = failSafeReason != null || !connectionError.isNullOrBlank() || !noticeMessage.isNullOrBlank()

    AnimatedVisibility(
        visible = showBanner,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val (bgColor, borderColor, textColor, message, isDismissable) = when {
            failSafeReason != null -> {
                val reasonText = when (failSafeReason) {
                    FailSafeReason.EMERGENCY_STOP -> stringResource(R.string.failsafe_reason_estop)
                    FailSafeReason.FOCUS_LOST -> stringResource(R.string.failsafe_reason_focus)
                    FailSafeReason.BACKGROUNDED -> stringResource(R.string.failsafe_reason_background)
                    FailSafeReason.DISCONNECTED -> stringResource(R.string.failsafe_reason_disconnect)
                }
                BannerStyle(AlertRedDark.copy(alpha = 0.9f), AlertRed, InkPrimary, reasonText, true)
            }
            !connectionError.isNullOrBlank() -> {
                BannerStyle(AlertRedDark.copy(alpha = 0.65f), AlertRed.copy(alpha = 0.8f), InkPrimary, connectionError, false)
            }
            else -> {
                val accent = if (noticeWarning) AmberWarn else NeonCyan
                BannerStyle(CockpitPanel, accent.copy(alpha = 0.7f), accent, noticeMessage.orEmpty(), true)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                .testTag("status_alert_banner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = if (failSafeReason != null || !connectionError.isNullOrBlank()) {
                        Icons.Rounded.Warning
                    } else {
                        Icons.Rounded.Info
                    },
                    contentDescription = null,
                    tint = if (failSafeReason != null) AlertRed else textColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isDismissable) {
                IconButton(
                    onClick = { if (failSafeReason != null) onDismissFailSafe() else onDismissNotice() },
                    modifier = Modifier.testTag("dismiss_banner_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_dismiss_banner),
                        tint = InkPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(34.dp))
            }
        }
    }
}

private data class BannerStyle(
    val bg: Color,
    val border: Color,
    val accent: Color,
    val message: String,
    val dismissible: Boolean,
)

@Composable
private fun PortraitCockpitFallback(
    uiState: FlightUiState,
    connectedWifiSsid: String?,
    onOpenWifiPicker: () -> Unit,
    onEndpointChanged: (String) -> Unit,
    onToggleConnection: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleArm: () -> Unit,
    onCalibrateGyro: () -> Unit,
    onLeftStickChanged: (Float, Float) -> Unit,
    onRightStickChanged: (Float, Float) -> Unit,
    onZeroThrottle: () -> Unit,
    onAdjustPitchTrim: (Int) -> Unit,
    onAdjustRollTrim: (Int) -> Unit,
    onResetTrims: () -> Unit,
    onDismissFailSafe: () -> Unit,
    onDismissNotice: () -> Unit,
    onRequestLandscape: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Compact header with Rotate shortcut
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.brand_callsign),
                    style = MaterialTheme.typography.headlineSmall,
                    color = NeonCyan,
                )
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonCyan.copy(alpha = 0.14f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onRequestLandscape)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = stringResource(R.string.action_lock_landscape),
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "LANDSCAPE",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 11.sp,
                    color = NeonCyan,
                )
            }
        }

        TopControlBar(
            endpointInput = uiState.endpointInput,
            connectionStatus = uiState.connectionStatus,
            connectedWifiSsid = connectedWifiSsid,
            isArmed = uiState.isArmed,
            isCompactWidth = true,
            onOpenWifiPicker = onOpenWifiPicker,
            onEndpointChanged = onEndpointChanged,
            onToggleConnection = onToggleConnection,
            onEmergencyStop = onEmergencyStop,
            onToggleArm = onToggleArm,
            onCalibrateGyro = onCalibrateGyro,
        )

        StatusAlertStrip(
            failSafeReason = uiState.activeFailSafe,
            connectionError = uiState.connectionError,
            noticeMessage = uiState.statusNotice?.message,
            noticeWarning = uiState.statusNotice?.isWarning == true,
            onDismissFailSafe = onDismissFailSafe,
            onDismissNotice = onDismissNotice,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AxisReadoutDeck(
                throttle = uiState.throttleValue,
                yaw = uiState.yawValue,
                pitch = uiState.effectivePitch,
                roll = uiState.effectiveRoll,
                isArmed = uiState.isArmed,
                modifier = Modifier.weight(1f),
            )
            TrimClusterPanel(
                pitchTrim = uiState.pitchTrim,
                rollTrim = uiState.rollTrim,
                onAdjustPitchTrim = onAdjustPitchTrim,
                onAdjustRollTrim = onAdjustRollTrim,
                onResetTrims = onResetTrims,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThrottleGaugeColumn(
                throttleValue = uiState.throttleValue,
                throttlePercent = uiState.throttlePercent,
                isArmed = uiState.isArmed,
                onZeroThrottle = onZeroThrottle,
                modifier = Modifier.fillMaxHeight(),
            )
            VirtualJoystickPad(
                title = stringResource(R.string.left_stick_title),
                subtitle = stringResource(R.string.left_stick_subtitle),
                stickyVertical = true,
                accentColor = NeonCyan,
                isArmed = uiState.isArmed,
                resetToken = uiState.stickResetToken,
                onValueChanged = { yawNorm, throttleNorm ->
                    onLeftStickChanged(throttleNorm, yawNorm)
                },
                testTag = "left_joystick",
                contentDescriptionText = stringResource(R.string.cd_left_joystick),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            VirtualJoystickPad(
                title = stringResource(R.string.right_stick_title),
                subtitle = stringResource(R.string.right_stick_subtitle),
                stickyVertical = false,
                accentColor = NeonCyan,
                isArmed = uiState.isArmed,
                resetToken = uiState.stickResetToken,
                onValueChanged = { rollNorm, pitchNorm ->
                    onRightStickChanged(pitchNorm, rollNorm)
                },
                testTag = "right_joystick",
                contentDescriptionText = stringResource(R.string.cd_right_joystick),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        TelemetryStrip(
            packet = uiState.transmittedPacket,
            txRateHz = uiState.txRateHz,
            packetsSent = uiState.packetsSent,
            motorMix = uiState.motorMix,
            lastInboundMessage = uiState.lastInboundMessage,
        )
    }
}

private fun formatSigned(value: Int): String = if (value > 0) "+$value" else value.toString()
