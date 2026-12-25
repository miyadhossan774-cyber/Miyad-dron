package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CockpitAbyss
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitPanel
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.InkInverse
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianSlate

/**
 * Clean rotate-device overlay displayed whenever the device is held in Portrait orientation.
 * Provides a direct action to rotate to Landscape plus a subtle fallback option for previewing.
 */
@Composable
fun PortraitRotateOverlay(
    onRequestLandscape: () -> Unit,
    onBypassPortrait: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "rotatePhone")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = -90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "angle",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xF00B1526), ObsidianSlate),
                ),
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CockpitPanel.copy(alpha = 0.94f))
                .border(1.2.dp, CockpitBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Animated phone rotation emblem
            Canvas(modifier = Modifier.size(110.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonCyan.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = size.minDimension * 0.52f,
                    ),
                    radius = size.minDimension * 0.52f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = CockpitBorder,
                    radius = size.minDimension * 0.42f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )

                rotate(degrees = angle, pivot = Offset(cx, cy)) {
                    val phoneW = 38.dp.toPx()
                    val phoneH = 68.dp.toPx()
                    val topLeft = Offset(cx - phoneW / 2f, cy - phoneH / 2f)
                    drawRoundRect(
                        color = CockpitAbyss,
                        topLeft = topLeft,
                        size = Size(phoneW, phoneH),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                    )
                    drawRoundRect(
                        color = NeonCyan,
                        topLeft = topLeft,
                        size = Size(phoneW, phoneH),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    // Tiny cockpit indicator line on screen
                    drawCircle(
                        color = EmeraldSafe,
                        radius = 3.dp.toPx(),
                        center = Offset(cx, cy - 12.dp.toPx()),
                    )
                    drawLine(
                        color = NeonCyan.copy(alpha = 0.6f),
                        start = Offset(cx - 10.dp.toPx(), cy + 6.dp.toPx()),
                        end = Offset(cx + 10.dp.toPx(), cy + 6.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.portrait_title),
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.portrait_message),
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onRequestLandscape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = InkInverse,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("rotate_landscape_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.portrait_rotate_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = onBypassPortrait,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("bypass_portrait_button"),
            ) {
                Text(
                    text = stringResource(R.string.portrait_bypass_button),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                )
            }
        }
    }
}
