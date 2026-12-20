package com.example.lightsensorapp.util

import com.example.lightsensorapp.data.model.SamplingMode
import kotlin.math.abs

/**
 * Shared sampling cadence helper used by both foreground ViewModel and foreground Service.
 * - [SamplingMode.STRICT_1S]: Always logs every 1,000 ms.
 * - [SamplingMode.ADAPTIVE_ECO]: Logs every 1,000 ms when calibrated lux shifts by >5% or
 *   motion exceeds threshold; throttles to 10,000 ms while both light and phone stay static.
 */
class SamplingPolicy {
    private var lastSavedLux: Float? = null

    fun reset() {
        lastSavedLux = null
    }

    fun shouldWakeEarly(
        mode: SamplingMode,
        currentLux: Float,
        motionScore: Float?
    ): Boolean {
        if (mode != SamplingMode.ADAPTIVE_ECO) return false
        return isDynamic(currentLux, motionScore)
    }

    fun nextTargetIntervalMs(
        mode: SamplingMode,
        currentLux: Float,
        motionScore: Float?
    ): Long {
        if (mode == SamplingMode.STRICT_1S) return STRICT_INTERVAL_MS
        return if (isDynamic(currentLux, motionScore)) STRICT_INTERVAL_MS else ECO_INTERVAL_MS
    }

    fun markSaved(lux: Float) {
        lastSavedLux = lux
    }

    private fun isDynamic(currentLux: Float, motionScore: Float?): Boolean {
        val prev = lastSavedLux ?: return true
        val baseline = prev.coerceAtLeast(MIN_RELATIVE_LUX_FLOOR)
        val relativeDelta = abs(currentLux - prev) / baseline
        val luxChanged = relativeDelta > LUX_CHANGE_THRESHOLD
        val moving = motionScore != null && motionScore >= MOTION_ACTIVE_THRESHOLD
        return luxChanged || moving
    }

    companion object {
        const val STRICT_INTERVAL_MS = 1_000L
        const val ECO_INTERVAL_MS = 10_000L
        const val LUX_CHANGE_THRESHOLD = 0.05f // >5%
        const val MOTION_ACTIVE_THRESHOLD = 12f // normalized 0..100
        private const val MIN_RELATIVE_LUX_FLOOR = 5f
    }
}
