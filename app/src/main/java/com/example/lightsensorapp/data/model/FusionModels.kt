package com.example.lightsensorapp.data.model

enum class SparklineOverlay(val label: String) {
    NONE("Lux Only"),
    MOTION("Motion"),
    TILT("Tilt Angle"),
    TEMP("Temp °C")
}

enum class StabilityStatus(val label: String) {
    CALIBRATING("Calibrating"),
    STEADY("Steady Light"),
    AMBIENT_FLICKER("Ambient Flicker"),
    MOTION_INDUCED("Motion-Induced")
}

enum class ThermalRiskLevel(val label: String) {
    NORMAL("Normal"),
    ELEVATED("Elevated"),
    HIGH("High Thermal Risk")
}

data class OrientationState(
    val pitchDeg: Float? = null,
    val rollDeg: Float? = null,
    val azimuthDeg: Float? = null,
    val postureLabel: String = "Unknown",
    val compassLabel: String = "--"
)

data class StabilityMetrics(
    val status: StabilityStatus = StabilityStatus.CALIBRATING,
    val flickerIndex: Int = 0, // 0..100
    val motionScore: Float? = null, // 0..100 normalized
    val detail: String = "Collecting samples..."
)

data class ThermalState(
    val batteryTempC: Float? = null,
    val environmentLabel: String = "Unknown",
    val riskLevel: ThermalRiskLevel = ThermalRiskLevel.NORMAL,
    val highLuxDurationSec: Int = 0
)

data class SensorCapabilities(
    val hasLight: Boolean = false,
    val hasProximity: Boolean = false,
    val hasOrientation: Boolean = false,
    val hasCompass: Boolean = false,
    val hasMotion: Boolean = false,
    val orientationSource: String = "Unavailable",
    val motionSource: String = "Unavailable"
)

data class FusionSnapshot(
    val proximityCovered: Boolean = false,
    val proximityDistanceCm: Float? = null,
    val orientation: OrientationState = OrientationState(),
    val motionScore: Float? = null,
    val batteryTempC: Float? = null,
    val environmentLabel: String = "Unknown",
    val capabilities: SensorCapabilities = SensorCapabilities()
)
