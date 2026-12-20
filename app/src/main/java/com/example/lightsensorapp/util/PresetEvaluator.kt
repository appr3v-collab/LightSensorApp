package com.example.lightsensorapp.util

import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.OrientationState
import com.example.lightsensorapp.data.model.PresetEvaluation
import com.example.lightsensorapp.data.model.PresetProfile
import com.example.lightsensorapp.data.model.PresetStatus
import com.example.lightsensorapp.data.model.StabilityMetrics
import com.example.lightsensorapp.data.model.StabilityStatus
import com.example.lightsensorapp.data.model.ThermalRiskLevel
import com.example.lightsensorapp.data.model.ThermalState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log2

object PresetEvaluator {

    // Standard photography calibration constant: EV100 = log2(lux / 2.5)
    private const val LUX_TO_EV100_DIVISOR = 2.5

    fun calculateEv100(lux: Float): Float? {
        if (lux <= 0f || lux.isNaN() || !lux.isFinite()) return null
        return log2(lux.toDouble() / LUX_TO_EV100_DIVISOR).toFloat()
    }

    fun evaluate(
        profile: PresetProfile,
        hasReading: Boolean,
        lux: Float,
        isCovered: Boolean,
        orientation: OrientationState,
        stability: StabilityMetrics,
        thermal: ThermalState,
        peakDirectional: LightReading?,
        locale: Locale = Locale.getDefault()
    ): PresetEvaluation {
        if (!hasReading) {
            return PresetEvaluation(
                profile = profile,
                status = PresetStatus.ADJUST,
                headline = "Waiting for live light sensor reading...",
                keyMetric = "-- lux",
                tips = listOf("Keep the light sensor uncovered to begin evaluation.")
            )
        }

        return when (profile) {
            PresetProfile.WORKSPACE -> evaluateWorkspace(lux, isCovered, orientation, stability, locale)
            PresetProfile.PLANT -> evaluatePlant(lux, isCovered, orientation, peakDirectional, locale)
            PresetProfile.PHOTOGRAPHY -> evaluatePhotography(lux, isCovered, orientation, stability, locale)
            PresetProfile.OUTDOOR_HEAT -> evaluateOutdoorHeat(lux, isCovered, thermal, locale)
        }
    }

    private fun evaluateWorkspace(
        lux: Float,
        isCovered: Boolean,
        orientation: OrientationState,
        stability: StabilityMetrics,
        locale: Locale
    ): PresetEvaluation {
        if (isCovered) {
            return PresetEvaluation(
                profile = PresetProfile.WORKSPACE,
                status = PresetStatus.WARNING,
                headline = "Sensor obstructed — cannot measure desk lighting",
                keyMetric = "Covered",
                tips = listOf("Uncover the top bezel / proximity area and place the phone face-up on your desk.")
            )
        }

        val tips = mutableListOf<String>()
        val hasGlareRisk = orientation.pitchDeg?.let { abs(it) in 20f..65f } == true
        val hasFlicker = stability.status == StabilityStatus.AMBIENT_FLICKER && stability.flickerIndex >= 30

        val status = when {
            hasFlicker || lux < 150f || lux > 1_000f -> PresetStatus.WARNING
            lux !in 300f..500f || hasGlareRisk -> PresetStatus.ADJUST
            else -> PresetStatus.PASS
        }

        when {
            lux < 150f -> tips += "Too dim for sustained reading — add a desk lamp to reach 300–500 lux."
            lux < 300f -> tips += "Slightly dim (${String.format(locale, "%.0f", lux)} lx). Move closer to a window or raise desk lighting."
            lux > 1_000f -> tips += "Overly bright (${String.format(locale, "%.0f", lux)} lx) — may cause fatigue. Draw blinds or dim overhead lights."
            lux > 500f -> tips += "Slightly bright (${String.format(locale, "%.0f", lux)} lx). Ideal desk comfort is 300–500 lux."
            else -> tips += "Desk brightness is right in the ideal 300–500 lux eye-comfort zone."
        }

        if (hasGlareRisk) {
            tips += "Screen tilt (${String.format(locale, "%.0f°", orientation.pitchDeg ?: 0f)}) can catch overhead glare — angle slightly away from light sources."
        }
        if (hasFlicker) {
            tips += "Stationary flicker detected (${stability.flickerIndex}/100) — check LED dimmers or failing bulbs to reduce eye strain."
        }

        val headline = when (status) {
            PresetStatus.PASS -> "Optimal workspace lighting & comfort"
            PresetStatus.ADJUST -> "Lighting or tilt needs a minor tweak"
            PresetStatus.WARNING -> if (hasFlicker) "Eye-strain flicker detected" else "Desk lighting far outside 300–500 lux"
        }

        return PresetEvaluation(
            profile = PresetProfile.WORKSPACE,
            status = status,
            headline = headline,
            keyMetric = String.format(locale, "%.0f lx • Target 300–500", lux),
            tips = tips
        )
    }

    private fun evaluatePlant(
        lux: Float,
        isCovered: Boolean,
        orientation: OrientationState,
        peakDirectional: LightReading?,
        locale: Locale
    ): PresetEvaluation {
        if (isCovered) {
            return PresetEvaluation(
                profile = PresetProfile.PLANT,
                status = PresetStatus.WARNING,
                headline = "Proximity obstruction blocking light!",
                keyMetric = "Obstructed",
                tips = listOf(
                    "Remove hands, leaves, or curtains blocking the sensor.",
                    "Place the phone flat at leaf height facing the window or grow-light."
                )
            )
        }

        val zone = when {
            lux < 500f -> "Very Low (Too Dark)"
            lux < 2_000f -> "Low-Light Zone"
            lux < 10_000f -> "Medium / Bright Indirect"
            else -> "High / Direct Sun"
        }

        val tips = mutableListOf<String>()
        val status = when {
            lux < 500f -> {
                tips += "Below minimum for most houseplants — add a grow-light or move closer to a window."
                PresetStatus.WARNING
            }
            lux < 2_000f -> {
                tips += "Suitable for low-light plants (pothos, snake plant, ZZ plant)."
                PresetStatus.ADJUST
            }
            else -> {
                tips += "Great intensity for tropical foliage, herbs, or flowering window spots."
                PresetStatus.PASS
            }
        }

        val liveHeading = if (orientation.azimuthDeg != null) {
            "${orientation.compassLabel} (${String.format(locale, "%.0f°", orientation.azimuthDeg)})"
        } else {
            "Compass unavailable"
        }
        tips += "Current facing: $liveHeading (${orientation.postureLabel})."

        if (peakDirectional != null) {
            val peakCompass = FusionAnalytics.azimuthToCompass(peakDirectional.azimuthDeg)
            tips += String.format(
                locale,
                "Peak recorded spot: %.0f lx facing %s.",
                peakDirectional.lux,
                peakCompass
            )
        }

        val headline = when (status) {
            PresetStatus.PASS -> "Strong plant light exposure"
            PresetStatus.ADJUST -> "Low-light plant zone only"
            PresetStatus.WARNING -> "Insufficient light for healthy growth"
        }

        return PresetEvaluation(
            profile = PresetProfile.PLANT,
            status = status,
            headline = headline,
            keyMetric = "$zone • ${String.format(locale, "%.0f", lux)} lx",
            tips = tips
        )
    }

    private fun evaluatePhotography(
        lux: Float,
        isCovered: Boolean,
        orientation: OrientationState,
        stability: StabilityMetrics,
        locale: Locale
    ): PresetEvaluation {
        if (isCovered) {
            return PresetEvaluation(
                profile = PresetProfile.PHOTOGRAPHY,
                status = PresetStatus.WARNING,
                headline = "Sensor covered — exposure reading invalid",
                keyMetric = "EV --",
                tips = listOf("Point the uncovered light sensor toward your subject's lighting.")
            )
        }

        val ev100 = calculateEv100(lux)
        val evText = ev100?.let { String.format(locale, "EV %.1f", it) } ?: "EV --"
        val isUnstable = stability.status == StabilityStatus.AMBIENT_FLICKER && stability.flickerIndex >= 25
        val isMovingShift = stability.status == StabilityStatus.MOTION_INDUCED

        val tips = mutableListOf<String>()
        val status = when {
            isUnstable || lux < 30f -> PresetStatus.WARNING
            isMovingShift || lux < 150f -> PresetStatus.ADJUST
            else -> PresetStatus.PASS
        }

        when {
            ev100 == null || lux < 30f -> tips += "Very low light ($evText @ ISO 100) — use tripod, wider aperture, or raise ISO."
            ev100 < 7f -> tips += "Indoor exposure ($evText @ ISO 100) — open aperture or add fill light to minimize noise."
            ev100 < 12f -> tips += "Balanced shade/overcast exposure ($evText @ ISO 100)."
            else -> tips += "Bright daylight ($evText @ ISO 100) — watch highlights or use an ND filter for video."
        }

        val pitchStr = orientation.pitchDeg?.let { String.format(locale, "%.0f°", it) } ?: "--"
        val dirStr = if (orientation.azimuthDeg != null) {
            "${orientation.compassLabel} (${String.format(locale, "%.0f°", orientation.azimuthDeg)})"
        } else {
            orientation.postureLabel
        }
        tips += "Light direction: $dirStr • Tilt: $pitchStr."

        if (isUnstable) {
            tips += "Rapid flicker (${stability.flickerIndex}/100) may cause auto-exposure hunting & banding — lock shutter speed."
        } else if (isMovingShift) {
            tips += "Changing light during movement — lock AE/AF before panning or walking shots."
        }

        val headline = when (status) {
            PresetStatus.PASS -> "Stable exposure conditions"
            PresetStatus.ADJUST -> if (isMovingShift) "Motion shifting exposure" else "Low light — consider higher ISO"
            PresetStatus.WARNING -> if (isUnstable) "Unstable light — AE hunting risk" else "Very dark scene"
        }

        return PresetEvaluation(
            profile = PresetProfile.PHOTOGRAPHY,
            status = status,
            headline = headline,
            keyMetric = "$evText @ ISO 100 • ${String.format(locale, "%.0f", lux)} lx",
            tips = tips
        )
    }

    private fun evaluateOutdoorHeat(
        lux: Float,
        isCovered: Boolean,
        thermal: ThermalState,
        locale: Locale
    ): PresetEvaluation {
        val tempStr = thermal.batteryTempC?.let { String.format(locale, "%.1f°C", it) } ?: "Temp N/A"
        val tips = mutableListOf<String>()

        if (isCovered) {
            return PresetEvaluation(
                profile = PresetProfile.OUTDOOR_HEAT,
                status = PresetStatus.ADJUST,
                headline = "Sensor covered — sunlight intensity hidden",
                keyMetric = tempStr,
                tips = listOf("Battery is $tempStr. Uncover the sensor to assess direct sunlight exposure.")
            )
        }

        val isHot = thermal.batteryTempC != null && thermal.batteryTempC > FusionAnalytics.HIGH_TEMP_C
        val isDirectSun = lux > FusionAnalytics.DIRECT_SUN_LUX

        val status = when {
            thermal.riskLevel == ThermalRiskLevel.HIGH || (isDirectSun && isHot) -> PresetStatus.WARNING
            thermal.riskLevel == ThermalRiskLevel.ELEVATED || isDirectSun || isHot -> PresetStatus.ADJUST
            else -> PresetStatus.PASS
        }

        when {
            isDirectSun && isHot -> {
                tips += "High sun (${String.format(locale, "%.0f", lux)} lx) + hot battery ($tempStr) — move to shade immediately."
                tips += "Lower screen brightness or pause recording to avoid thermal throttling."
            }
            isDirectSun -> {
                tips += "Direct sunlight (>10,000 lx) detected. Monitor battery temp ($tempStr) and consider shade during extended use."
                if (thermal.highLuxDurationSec > 0) {
                    tips += "Sustained high lux: ${thermal.highLuxDurationSec}s."
                }
            }
            isHot -> {
                tips += "Battery temperature elevated ($tempStr) even without direct sun — reduce screen brightness or heavy tasks."
            }
            else -> {
                tips += "Safe outdoor/thermal conditions ($tempStr, ${thermal.environmentLabel})."
            }
        }

        val headline = when (status) {
            PresetStatus.PASS -> "Cool & safe thermal conditions"
            PresetStatus.ADJUST -> if (isDirectSun) "Bright direct sun — watch heat" else "Elevated battery temperature"
            PresetStatus.WARNING -> "Heat safety warning — seek shade"
        }

        return PresetEvaluation(
            profile = PresetProfile.OUTDOOR_HEAT,
            status = status,
            headline = headline,
            keyMetric = "${String.format(locale, "%.0f", lux)} lx • $tempStr",
            tips = tips
        )
    }
}
