package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CockpitAbyss
import com.example.ui.theme.CockpitBorder
import com.example.ui.theme.CockpitBorderBright
import com.example.ui.theme.CockpitPanel
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Multi-touch virtual gimbal joystick built on Compose Canvas + low-level pointer tracking
 * so both thumbs can operate simultaneously without cross-pointer cancellation.
 *
 * When [stickyVertical] is true (Left stick: Throttle/Yaw):
 * - Vertical Y maps to 0f (bottom) .. 1f (top) and NEVER auto-centers on release.
 * - Horizontal X maps to -1f..1f and smoothly springs back to 0f on release.
 *
 * When [stickyVertical] is false (Right stick: Pitch/Roll):
 * - Both axes map to -1f..1f and smoothly spring back to 0f on release.
 */
@Composable
fun VirtualJoystickPad(
    title: String,
    subtitle: String,
    stickyVertical: Boolean,
    accentColor: Color,
    isArmed: Boolean,
    resetToken: Long,
    onValueChanged: (xNorm: Float, yNorm: Float) -> Unit,
    testTag: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val currentCallback by rememberUpdatedState(onValueChanged)

    val xAnim = remember { Animatable(0f) }
    val yAnim = remember { Animatable(if (stickyVertical) 0f else 0f) }
    var isPressed by remember { mutableStateOf(false) }
    var springJobX by remember { mutableStateOf<Job?>(null) }
    var springJobY by remember { mutableStateOf<Job?>(null) }

    // Hard reset triggered by Emergency Stop, Disarm, Fail-Safe, or Zero Throttle.
    LaunchedEffect(resetToken) {
        if (resetToken == 0L) return@LaunchedEffect
        springJobX?.cancel()
        springJobY?.cancel()
        isPressed = false
        xAnim.snapTo(0f)
        yAnim.snapTo(0f)
        currentCallback(0f, 0f)
    }

    val panelShape = RoundedCornerShape(18.dp)
    val borderColor = when {
        isPressed && isArmed -> EmeraldSafe
        isPressed -> accentColor
        isArmed -> accentColor.copy(alpha = 0.55f)
        else -> CockpitBorder
    }

    Column(
        modifier = modifier
            .clip(panelShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(CockpitPanel.copy(alpha = 0.92f), CockpitAbyss.copy(alpha = 0.96f))
                )
            )
            .border(1.2.dp, borderColor, panelShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isPressed) accentColor else InkPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (stickyVertical) EmeraldSafe.copy(alpha = 0.9f) else InkMuted,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                .testTag(testTag)
                .semantics { contentDescription = contentDescriptionText }
                .pointerInput(stickyVertical) {
                    val paddingPx = 26.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isPressed = true
                        springJobX?.cancel()
                        springJobY?.cancel()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val maxRadiusX = (centerX - paddingPx).coerceAtLeast(16f)
                        val maxRadiusY = (centerY - paddingPx).coerceAtLeast(16f)

                        fun applyPosition(pos: Offset) {
                            if (stickyVertical) {
                                // Square/gimbal range lets throttle reach full 0..1000 even while yawing.
                                val nx = ((pos.x - centerX) / maxRadiusX).coerceIn(-1f, 1f)
                                val bottomY = centerY + maxRadiusY
                                val topY = centerY - maxRadiusY
                                val ny = ((bottomY - pos.y) / (bottomY - topY)).coerceIn(0f, 1f)
                                scope.launch {
                                    xAnim.snapTo(nx)
                                    yAnim.snapTo(ny)
                                }
                                currentCallback(nx, ny)
                            } else {
                                // Circular gimbal keeps Pitch/Roll radial travel uniform.
                                val dx = (pos.x - centerX) / maxRadiusX
                                val dy = (centerY - pos.y) / maxRadiusY
                                val dist = hypot(dx, dy)
                                val nx = if (dist > 1f) dx / dist else dx
                                val ny = if (dist > 1f) dy / dist else dy
                                scope.launch {
                                    xAnim.snapTo(nx)
                                    yAnim.snapTo(ny)
                                }
                                currentCallback(nx, ny)
                            }
                        }

                        applyPosition(down.position)

                        val activePointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                break
                            }
                            if (tracked.position != tracked.previousPosition) {
                                tracked.consume()
                                applyPosition(tracked.position)
                            }
                        }

                        isPressed = false

                        // Smoothly auto-center horizontal axis (Yaw or Roll) to 0.
                        springJobX = scope.launch {
                            xAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.65f,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            ) {
                                currentCallback(value, yAnim.value)
                            }
                            currentCallback(0f, yAnim.value)
                        }

                        // Only auto-center vertical axis for Pitch/Roll; Throttle MUST stay sticky!
                        if (!stickyVertical) {
                            springJobY = scope.launch {
                                yAnim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.65f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                ) {
                                    currentCallback(xAnim.value, value)
                                }
                                currentCallback(xAnim.value, 0f)
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val stickColor = if (isArmed) EmeraldSafe else accentColor
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padPx = 26.dp.toPx()
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = (cx - padPx).coerceAtLeast(16f)
                val ry = (cy - padPx).coerceAtLeast(16f)
                val minR = minOf(rx, ry)

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))

                if (stickyVertical) {
                    // Rounded rectangular throttle+yaw flight well
                    val wellRectSize = Size(rx * 2f, ry * 2f)
                    val wellTopLeft = Offset(cx - rx, cy - ry)
                    drawRoundRect(
                        color = Color(0xFF060B12),
                        topLeft = wellTopLeft,
                        size = wellRectSize,
                        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    )
                    drawRoundRect(
                        color = CockpitBorderBright.copy(alpha = 0.55f),
                        topLeft = wellTopLeft,
                        size = wellRectSize,
                        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx()),
                    )

                    // Horizontal throttle detent notches (0%, 25%, 50%, 75%, 100%)
                    for (i in 0..4) {
                        val frac = i / 4f
                        val yLine = (cy + ry) - (frac * ry * 2f)
                        drawLine(
                            color = if (i == 2) stickColor.copy(alpha = 0.35f) else CockpitBorder.copy(alpha = 0.5f),
                            start = Offset(cx - rx + 10.dp.toPx(), yLine),
                            end = Offset(cx + rx - 10.dp.toPx(), yLine),
                            strokeWidth = if (i == 2) 1.5.dp.toPx() else 1.dp.toPx(),
                            pathEffect = if (i == 0 || i == 4) null else dashEffect,
                        )
                    }

                    // Center vertical yaw axis guide
                    drawLine(
                        color = stickColor.copy(alpha = 0.32f),
                        start = Offset(cx, cy - ry + 6.dp.toPx()),
                        end = Offset(cx, cy + ry - 6.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx(),
                    )

                    // Active throttle highlight fill below thumb level
                    val thumbY = (cy + ry) - (yAnim.value * ry * 2f)
                    val fillHeight = (cy + ry) - thumbY
                    if (fillHeight > 2f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(stickColor.copy(alpha = 0.22f), stickColor.copy(alpha = 0.04f)),
                                startY = thumbY,
                                endY = cy + ry,
                            ),
                            topLeft = Offset(cx - rx + 2.dp.toPx(), thumbY),
                            size = Size(rx * 2f - 4.dp.toPx(), fillHeight),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                        )
                    }
                } else {
                    // Circular avionics pitch+roll gimbal well
                    drawCircle(
                        color = Color(0xFF060B12),
                        radius = minR,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = CockpitBorderBright.copy(alpha = 0.6f),
                        radius = minR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    drawCircle(
                        color = CockpitBorder.copy(alpha = 0.55f),
                        radius = minR * 0.66f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect),
                    )
                    drawCircle(
                        color = stickColor.copy(alpha = 0.28f),
                        radius = minR * 0.33f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    // Crosshairs
                    drawLine(
                        color = stickColor.copy(alpha = 0.35f),
                        start = Offset(cx - minR, cy),
                        end = Offset(cx + minR, cy),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = stickColor.copy(alpha = 0.35f),
                        start = Offset(cx, cy - minR),
                        end = Offset(cx, cy + minR),
                        strokeWidth = 1.dp.toPx(),
                    )
                    // Center target pip
                    drawCircle(
                        color = stickColor.copy(alpha = 0.5f),
                        radius = 3.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                }

                // Thumb puck screen coordinates
                val puckX = if (stickyVertical) cx + xAnim.value * rx else cx + xAnim.value * minR
                val puckY = if (stickyVertical) {
                    (cy + ry) - (yAnim.value * ry * 2f)
                } else {
                    cy - yAnim.value * minR
                }
                val puckCenter = Offset(puckX, puckY)
                val originPoint = if (stickyVertical) Offset(cx, cy + ry) else Offset(cx, cy)

                // Vector tether line
                drawLine(
                    color = stickColor.copy(alpha = if (isPressed) 0.78f else 0.42f),
                    start = if (stickyVertical) Offset(cx, puckY) else originPoint,
                    end = puckCenter,
                    strokeWidth = 2.4.dp.toPx(),
                )

                // Glow halo behind puck
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            stickColor.copy(alpha = if (isPressed) 0.42f else 0.2f),
                            Color.Transparent,
                        ),
                        center = puckCenter,
                        radius = 38.dp.toPx(),
                    ),
                    radius = 38.dp.toPx(),
                    center = puckCenter,
                )

                // Machined thumb puck body
                val puckRadius = if (isPressed) 25.dp.toPx() else 23.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF283C5C), Color(0xFF0E1726)),
                        center = Offset(puckX - 6.dp.toPx(), puckY - 6.dp.toPx()),
                        radius = puckRadius * 1.4f,
                    ),
                    radius = puckRadius,
                    center = puckCenter,
                )
                drawCircle(
                    color = stickColor,
                    radius = puckRadius,
                    center = puckCenter,
                    style = Stroke(width = if (isPressed) 2.5.dp.toPx() else 1.8.dp.toPx()),
                )
                // Inner knurled concentric ring
                drawCircle(
                    color = stickColor.copy(alpha = 0.5f),
                    radius = puckRadius * 0.58f,
                    center = puckCenter,
                    style = Stroke(width = 1.dp.toPx()),
                )
                // Center LED pip
                drawCircle(
                    color = if (isPressed) InkPrimary else stickColor,
                    radius = 4.5.dp.toPx(),
                    center = puckCenter,
                )
            }
        }
    }
}

/**
 * Vertical LED-segmented Throttle percentage gauge (0% - 100%) paired with the Left Joystick.
 * Includes a compact 48dp zero-throttle button for rapid manual cut.
 */
@Composable
fun ThrottleGaugeColumn(
    throttleValue: Int,
    throttlePercent: Int,
    isArmed: Boolean,
    onZeroThrottle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barColor = when {
        !isArmed && throttlePercent > 0 -> AmberWarn
        throttlePercent >= 85 -> AlertRed
        throttlePercent >= 65 -> AmberWarn
        else -> EmeraldSafe
    }

    Column(
        modifier = modifier
            .widthIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CockpitPanel.copy(alpha = 0.9f))
            .border(1.dp, CockpitBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.axis_throttle),
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
        )
        Text(
            text = "$throttlePercent%",
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (throttlePercent > 0) barColor else InkMuted,
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Segmented vertical throttle bar
        Canvas(
            modifier = Modifier
                .weight(1f)
                .width(20.dp)
                .padding(vertical = 2.dp),
        ) {
            val segments = 20
            val gap = 2.5.dp.toPx()
            val segHeight = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            val filledCount = ((throttleValue / 1000f) * segments).toInt().coerceIn(0, segments)

            for (i in 0 until segments) {
                val fromBottom = i
                val topY = size.height - ((fromBottom + 1) * segHeight + fromBottom * gap)
                val isLit = fromBottom < filledCount
                val segColor = when {
                    !isLit -> CockpitBorder.copy(alpha = 0.35f)
                    !isArmed -> AmberWarn.copy(alpha = 0.85f)
                    fromBottom >= 17 -> AlertRed
                    fromBottom >= 13 -> AmberWarn
                    fromBottom >= 8 -> NeonCyan
                    else -> EmeraldSafe
                }
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, segHeight),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = throttleValue.toString().padStart(4, '0'),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            color = InkMuted,
        )

        // Zero-throttle quick button preserving 48dp minimum interactive size
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(if (throttlePercent > 0) AlertRed.copy(alpha = 0.18f) else CockpitAbyss)
                .border(
                    1.dp,
                    if (throttlePercent > 0) AlertRed.copy(alpha = 0.6f) else CockpitBorder,
                    RoundedCornerShape(8.dp),
                )
                .clickable(onClick = onZeroThrottle)
                .testTag("zero_throttle_button")
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "0%",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (throttlePercent > 0) AlertRed else InkMuted,
            )
        }
    }
}
