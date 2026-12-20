package com.example.lightsensorapp.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.lightsensorapp.data.model.LightReading
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

object CsvExporter {
    private const val EXPORT_DIR = "exports"
    private const val FILE_PREFIX = "light_readings_"
    private const val MAX_AGE_MS = 24 * 60 * 60 * 1000L

    fun exportReadingsToCache(
        context: Context,
        readings: List<LightReading>,
        sessionNames: Map<Long, String> = emptyMap(),
        fileTag: String = "all"
    ): Uri {
        val exportDir = File(context.cacheDir, EXPORT_DIR).apply {
            if (!exists()) {
                mkdirs()
            }
        }
        cleanupOldExports(exportDir)

        val safeTag = fileTag.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifEmpty { "export" }
        val timestampLabel = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val csvFile = File(exportDir, "$FILE_PREFIX${safeTag}_$timestampLabel.csv")

        BufferedWriter(FileWriter(csvFile)).use { writer ->
            writer.write(
                "timestamp_ms,iso_8601,lux,proximity_covered,pitch_deg,azimuth_deg,motion_score,battery_temp_c,environment_label,session_id,session_name,sample_interval_ms,bookmark_note\n"
            )
            readings.forEach { reading ->
                val iso = Instant.ofEpochMilli(reading.timestamp).toString()
                val lux = String.format(Locale.US, "%.2f", reading.lux)
                val covered = if (reading.proximityCovered) "1" else "0"
                val pitch = formatOptional(reading.pitchDeg, "%.1f")
                val azimuth = formatOptional(reading.azimuthDeg, "%.1f")
                val motion = formatOptional(reading.motionScore, "%.1f")
                val temp = formatOptional(reading.batteryTempC, "%.1f")
                val env = escapeCsv(reading.environmentLabel)
                val sessionName = escapeCsv(sessionNames[reading.sessionId] ?: "Session ${reading.sessionId}")
                val bookmark = escapeCsv(reading.bookmarkNote ?: "")
                writer.write(
                    "${reading.timestamp},$iso,$lux,$covered,$pitch,$azimuth,$motion,$temp,$env,${reading.sessionId},$sessionName,${reading.sampleIntervalMs},$bookmark\n"
                )
            }
        }

        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, csvFile)
    }

    fun createShareIntent(uri: Uri, readingCount: Int, label: String = "Light Sensor Readings"): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$label ($readingCount samples)")
            putExtra(Intent.EXTRA_TEXT, "Exported $readingCount multi-sensor light readings (CSV).")
            clipData = ClipData.newRawUri("Light Sensor CSV", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Export Light Readings CSV")
    }

    private fun formatOptional(value: Float?, pattern: String): String {
        if (value == null || value.isNaN() || !value.isFinite()) return ""
        return String.format(Locale.US, pattern, value)
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun cleanupOldExports(dir: File) {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        dir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(FILE_PREFIX) && it.lastModified() < cutoff }
            ?.forEach { it.delete() }
    }
}
