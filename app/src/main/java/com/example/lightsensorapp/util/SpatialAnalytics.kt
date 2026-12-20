package com.example.lightsensorapp.util

import com.example.lightsensorapp.data.model.LightReading
import java.util.Calendar

data class PolarSector(
    val index: Int,
    val centerAngleDeg: Float,
    val avgLux: Float = 0f,
    val peakLux: Float = 0f,
    val sampleCount: Int = 0
)

data class PolarRadarData(
    val sectors: List<PolarSector>,
    val maxPeakLux: Float = 0f,
    val peakSectorIndex: Int? = null,
    val activeSectorCount: Int = 0,
    val totalSamples: Int = 0
)

data class HourlyExposureBucket(
    val hourStartMs: Long,
    val hourOfDay: Int,
    val avgLux: Float = 0f,
    val luxHours: Float = 0f,
    val sampleCount: Int = 0
)

data class DailyLightSummary(
    val buckets: List<HourlyExposureBucket>,
    val totalLuxHours: Double = 0.0,
    val estimatedDli: Double = 0.0,
    val peakHourOfDay: Int? = null,
    val peakHourAvgLux: Float = 0f,
    val totalSamples: Int = 0,
    val dliZoneLabel: String = "No Data"
)

object SpatialAnalytics {

    const val SECTOR_COUNT = 24
    const val SECTOR_WIDTH_DEG = 360f / SECTOR_COUNT
    const val HOURS_IN_DAY = 24
    const val HOUR_MS = 3_600_000L
    const val DAY_MS = 24L * HOUR_MS

    // Standard sunlight / broad-spectrum conversion: 1 lux ≈ 0.0185 µmol/m²/s (PPFD)
    const val LUX_TO_PPFD_FACTOR = 0.0185
    const val MAX_INTEGRATION_GAP_SEC = 10.0

    fun sectorIndexForAzimuth(azimuthDeg: Float): Int {
        val normalized = ((azimuthDeg % 360f) + 360f) % 360f
        // Shift by half a sector so sector 0 is centered directly on North (0°).
        return (((normalized + SECTOR_WIDTH_DEG / 2f) % 360f) / SECTOR_WIDTH_DEG)
            .toInt()
            .coerceIn(0, SECTOR_COUNT - 1)
    }

    fun computePolarRadar(
        readings: List<LightReading>,
        resetTimestampMs: Long
    ): PolarRadarData {
        val sumLux = DoubleArray(SECTOR_COUNT)
        val peakLux = FloatArray(SECTOR_COUNT)
        val counts = IntArray(SECTOR_COUNT)

        readings.forEach { r ->
            val az = r.azimuthDeg ?: return@forEach
            if (r.proximityCovered || r.timestamp < resetTimestampMs) return@forEach
            if (az.isNaN() || !az.isFinite() || r.lux.isNaN() || !r.lux.isFinite()) return@forEach

            val idx = sectorIndexForAzimuth(az)
            val lux = r.lux.coerceAtLeast(0f)
            sumLux[idx] += lux.toDouble()
            if (lux > peakLux[idx]) peakLux[idx] = lux
            counts[idx] += 1
        }

        var maxPeak = 0f
        var peakIdx: Int? = null
        var activeCount = 0
        var total = 0

        val sectors = (0 until SECTOR_COUNT).map { idx ->
            val count = counts[idx]
            val avg = if (count > 0) (sumLux[idx] / count).toFloat() else 0f
            val peak = peakLux[idx]
            if (count > 0) {
                activeCount += 1
                total += count
                if (peak >= maxPeak) {
                    maxPeak = peak
                    peakIdx = idx
                }
            }
            PolarSector(
                index = idx,
                centerAngleDeg = idx * SECTOR_WIDTH_DEG,
                avgLux = avg,
                peakLux = peak,
                sampleCount = count
            )
        }

        return PolarRadarData(
            sectors = sectors,
            maxPeakLux = maxPeak,
            peakSectorIndex = if (maxPeak > 0f || activeCount > 0) peakIdx else null,
            activeSectorCount = activeCount,
            totalSamples = total
        )
    }

    fun computeDailyLightSummary(
        readings: List<LightReading>,
        nowMs: Long
    ): DailyLightSummary {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentHourStartMs = cal.timeInMillis
        val windowStartMs = currentHourStartMs - (HOURS_IN_DAY - 1) * HOUR_MS

        val valid = readings
            .filter { !it.proximityCovered && it.timestamp in windowStartMs..(nowMs + 5_000L) }
            .sortedBy { it.timestamp }

        val bucketSumLux = DoubleArray(HOURS_IN_DAY)
        val bucketLuxHours = DoubleArray(HOURS_IN_DAY)
        val bucketCounts = IntArray(HOURS_IN_DAY)

        var totalLuxHours = 0.0
        var totalSamples = 0

        valid.forEachIndexed { i, reading ->
            val lux = reading.lux.coerceAtLeast(0f).toDouble()
            // Prefer the recorded actual interval (exact for both Strict 1s & Adaptive Eco 10s).
            val dtSec = if (reading.sampleIntervalMs in 200L..60_000L) {
                reading.sampleIntervalMs / 1000.0
            } else if (i < valid.lastIndex) {
                val gapSec = (valid[i + 1].timestamp - reading.timestamp) / 1000.0
                if (gapSec in 0.1..MAX_INTEGRATION_GAP_SEC) gapSec else 1.0
            } else {
                1.0
            }

            val sampleLuxHours = (lux * dtSec) / 3600.0
            totalLuxHours += sampleLuxHours
            totalSamples += 1

            val bucketIdx = ((reading.timestamp - windowStartMs) / HOUR_MS)
                .toInt()
                .coerceIn(0, HOURS_IN_DAY - 1)
            bucketSumLux[bucketIdx] += lux
            bucketLuxHours[bucketIdx] += sampleLuxHours
            bucketCounts[bucketIdx] += 1
        }

        val estimatedDli = (totalLuxHours * 3600.0 * LUX_TO_PPFD_FACTOR) / 1_000_000.0
        var peakHour: Int? = null
        var peakAvgLux = 0f

        val buckets = (0 until HOURS_IN_DAY).map { idx ->
            val start = windowStartMs + idx * HOUR_MS
            val hourCal = Calendar.getInstance().apply { timeInMillis = start }
            val hourOfDay = hourCal.get(Calendar.HOUR_OF_DAY)
            val count = bucketCounts[idx]
            val avg = if (count > 0) (bucketSumLux[idx] / count).toFloat() else 0f
            if (count > 0 && avg >= peakAvgLux) {
                peakAvgLux = avg
                peakHour = hourOfDay
            }
            HourlyExposureBucket(
                hourStartMs = start,
                hourOfDay = hourOfDay,
                avgLux = avg,
                luxHours = bucketLuxHours[idx].toFloat(),
                sampleCount = count
            )
        }

        val zone = when {
            totalSamples == 0 -> "No Data"
            estimatedDli < 2.0 -> "Low / Indoor"
            estimatedDli < 6.0 -> "Shade Plants"
            estimatedDli < 12.0 -> "Partial Sun"
            estimatedDli < 20.0 -> "High / Flowering"
            else -> "Full Direct Sun"
        }

        return DailyLightSummary(
            buckets = buckets,
            totalLuxHours = totalLuxHours,
            estimatedDli = estimatedDli,
            peakHourOfDay = peakHour,
            peakHourAvgLux = peakAvgLux,
            totalSamples = totalSamples,
            dliZoneLabel = zone
        )
    }
}
