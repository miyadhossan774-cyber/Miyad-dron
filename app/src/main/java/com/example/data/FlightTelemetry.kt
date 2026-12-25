package com.example.data

import androidx.compose.runtime.Immutable

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}

enum class FailSafeReason {
    EMERGENCY_STOP,
    FOCUS_LOST,
    BACKGROUNDED,
    DISCONNECTED,
}

@Immutable
data class FlightPacket(
    val throttle: Int = 0, // 0..1000 (0 when disarmed)
    val yaw: Int = 0,      // -100..100
    val pitch: Int = 0,    // -100..100 (includes pitch trim)
    val roll: Int = 0,     // -100..100 (includes roll trim)
    val armed: Int = 0,    // 0 or 1
) {
    fun formatWirePayload(): String =
        "T:$throttle,Y:$yaw,P:$pitch,R:$roll,A:$armed"

    companion object {
        val SafeZero = FlightPacket(0, 0, 0, 0, 0)
    }
}

@Immutable
data class MotorMix(
    val frontLeft: Float = 0f,
    val frontRight: Float = 0f,
    val rearLeft: Float = 0f,
    val rearRight: Float = 0f,
) {
    companion object {
        fun fromPacket(packet: FlightPacket): MotorMix {
            if (packet.armed == 0) return MotorMix()
            val base = packet.throttle / 10f // 0..100
            val p = packet.pitch * 0.25f
            val r = packet.roll * 0.25f
            val y = packet.yaw * 0.2f
            return MotorMix(
                frontLeft = ((base + p + r - y) / 100f).coerceIn(0f, 1f),
                frontRight = ((base + p - r + y) / 100f).coerceIn(0f, 1f),
                rearLeft = ((base - p + r + y) / 100f).coerceIn(0f, 1f),
                rearRight = ((base - p - r - y) / 100f).coerceIn(0f, 1f),
            )
        }
    }
}

@Immutable
data class StatusNotice(
    val message: String,
    val isWarning: Boolean = false,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Immutable
data class FlightUiState(
    val endpointInput: String = DEFAULT_ENDPOINT,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val connectionError: String? = null,
    val isArmed: Boolean = false,
    // Sticky vertical throttle (0..1000) — never auto-centers
    val throttleValue: Int = 0,
    // Auto-centering stick axes (-100..100)
    val yawValue: Int = 0,
    val pitchRawValue: Int = 0,
    val rollRawValue: Int = 0,
    // Fine trim adjustments (-20..20)
    val pitchTrim: Int = 0,
    val rollTrim: Int = 0,
    // Telemetry readouts
    val transmittedPacket: FlightPacket = FlightPacket.SafeZero,
    val txRateHz: Int = 0,
    val packetsSent: Long = 0L,
    val lastInboundMessage: String? = null,
    // Safety / status feedback
    val activeFailSafe: FailSafeReason? = null,
    val statusNotice: StatusNotice? = null,
    val eStopPulseToken: Long = 0L,
    val calPulseToken: Long = 0L,
    val stickResetToken: Long = 0L,
    val bypassPortraitOverlay: Boolean = false,
    val isLandscapeLocked: Boolean = false,
) {
    val throttlePercent: Int
        get() = (throttleValue / 10f).toInt().coerceIn(0, 100)

    val effectivePitch: Int
        get() = (pitchRawValue + pitchTrim).coerceIn(-100, 100)

    val effectiveRoll: Int
        get() = (rollRawValue + rollTrim).coerceIn(-100, 100)

    val wirePreview: String
        get() = transmittedPacket.formatWirePayload()

    val motorMix: MotorMix
        get() = MotorMix.fromPacket(transmittedPacket)

    companion object {
        const val DEFAULT_ENDPOINT = "192.168.4.1:81"
        const val MIN_TRIM = -20
        const val MAX_TRIM = 20
        const val MAX_THROTTLE = 1000
    }
}
