package com.example.lightsensorapp.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.LightUnit
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SummaryReportGenerator {
    private const val EXPORT_DIR = "exports"
    private const val PNG_PREFIX = "light_summary_"
    private const val PDF_PREFIX = "light_audit_"

    fun generatePngReport(
        context: Context,
        readings: List<LightReading>,
        sessionName: String,
        presetName: String,
        lightUnit: LightUnit,
        fileTag: String
    ): Uri {
        val exportDir = File(context.cacheDir, EXPORT_DIR).apply { if (!exists()) mkdirs() }
        val timestampLabel = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTag = fileTag.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifEmpty { "export" }
        val file = File(exportDir, "$PNG_PREFIX${safeTag}_$timestampLabel.png")

        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawReportContent(canvas, width.toFloat(), height.toFloat(), readings, sessionName, presetName, lightUnit)

        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    fun generatePdfReport(
        context: Context,
        readings: List<LightReading>,
        sessionName: String,
        presetName: String,
        lightUnit: LightUnit,
        fileTag: String
    ): Uri {
        val exportDir = File(context.cacheDir, EXPORT_DIR).apply { if (!exists()) mkdirs() }
        val timestampLabel = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTag = fileTag.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifEmpty { "export" }
        val file = File(exportDir, "$PDF_PREFIX${safeTag}_$timestampLabel.pdf")

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 at 72 DPI
        val page = document.startPage(pageInfo)

        drawReportContent(page.canvas, pageInfo.pageWidth.toFloat(), pageInfo.pageHeight.toFloat(), readings, sessionName, presetName, lightUnit)
        document.finishPage(page)

        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()

        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    private fun drawReportContent(
        canvas: Canvas,
        width: Float,
        height: Float,
        readings: List<LightReading>,
        sessionName: String,
        presetName: String,
        lightUnit: LightUnit
    ) {
        val bgPaint = Paint().apply { color = Color.parseColor("#121212") }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        val cardPaint = Paint().apply {
            color = Color.parseColor("#1E1E1E")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val cardRect = RectF(40f, 40f, width - 40f, height - 40f)
        canvas.drawRoundRect(cardRect, 24f, 24f, cardPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 34f
            isAntiAlias = true
            isFakeBoldText = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#B0BEC5")
            textSize = 20f
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#90A4AE")
            textSize = 16f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            isAntiAlias = true
            isFakeBoldText = true
        }

        var cursorY = 85f
        canvas.drawText("LIGHT SENSOR AUDIT & SUMMARY", 70f, cursorY, titlePaint)
        cursorY += 32f
        canvas.drawText("Session: $sessionName", 70f, cursorY, subPaint)

        val startTime = readings.minOfOrNull { it.timestamp } ?: System.currentTimeMillis()
        val endTime = readings.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val timeRangeStr = "${dateFormat.format(Date(startTime))} to ${dateFormat.format(Date(endTime))}"
        cursorY += 26f
        canvas.drawText("Time Range: $timeRangeStr", 70f, cursorY, subPaint)

        cursorY += 40f
        val validReadings = readings.filter { !it.proximityCovered }
        val count = readings.size
        val minLux = validReadings.minOfOrNull { it.lux } ?: 0f
        val maxLux = validReadings.maxOfOrNull { it.lux } ?: 0f
        val avgLux = if (validReadings.isNotEmpty()) validReadings.map { it.lux }.average().toFloat() else 0f

        val minVal = lightUnit.convert(minLux)
        val maxVal = lightUnit.convert(maxLux)
        val avgVal = lightUnit.convert(avgLux)

        val hours = (endTime - startTime).coerceAtLeast(1000L) / 3600000f
        val dli = (avgLux * hours * 3600f * 0.0185f) / 1000000f

        val dominantEnv = readings.groupingBy { it.environmentLabel }.eachCount().maxByOrNull { it.value }?.key ?: "Unknown"

        val boxWidth = (width - 180f) / 2f
        val boxHeight = 85f

        drawStatBox(canvas, 70f, cursorY, boxWidth, boxHeight, "TOTAL SAMPLES", "$count rows", labelPaint, valuePaint)
        drawStatBox(canvas, 90f + boxWidth, cursorY, boxWidth, boxHeight, "ACTIVE PRESET", presetName, labelPaint, valuePaint)
        cursorY += boxHeight + 15f

        val minMaxStr = String.format(Locale.US, "Min: %.1f | Max: %.1f %s", minVal, maxVal, lightUnit.symbol)
        val avgDliStr = String.format(Locale.US, "Avg: %.1f %s | DLI: %.2f", avgVal, lightUnit.symbol, dli)
        drawStatBox(canvas, 70f, cursorY, boxWidth, boxHeight, "RANGE (${lightUnit.symbol})", minMaxStr, labelPaint, valuePaint)
        drawStatBox(canvas, 90f + boxWidth, cursorY, boxWidth, boxHeight, "AVERAGE & DLI", avgDliStr, labelPaint, valuePaint)
        cursorY += boxHeight + 20f

        val bannerPaint = Paint().apply {
            color = Color.parseColor("#263238")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRoundRect(RectF(70f, cursorY, width - 70f, cursorY + 55f), 12f, 12f, bannerPaint)
        val bannerTextPaint = Paint().apply {
            color = Color.parseColor("#80CBC4")
            textSize = 18f
            isAntiAlias = true
            isFakeBoldText = true
        }
        canvas.drawText("Dominant Environment: $dominantEnv", 95f, cursorY + 34f, bannerTextPaint)
        cursorY += 75f

        canvas.drawText("Sparkline Trend (${lightUnit.symbol})", 70f, cursorY, subPaint)
        cursorY += 12f

        val graphRect = RectF(70f, cursorY, width - 70f, cursorY + 300f)
        val graphBg = Paint().apply {
            color = Color.parseColor("#161616")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRoundRect(graphRect, 16f, 16f, graphBg)

        if (readings.size >= 2) {
            val sparkValues = readings.map { lightUnit.convert(it.lux) }
            val minV = sparkValues.minOrNull() ?: 0f
            val maxV = sparkValues.maxOrNull() ?: 1f
            val rangeV = (maxV - minV).coerceAtLeast(0.001f)

            val path = Path()
            val strokePaint = Paint().apply {
                color = Color.parseColor("#FFC107")
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
                isAntiAlias = true
            }

            val stepX = graphRect.width() / (sparkValues.size - 1)
            sparkValues.forEachIndexed { index, v ->
                val x = graphRect.left + index * stepX
                val normalized = (v - minV) / rangeV
                val y = graphRect.bottom - 40f - normalized * (graphRect.height() - 80f)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, strokePaint)

            val labelP = Paint().apply {
                color = Color.parseColor("#78909C")
                textSize = 15f
                isAntiAlias = true
            }
            canvas.drawText(String.format(Locale.US, "Max: %.1f %s", maxV, lightUnit.symbol), graphRect.left + 20f, graphRect.top + 25f, labelP)
            canvas.drawText(String.format(Locale.US, "Min: %.1f %s", minV, lightUnit.symbol), graphRect.left + 20f, graphRect.bottom - 15f, labelP)
        } else {
            val emptyP = Paint().apply {
                color = Color.parseColor("#78909C")
                textSize = 18f
                isAntiAlias = true
            }
            canvas.drawText("Insufficient readings for sparkline trend.", graphRect.left + 40f, graphRect.centerY(), emptyP)
        }
    }

    private fun drawStatBox(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        title: String,
        value: String,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        val rect = RectF(left, top, left + width, top + height)
        val innerBox = Paint().apply {
            color = Color.parseColor("#262626")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRoundRect(rect, 12f, 12f, innerBox)
        canvas.drawText(title, left + 20f, top + 28f, labelPaint)
        canvas.drawText(value, left + 20f, top + 60f, valuePaint)
    }

    fun createShareIntent(uri: Uri, title: String, mimeType: String, description: String): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, description)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, title)
    }
}
