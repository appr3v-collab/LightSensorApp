package com.example.lightsensorapp.util

import com.example.lightsensorapp.data.model.StabilityMetrics
import com.example.lightsensorapp.data.model.StabilityStatus
import com.example.lightsensorapp.data.model.ThermalRiskLevel
import kotlin.math.abs
import kotlin.math.sqrt

object FusionAnalytics {

    const val DIRECT_SUN_LUX = 10_000f
    const val HIGH_TEMP_C = 38.0f
    const val SUSTAINED_HIGH_LUX_SEC = 10

    const val ENV_COVERED = "Sensor Covered"
    const val ENV_DIM_INDOOR = "Dim Indoor"
    const val ENV_INDOOR = "Indoor / Soft"
    const val ENV_BRIGHT_OFFICE = "Bright Office"
    const val ENV_OVERCAST_OUTDOOR = "Overcast Outdoor"
    const val ENV_DIRECT_SUN = "Direct Sunlight"

    fun classifyEnvironment(lux: Float, isCovered: Boolean): String {
        if (isCovered) return ENV_COVERED
        return when {
            lux < 50f -> ENV_DIM_INDOOR
            lux < 500f -> ENV_INDOOR
            lux < 1_000f -> ENV_BRIGHT_OFFICE
            lux < DIRECT_SUN_LUX -> ENV_OVERCAST_OUTDOOR
            else -> ENV_DIRECT_SUN
        }
    }

    fun evaluateThermalRisk(
        lux: Float,
        batteryTempC: Float?,
        isCovered: Boolean,
        highLuxDurationSec: Int
    ): ThermalRiskLevel {
        val highLux = !isCovered && lux > DIRECT_SUN_LUX
        val highTemp = batteryTempC != null && batteryTempC > HIGH_TEMP_C
        return when {
            highLux && highTemp && highLuxDurationSec >= SUSTAINED_HIGH_LUX_SEC -> ThermalRiskLevel.HIGH
            highLux && highTemp -> ThermalRiskLevel.ELEVATED
            highLux && highLuxDurationSec >= SUSTAINED_HIGH_LUX_SEC -> ThermalRiskLevel.ELEVATED
            highTemp -> ThermalRiskLevel.ELEVATED
            else -> ThermalRiskLevel.NORMAL
        }
    }

    fun classifyPosture(pitchDeg: Float, rollDeg: Float): String {
        val absPitch = abs(pitchDeg)
        val absRoll = abs(rollDeg)
        return when {
            absPitch < 25f && absRoll < 25f -> "Flat Face-Up"
            absPitch < 25f && absRoll > 155f -> "Flat Face-Down"
            absPitch >= 55f || absRoll in 55f..125f -> "Upright"
            else -> "Tilted"
        }
    }

    fun azimuthToCompass(azimuthDeg: Float?): String {
        if (azimuthDeg == null || azimuthDeg.isNaN() || !azimuthDeg.isFinite()) return "--"
        val normalized = ((azimuthDeg % 360f) + 360f) % 360f
        val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = (((normalized + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return directions[index]
    }

    /**
     * Converts linear acceleration magnitude (m/s^2) into a 0..100 normalized motion score.
     * ~0 = stationary, ~10-15 = gentle handling, ~35-60 = walking, 100 = vigorous shake.
     */
    fun accelerationToMotionScore(magnitudeMs2: Float): Float {
        if (magnitudeMs2.isNaN() || !magnitudeMs2.isFinite()) return 0f
        // Ignore tiny MEMS noise floor below 0.15 m/s^2.
        val cleaned = (magnitudeMs2 - 0.15f).coerceAtLeast(0f)
        return ((cleaned / 3.85f) * 100f).coerceIn(0f, 100f)
    }

    data class LuxMotionSample(
        val timestampMs: Long,
        val lux: Float,
        val motionScore: Float?
    )

    fun evaluateStability(
        samples: List<LuxMotionSample>,
        currentMotionScore: Float?,
        hasMotionSensor: Boolean
    ): StabilityMetrics {
        if (samples.size < 2) {
            return StabilityMetrics(
                status = StabilityStatus.CALIBRATING,
                flickerIndex = 0,
                motionScore = currentMotionScore,
                detail = "Collecting samples..."
            )
        }

        val luxValues = samples.map { it.lux }
        val meanLux = luxValues.average().toFloat()
        val variance = luxValues.map { (it - meanLux) * (it - meanLux) }.average().toFloat()
        val stdDev = sqrt(variance.coerceAtLeast(0f))
        val cv = if (meanLux > 5f) stdDev / meanLux else 0f

        // Compute average step-to-step relative fluctuation for flicker sensitivity.
        val avgDelta = samples.zipWithNext { a, b -> abs(b.lux - a.lux) }.average().toFloat()
        val relDelta = if (meanLux > 5f) avgDelta / meanLux else 0f

        val motionValues = samples.mapNotNull { it.motionScore }
        val avgMotion = when {
            motionValues.isNotEmpty() -> motionValues.average().toFloat()
            currentMotionScore != null -> currentMotionScore
            else -> 0f
        }

        val rawInstability = ((maxOf(cv, relDelta) * 180f).coerceIn(0f, 100f)).toInt()
        val isMoving = hasMotionSensor && avgMotion >= 12f
        val isLuxFluctuating = stdDev >= 4f && (cv >= 0.05f || relDelta >= 0.06f)

        return when {
            !isLuxFluctuating -> StabilityMetrics(
                status = StabilityStatus.STEADY,
                flickerIndex = rawInstability.coerceAtMost(20),
                motionScore = currentMotionScore,
                detail = if (isMoving) "Stable ambient light despite motion" else "Consistent ambient light"
            )
            isMoving -> {
                // Discount flicker score when movement explains the lux shifts.
                val discounted = (rawInstability * 0.35f).toInt().coerceIn(5, 45)
                StabilityMetrics(
                    status = StabilityStatus.MOTION_INDUCED,
                    flickerIndex = discounted,
                    motionScore = currentMotionScore,
                    detail = "Device moving — light shifts likely caused by movement"
                )
            }
            else -> {
                val flicker = rawInstability.coerceIn(25, 100)
                StabilityMetrics(
                    status = StabilityStatus.AMBIENT_FLICKER,
                    flickerIndex = flicker,
                    motionScore = currentMotionScore,
                    detail = if (hasMotionSensor) {
                        "Phone stationary — true ambient light instability"
                    } else {
                        "Light fluctuating (motion sensor unavailable)"
                    }
                )
            }
        }
    }
}
