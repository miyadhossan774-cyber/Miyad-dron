package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FlightUiState
import com.example.ui.theme.CockpitAbyss
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitBorderBright
import com.example.ui.theme.CockpitPanel
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import kotlin.math.abs

@Composable
fun TrimClusterPanel(
    pitchTrim: Int,
    rollTrim: Int,
    onAdjustPitchTrim: (Int) -> Unit,
    onAdjustRollTrim: (Int) -> Unit,
    onResetTrims: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CockpitPanel.copy(alpha = 0.88f))
            .border(1.dp, CockpitBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TrimRow(
            label = stringResource(R.string.trim_pitch_label),
            value = pitchTrim,
            decrementTag = "pitch_trim_minus",
            incrementTag = "pitch_trim_plus",
            onDecrement = { onAdjustPitchTrim(-1) },
            onIncrement = { onAdjustPitchTrim(1) },
        )
        TrimRow(
            label = stringResource(R.string.trim_roll_label),
            value = rollTrim,
            decrementTag = "roll_trim_minus",
            incrementTag = "roll_trim_plus",
            onDecrement = { onAdjustRollTrim(-1) },
            onIncrement = { onAdjustRollTrim(1) },
        )

        if (pitchTrim != 0 || rollTrim != 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CockpitAbyss)
                    .border(1.dp, CockpitBorderBright, RoundedCornerShape(8.dp))
                    .clickable(onClick = onResetTrims)
                    .testTag("reset_trims_button")
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.trim_reset),
                    tint = NeonCyan,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "ZERO TRIMS",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
            }
        }
    }
}

@Composable
private fun TrimRow(
    label: String,
    value: Int,
    decrementTag: String,
    incrementTag: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val formatted = if (value > 0) "+$value" else value.toString()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
            )
            Text(
                text = formatted,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (value == 0) InkMuted else NeonCyan,
            )
        }

        // Unsized M3 IconButton guarantees full 48dp touch targets around crisp 22dp visuals.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDecrement()
                },
                enabled = value > FlightUiState.MIN_TRIM,
                modifier = Modifier.testTag(decrementTag),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CockpitAbyss)
                        .border(1.dp, CockpitBorderBright, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.trim_decrement),
                        tint = if (value > FlightUiState.MIN_TRIM) InkPrimary else InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Trim bias bar indicator (-20..+20)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .padding(horizontal = 2.dp),
            ) {
                val midX = size.width / 2f
                drawRoundRect(
                    color = CockpitAbyss,
                    size = size,
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
                drawLine(
                    color = CockpitBorderBright,
                    start = Offset(midX, 0f),
                    end = Offset(midX, size.height),
                    strokeWidth = 1.5.dp.toPx(),
                )
                if (value != 0) {
                    val frac = abs(value) / FlightUiState.MAX_TRIM.toFloat()
                    val barW = (size.width / 2f) * frac
                    val startX = if (value > 0) midX else midX - barW
                    drawRoundRect(
                        color = NeonCyan,
                        topLeft = Offset(startX, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                }
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onIncrement()
                },
                enabled = value < FlightUiState.MAX_TRIM,
                modifier = Modifier.testTag(incrementTag),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CockpitAbyss)
                        .border(1.dp, CockpitBorderBright, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.trim_increment),
                        tint = if (value < FlightUiState.MAX_TRIM) InkPrimary else InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
