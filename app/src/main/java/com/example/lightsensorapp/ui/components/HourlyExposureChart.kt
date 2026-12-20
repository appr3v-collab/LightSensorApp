package com.example.lightsensorapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lightsensorapp.util.HourlyExposureBucket

enum class HourlyChartMetric(val label: String) {
    AVG_LUX("Avg Lux"),
    LUX_HOURS("Lux-Hours")
}

@Composable
fun HourlyExposureChart(
    buckets: List<HourlyExposureBucket>,
    metric: HourlyChartMetric,
    modifier: Modifier = Modifier,
    barColor: Color = Color(0xFFFFB300),
    peakBarColor: Color = Color(0xFFFF6D00),
    gridColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(175.dp)
    ) {
        if (buckets.isEmpty()) return@Canvas

        val labelBottomHeight = 20.dp.toPx()
        val topPadding = 8.dp.toPx()
        val chartHeight = (size.height - labelBottomHeight - topPadding).coerceAtLeast(1f)
        val width = size.width

        // Reference dashed lines (max & mid)
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        listOf(topPadding, topPadding + chartHeight / 2f, topPadding + chartHeight).forEach { y ->
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dash
            )
        }

        val values = buckets.map {
            when (metric) {
                HourlyChartMetric.AVG_LUX -> it.avgLux
                HourlyChartMetric.LUX_HOURS -> it.luxHours
            }
        }
        val maxVal = (values.maxOrNull() ?: 0f).coerceAtLeast(1e-4f)
        val slotWidth = width / buckets.size
        val barWidth = (slotWidth * 0.68f).coerceAtLeast(2f)
        val cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        val labelStyle = TextStyle(color = labelColor, fontSize = 10.sp)

        buckets.forEachIndexed { index, bucket ->
            val v = values[index]
            val cx = index * slotWidth + slotWidth / 2f

            if (bucket.sampleCount > 0 && v > 0f) {
                val barHeight = ((v / maxVal) * chartHeight).coerceAtLeast(4.dp.toPx())
                val isPeak = v >= maxVal * 0.999f
                drawRoundRect(
                    color = if (isPeak) peakBarColor else barColor,
                    topLeft = Offset(cx - barWidth / 2f, topPadding + chartHeight - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius
                )
            } else {
                // Subtle baseline tick for empty hours
                drawLine(
                    color = gridColor.copy(alpha = 0.4f),
                    start = Offset(cx - barWidth / 2f, topPadding + chartHeight),
                    end = Offset(cx + barWidth / 2f, topPadding + chartHeight),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Label every 4th hour plus the final current hour
            if (index % 4 == 0 || index == buckets.lastIndex) {
                val hourLabel = "${bucket.hourOfDay}h"
                val measured = textMeasurer.measure(hourLabel, style = labelStyle)
                val tx = (cx - measured.size.width / 2f).coerceIn(0f, width - measured.size.width)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(tx, topPadding + chartHeight + 4.dp.toPx())
                )
            }
        }
    }
}
