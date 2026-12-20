package com.example.lightsensorapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lightsensorapp.util.PolarRadarData
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PolarLightRadar(
    radarData: PolarRadarData,
    currentAzimuthDeg: Float?,
    modifier: Modifier = Modifier,
    peakColor: Color = Color(0xFFFF8F00),
    avgColor: Color = Color(0xFF00ACC1),
    needleColor: Color = Color(0xFFFF5252),
    gridColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    labelColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val labelMargin = 28.dp.toPx()
        val maxRadius = ((size.minDimension / 2f) - labelMargin).coerceAtLeast(24f)

        // Concentric lux rings (25%, 50%, 75%, 100%)
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { fraction ->
            val r = maxRadius * fraction
            drawCircle(
                color = if (fraction == 1f) gridColor.copy(alpha = 0.65f) else gridColor,
                radius = r,
                center = center,
                style = Stroke(
                    width = if (fraction == 1f) 1.5.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (fraction == 1f) null else dash
                )
            )
        }

        // Radial spokes every 45° (stronger for N/E/S/W)
        for (deg in 0 until 360 step 45) {
            val rad = Math.toRadians((deg - 90).toDouble())
            val end = Offset(
                x = center.x + (maxRadius * cos(rad)).toFloat(),
                y = center.y + (maxRadius * sin(rad)).toFloat()
            )
            drawLine(
                color = if (deg % 90 == 0) gridColor.copy(alpha = 0.6f) else gridColor.copy(alpha = 0.3f),
                start = center,
                end = end,
                strokeWidth = 1.dp.toPx()
            )
        }

        // Cardinal labels N, E, S, W
        val cardinalStyle = TextStyle(
            color = labelColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        listOf(
            "N" to -90.0,
            "E" to 0.0,
            "S" to 90.0,
            "W" to 180.0
        ).forEach { (label, angleDeg) ->
            val measured = textMeasurer.measure(label, style = cardinalStyle)
            val rad = Math.toRadians(angleDeg)
            val dist = maxRadius + 15.dp.toPx()
            val tx = center.x + (dist * cos(rad)).toFloat() - measured.size.width / 2f
            val ty = center.y + (dist * sin(rad)).toFloat() - measured.size.height / 2f
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(tx, ty)
            )
        }

        // Filled radial polygons for peak & average brightness per sector
        val maxPeak = radarData.maxPeakLux
        if (maxPeak > 0f && radarData.sectors.isNotEmpty()) {
            val peakPath = Path()
            val avgPath = Path()
            val sectorArcDeg = 360f / radarData.sectors.size

            // Draw individual subtle sector wedges for heatmap clarity
            radarData.sectors.forEach { sector ->
                if (sector.sampleCount > 0 && sector.peakLux > 0f) {
                    val peakFrac = (sector.peakLux / maxPeak).coerceIn(0.04f, 1f)
                    val avgFrac = (sector.avgLux / maxPeak).coerceIn(0.03f, 1f)
                    val startAngle = sector.centerAngleDeg - 90f - sectorArcDeg / 2f
                    val peakR = peakFrac * maxRadius
                    val avgR = avgFrac * maxRadius

                    drawArc(
                        color = peakColor.copy(alpha = 0.12f + 0.34f * peakFrac),
                        startAngle = startAngle,
                        sweepAngle = sectorArcDeg,
                        useCenter = true,
                        topLeft = Offset(center.x - peakR, center.y - peakR),
                        size = androidx.compose.ui.geometry.Size(peakR * 2f, peakR * 2f)
                    )
                    drawArc(
                        color = avgColor.copy(alpha = 0.24f),
                        startAngle = startAngle,
                        sweepAngle = sectorArcDeg,
                        useCenter = true,
                        topLeft = Offset(center.x - avgR, center.y - avgR),
                        size = androidx.compose.ui.geometry.Size(avgR * 2f, avgR * 2f)
                    )
                }
            }

            // Smooth outline polygon connecting sector values
            radarData.sectors.forEachIndexed { i, sector ->
                val rad = Math.toRadians((sector.centerAngleDeg - 90f).toDouble())
                val pRadius = (sector.peakLux / maxPeak).coerceIn(0f, 1f) * maxRadius
                val aRadius = (sector.avgLux / maxPeak).coerceIn(0f, 1f) * maxRadius
                val px = center.x + (pRadius * cos(rad)).toFloat()
                val py = center.y + (pRadius * sin(rad)).toFloat()
                val ax = center.x + (aRadius * cos(rad)).toFloat()
                val ay = center.y + (aRadius * sin(rad)).toFloat()
                if (i == 0) {
                    peakPath.moveTo(px, py)
                    avgPath.moveTo(ax, ay)
                } else {
                    peakPath.lineTo(px, py)
                    avgPath.lineTo(ax, ay)
                }
            }
            peakPath.close()
            avgPath.close()

            drawPath(
                path = peakPath,
                color = peakColor.copy(alpha = 0.85f),
                style = Stroke(width = 1.75.dp.toPx())
            )
            drawPath(
                path = avgPath,
                color = avgColor.copy(alpha = 0.9f),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Peak sector indicator dot
            radarData.peakSectorIndex?.let { idx ->
                val sector = radarData.sectors[idx]
                val rad = Math.toRadians((sector.centerAngleDeg - 90f).toDouble())
                val pr = (sector.peakLux / maxPeak).coerceIn(0f, 1f) * maxRadius
                val pt = Offset(
                    x = center.x + (pr * cos(rad)).toFloat(),
                    y = center.y + (pr * sin(rad)).toFloat()
                )
                drawCircle(color = peakColor.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = pt)
                drawCircle(color = peakColor, radius = 4.dp.toPx(), center = pt)
            }
        }

        // Live compass heading needle
        if (currentAzimuthDeg != null && !currentAzimuthDeg.isNaN() && currentAzimuthDeg.isFinite()) {
            val rad = Math.toRadians((currentAzimuthDeg - 90f).toDouble())
            val tip = Offset(
                x = center.x + (maxRadius * 0.94f * cos(rad)).toFloat(),
                y = center.y + (maxRadius * 0.94f * sin(rad)).toFloat()
            )
            val tail = Offset(
                x = center.x - (maxRadius * 0.18f * cos(rad)).toFloat(),
                y = center.y - (maxRadius * 0.18f * sin(rad)).toFloat()
            )
            drawLine(
                color = needleColor,
                start = tail,
                end = tip,
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = needleColor,
                radius = 4.5.dp.toPx(),
                center = tip
            )
        }

        // Center hub
        drawCircle(color = labelColor.copy(alpha = 0.85f), radius = 4.dp.toPx(), center = center)
    }
}
