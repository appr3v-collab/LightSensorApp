package com.example.lightsensorapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.SparklineOverlay
import kotlin.math.roundToInt

@Composable
fun SparklineChart(
    readings: List<LightReading>,
    modifier: Modifier = Modifier,
    lineColor: Color = Color(0xFFFFB300),
    fillColorStart: Color = Color(0x66FFB300),
    fillColorEnd: Color = Color(0x00FFB300),
    warningColor: Color = Color(0xFFFF5252),
    overlayColor: Color = Color(0xFF00ACC1),
    coveredColor: Color = Color(0xFF78909C),
    gridColor: Color = Color(0x33888888),
    selectedPointSurfaceColor: Color = Color.White,
    thresholdLux: Float? = null,
    isAlertActive: Boolean = false,
    overlay: SparklineOverlay = SparklineOverlay.NONE,
    selectedReadingId: Long? = null,
    onPointSelected: (LightReading?) -> Unit = {},
    onPointDoubleTapped: (LightReading) -> Unit = {},
    currentZoom: Float = 1f,
    onZoomChanged: (Float) -> Unit = {},
    currentPan: Float = 0f,
    onPanChanged: (Float) -> Unit = {}
) {
    val displayedReadings = remember(readings) {
        val sorted = readings.sortedBy { it.timestamp }
        downsampleIfNeeded(sorted, MAX_RENDER_POINTS)
    }

    if (displayedReadings.isEmpty()) {
        Canvas(
            modifier = modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {}
        return
    }

    val activeLineColor = if (isAlertActive) warningColor else lineColor
    val activeFillStart = if (isAlertActive) warningColor.copy(alpha = 0.35f) else fillColorStart
    val activeFillEnd = if (isAlertActive) warningColor.copy(alpha = 0.0f) else fillColorEnd

    val dataMinLux = displayedReadings.minOf { it.lux }
    val dataMaxLux = displayedReadings.maxOf { it.lux }

    val shouldIncludeThresholdInScale = thresholdLux != null &&
        thresholdLux >= dataMinLux * 0.5f &&
        thresholdLux <= (dataMaxLux.coerceAtLeast(10f) * 2.2f)

    val scaleMin = if (shouldIncludeThresholdInScale && thresholdLux != null) {
        minOf(dataMinLux, thresholdLux)
    } else {
        dataMinLux
    }
    val scaleMax = if (shouldIncludeThresholdInScale && thresholdLux != null) {
        maxOf(dataMaxLux, thresholdLux)
    } else {
        dataMaxLux
    }
    val isFlat = scaleMax == scaleMin
    val range = if (isFlat) 1f else (scaleMax - scaleMin)

    val overlayValues = remember(displayedReadings, overlay) {
        when (overlay) {
            SparklineOverlay.NONE -> emptyList()
            SparklineOverlay.MOTION -> displayedReadings.map { it.motionScore }
            SparklineOverlay.TILT -> displayedReadings.map { it.pitchDeg }
            SparklineOverlay.TEMP -> displayedReadings.map { it.batteryTempC }
        }
    }
    val nonNullOverlay = remember(overlayValues) { overlayValues.filterNotNull() }
    val overlayMin = nonNullOverlay.minOrNull() ?: 0f
    val overlayMax = nonNullOverlay.maxOrNull() ?: 1f
    val overlayFlat = overlayMax == overlayMin
    val overlayRange = if (overlayFlat) 1f else (overlayMax - overlayMin)

    var canvasWidthPx by remember { mutableFloatStateOf(0f) }
    val currentReadings by rememberUpdatedState(displayedReadings)
    val currentSelectedId by rememberUpdatedState(selectedReadingId)
    val currentOnPointSelected by rememberUpdatedState(onPointSelected)
    val currentOnDoubleTapped by rememberUpdatedState(onPointDoubleTapped)
    val currentZoomState by rememberUpdatedState(currentZoom)
    val currentPanState by rememberUpdatedState(currentPan)
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentOnPanChanged by rememberUpdatedState(onPanChanged)

    fun indexForX(touchX: Float, width: Float, count: Int, zoom: Float, pan: Float): Int {
        if (count <= 1 || width <= 0f) return 0
        val adjustedX = (touchX + pan) / zoom
        val fraction = (adjustedX / width).coerceIn(0f, 1f)
        return (fraction * (count - 1)).roundToInt().coerceIn(0, count - 1)
    }

    val selectedIndex = remember(displayedReadings, selectedReadingId) {
        if (selectedReadingId == null) null
        else displayedReadings.indexOfFirst { it.id == selectedReadingId }.takeIf { it >= 0 }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .onSizeChanged { canvasWidthPx = it.width.toFloat() }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    val newZoom = (currentZoomState * zoomChange).coerceIn(1f, 10f)
                    currentOnZoomChanged(newZoom)
                    if (newZoom <= 1.02f) {
                        currentOnZoomChanged(1f)
                        currentOnPanChanged(0f)
                    } else {
                        val maxPan = canvasWidthPx * (newZoom - 1f)
                        val newPan = (currentPanState - pan.x).coerceIn(0f, maxPan)
                        currentOnPanChanged(newPan)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val list = currentReadings
                        if (list.isEmpty()) return@detectTapGestures
                        val idx = indexForX(offset.x, canvasWidthPx, list.size, currentZoomState, currentPanState)
                        val tapped = list[idx]
                        if (tapped.id == currentSelectedId) {
                            currentOnPointSelected(null)
                        } else {
                            currentOnPointSelected(tapped)
                        }
                    },
                    onDoubleTap = { offset ->
                        val list = currentReadings
                        if (list.isEmpty()) return@detectTapGestures
                        val idx = indexForX(offset.x, canvasWidthPx, list.size, currentZoomState, currentPanState)
                        currentOnDoubleTapped(list[idx])
                    }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (currentZoomState > 1.05f) {
                            // Pan during zoom
                        } else {
                            val list = currentReadings
                            if (list.isEmpty()) return@detectHorizontalDragGestures
                            val idx = indexForX(offset.x, canvasWidthPx, list.size, currentZoomState, currentPanState)
                            currentOnPointSelected(list[idx])
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        if (currentZoomState > 1.05f) {
                            val maxPan = canvasWidthPx * (currentZoomState - 1f)
                            val newPan = (currentPanState - dragAmount).coerceIn(0f, maxPan)
                            currentOnPanChanged(newPan)
                        } else {
                            val list = currentReadings
                            if (list.isEmpty()) return@detectHorizontalDragGestures
                            val idx = indexForX(change.position.x, canvasWidthPx, list.size, currentZoomState, currentPanState)
                            currentOnPointSelected(list[idx])
                        }
                    }
                )
            }
    ) {
        val width = size.width
        val height = size.height
        val verticalPadding = 16.dp.toPx()
        val drawableHeight = (height - verticalPadding * 2f).coerceAtLeast(1f)

        fun yForLux(lux: Float): Float {
            val normalizedY = if (isFlat) 0.5f else 1f - ((lux - scaleMin) / range)
            return (verticalPadding + normalizedY * drawableHeight)
                .coerceIn(verticalPadding, height - verticalPadding)
        }

        fun yForOverlay(value: Float): Float {
            val normalizedY = if (overlayFlat) 0.5f else 1f - ((value - overlayMin) / overlayRange)
            return (verticalPadding + normalizedY * drawableHeight)
                .coerceIn(verticalPadding, height - verticalPadding)
        }

        // Grid lines
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        listOf(
            verticalPadding,
            verticalPadding + drawableHeight / 2f,
            height - verticalPadding
        ).forEach { gy ->
            drawLine(
                color = gridColor,
                start = Offset(0f, gy),
                end = Offset(width, gy),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
        }

        // Threshold line
        if (thresholdLux != null) {
            val thresholdY = when {
                thresholdLux > scaleMax -> verticalPadding
                thresholdLux < scaleMin -> height - verticalPadding
                else -> yForLux(thresholdLux)
            }
            drawLine(
                color = warningColor.copy(alpha = 0.85f),
                start = Offset(0f, thresholdY),
                end = Offset(width, thresholdY),
                strokeWidth = 1.75.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
            )
        }

        withTransform({
            translate(left = -currentPanState, top = 0f)
            scale(scaleX = currentZoomState, scaleY = 1f, pivot = Offset(0f, 0f))
        }) {
            if (displayedReadings.size == 1) {
                val cy = yForLux(displayedReadings[0].lux)
                val cx = width / 2f
                val pointColor = when {
                    displayedReadings[0].proximityCovered -> coveredColor
                    thresholdLux != null && displayedReadings[0].lux > thresholdLux -> warningColor
                    else -> activeLineColor
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(activeFillStart, activeFillEnd),
                        startY = cy,
                        endY = height
                    ),
                    topLeft = Offset(0f, cy),
                    size = Size(width, height - cy)
                )
                drawLine(
                    color = pointColor,
                    start = Offset(0f, cy),
                    end = Offset(width, cy),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawCircle(
                    color = pointColor,
                    radius = 5.dp.toPx(),
                    center = Offset(cx, cy)
                )
                return@withTransform
            }

            val stepX = width / (displayedReadings.size - 1)
            val linePath = Path()
            val fillPath = Path()
            val points = ArrayList<Offset>(displayedReadings.size)

            displayedReadings.forEachIndexed { index, reading ->
                val x = index * stepX
                val y = yForLux(reading.lux)
                val pt = Offset(x, y)
                points.add(pt)

                if (index == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }

                if (index == displayedReadings.size - 1) {
                    fillPath.lineTo(x, height)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(activeFillStart, activeFillEnd),
                    startY = verticalPadding,
                    endY = height
                )
            )

            drawPath(
                path = linePath,
                color = activeLineColor,
                style = Stroke(
                    width = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            if (overlay != SparklineOverlay.NONE && nonNullOverlay.isNotEmpty()) {
                val overlayPath = Path()
                var started = false
                overlayValues.forEachIndexed { index, rawVal ->
                    if (rawVal != null && !rawVal.isNaN() && rawVal.isFinite()) {
                        val x = index * stepX
                        val y = yForOverlay(rawVal)
                        if (!started) {
                            overlayPath.moveTo(x, y)
                            started = true
                        } else {
                            overlayPath.lineTo(x, y)
                        }
                    } else {
                        started = false
                    }
                }
                drawPath(
                    path = overlayPath,
                    color = overlayColor.copy(alpha = 0.9f),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                )
            }

            // Bookmark Event Marker Pins
            displayedReadings.forEachIndexed { index, reading ->
                if (!reading.bookmarkNote.isNullOrBlank()) {
                    val pt = points[index]
                    drawLine(
                        color = Color(0xFFAB47BC),
                        start = Offset(pt.x, verticalPadding),
                        end = Offset(pt.x, height - verticalPadding),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                    )
                    drawCircle(
                        color = Color(0xFFAB47BC),
                        radius = 4.dp.toPx(),
                        center = Offset(pt.x, verticalPadding)
                    )
                }
            }

            if (displayedReadings.size <= 140) {
                displayedReadings.forEachIndexed { index, reading ->
                    when {
                        reading.proximityCovered -> drawCircle(
                            color = coveredColor,
                            radius = 3.dp.toPx(),
                            center = points[index]
                        )
                        thresholdLux != null && reading.lux > thresholdLux -> drawCircle(
                            color = warningColor,
                            radius = 2.5.dp.toPx(),
                            center = points[index]
                        )
                    }
                }
            }

            val lastPoint = points.last()
            drawCircle(
                color = activeLineColor,
                radius = 3.5.dp.toPx(),
                center = lastPoint
            )

            if (selectedIndex != null && selectedIndex in points.indices) {
                val sp = points[selectedIndex]
                val selectedReading = displayedReadings[selectedIndex]
                val highlightColor = when {
                    selectedReading.proximityCovered -> coveredColor
                    thresholdLux != null && selectedReading.lux > thresholdLux -> warningColor
                    else -> activeLineColor
                }

                drawLine(
                    color = highlightColor.copy(alpha = 0.7f),
                    start = Offset(sp.x, 0f),
                    end = Offset(sp.x, height),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                drawCircle(
                    color = selectedPointSurfaceColor,
                    radius = 6.dp.toPx(),
                    center = sp
                )
                drawCircle(
                    color = highlightColor,
                    radius = 4.dp.toPx(),
                    center = sp
                )
            }
        }
    }
}

private const val MAX_RENDER_POINTS = 360

private fun downsampleIfNeeded(readings: List<LightReading>, maxPoints: Int): List<LightReading> {
    if (readings.size <= maxPoints || maxPoints < 2) return readings
    val result = ArrayList<LightReading>(maxPoints)
    val lastIndex = readings.size - 1
    for (i in 0 until maxPoints) {
        val srcIndex = ((i.toFloat() / (maxPoints - 1)) * lastIndex).roundToInt().coerceIn(0, lastIndex)
        result.add(readings[srcIndex])
    }
    return result
}
