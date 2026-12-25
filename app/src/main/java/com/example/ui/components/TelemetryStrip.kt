package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FlightPacket
import com.example.data.MotorMix
import com.example.ui.theme.AlertRed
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

@Composable
fun TelemetryStrip(
    packet: FlightPacket,
    txRateHz: Int,
    packetsSent: Long,
    motorMix: MotorMix,
    lastInboundMessage: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CockpitPanel.copy(alpha = 0.92f))
            .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Live wire-format string preview: T:420,Y:0,P:-5,R:2,A:1
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = stringResource(R.string.telemetry_packet_label),
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                maxLines = 1,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CockpitAbyss)
                    .border(1.dp, CockpitBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("live_packet_preview"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PacketToken("T:", packet.throttle.toString(), if (packet.armed == 1 && packet.throttle > 0) EmeraldSafe else NeonCyan)
                PacketSep()
                PacketToken("Y:", packet.yaw.toString(), InkPrimary)
                PacketSep()
                PacketToken("P:", packet.pitch.toString(), InkPrimary)
                PacketSep()
                PacketToken("R:", packet.roll.toString(), InkPrimary)
                PacketSep()
                PacketToken("A:", packet.armed.toString(), if (packet.armed == 1) EmeraldSafe else AlertRed)
            }
        }

        // Optional inbound ESP32 message snippet
        if (!lastInboundMessage.isNullOrBlank()) {
            Text(
                text = "RX: $lastInboundMessage",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
        }

        // TX Rate + Packets Sent
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.telemetry_tx_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
                Text(
                    text = "${txRateHz}Hz",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (txRateHz >= 40) EmeraldSafe else if (txRateHz > 0) AmberWarn else InkSecondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.telemetry_packets_sent),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
                Text(
                    text = packetsSent.toString(),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = InkSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Mini Quad-X Commanded Motor Mix preview
        val mixCd = stringResource(R.string.cd_motor_mix_preview)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CockpitAbyss)
                .border(1.dp, CockpitBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .semantics { contentDescription = mixCd },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.telemetry_cmd_mix_label),
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
            )
            QuadMotorMixIndicator(
                mix = motorMix,
                isArmed = packet.armed == 1,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

@Composable
private fun PacketToken(key: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = key,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = InkMuted,
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor,
        )
    }
}

@Composable
private fun PacketSep() {
    Text(
        text = ",",
        fontFamily = JetBrainsMonoFamily,
        fontSize = 11.sp,
        color = InkMuted,
    )
}

@Composable
fun QuadMotorMixIndicator(
    mix: MotorMix,
    isArmed: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val armOffset = minOf(w, h) * 0.30f
        val rotorRadius = minOf(w, h) * 0.17f

        val fl = Offset(cx - armOffset, cy - armOffset)
        val fr = Offset(cx + armOffset, cy - armOffset)
        val rl = Offset(cx - armOffset, cy + armOffset)
        val rr = Offset(cx + armOffset, cy + armOffset)

        // Frame X-arms
        val armColor = if (isArmed) NeonCyan.copy(alpha = 0.65f) else CockpitBorder
        drawLine(armColor, fl, rr, strokeWidth = 2.dp.toPx())
        drawLine(armColor, fr, rl, strokeWidth = 2.dp.toPx())

        // Center body dot
        drawCircle(if (isArmed) EmeraldSafe else InkMuted, radius = 2.5.dp.toPx(), center = Offset(cx, cy))

        fun drawRotor(center: Offset, power: Float) {
            val ringColor = when {
                !isArmed -> CockpitBorder
                power >= 0.85f -> AlertRed
                power >= 0.65f -> AmberWarn
                power > 0.02f -> EmeraldSafe
                else -> NeonCyan.copy(alpha = 0.55f)
            }
            if (isArmed && power > 0.01f) {
                drawCircle(
                    color = ringColor.copy(alpha = (0.15f + power * 0.45f).coerceAtMost(0.6f)),
                    radius = rotorRadius,
                    center = center,
                )
            }
            drawCircle(
                color = ringColor,
                radius = rotorRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        drawRotor(fl, mix.frontLeft)
        drawRotor(fr, mix.frontRight)
        drawRotor(rl, mix.rearLeft)
        drawRotor(rr, mix.rearRight)
    }
}
