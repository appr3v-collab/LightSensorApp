package com.example.lightsensorapp.worker

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.lightsensorapp.data.local.LightDatabase
import com.example.lightsensorapp.data.model.LightUnit
import com.example.lightsensorapp.data.preferences.AppPreferences
import com.example.lightsensorapp.util.CsvExporter
import com.example.lightsensorapp.util.SummaryReportGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class LightBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        val uriStr = prefs.backupUriString ?: return Result.failure()
        val treeUri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return Result.failure()

        val database = LightDatabase.getDatabase(applicationContext)
        val readings = database.lightDao().getAllReadingsSnapshot()
        if (readings.isEmpty()) {
            return Result.success()
        }

        val sessions = database.sessionDao().getAllSessionsSnapshot()
        val namesMap = sessions.associate { it.id to it.name }

        val docDir = DocumentFile.fromTreeUri(applicationContext, treeUri) ?: return Result.failure()
        if (!docDir.canWrite()) return Result.failure()

        val timestampLabel = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

        return try {
            val csvCacheUri = CsvExporter.exportReadingsToCache(applicationContext, readings, namesMap, "auto_backup")
            applicationContext.contentResolver.openInputStream(csvCacheUri)?.use { input ->
                val targetCsv = docDir.createFile("text/csv", "light_backup_$timestampLabel.csv")
                if (targetCsv != null) {
                    applicationContext.contentResolver.openOutputStream(targetCsv.uri)?.use { output ->
                        input.copyTo(output)
                    }
                }
            }

            val pngCacheUri = SummaryReportGenerator.generatePngReport(applicationContext, readings, "Automated Backup", "Workspace", LightUnit.LUX, "auto_backup")
            applicationContext.contentResolver.openInputStream(pngCacheUri)?.use { input ->
                val targetPng = docDir.createFile("image/png", "light_summary_$timestampLabel.png")
                if (targetPng != null) {
                    applicationContext.contentResolver.openOutputStream(targetPng.uri)?.use { output ->
                        input.copyTo(output)
                    }
                }
            }

            prefs.lastBackupTimestamp = System.currentTimeMillis()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object WorkManagerHelper {
    fun scheduleAutoBackup(context: Context, cadence: String, uriString: String?) {
        val workManager = WorkManager.getInstance(context)
        if (cadence == "OFF" || uriString.isNullOrBlank()) {
            workManager.cancelUniqueWork("LightAutoBackup")
            return
        }
        val repeatInterval = if (cadence == "DAILY") 1L else 7L
        val timeUnit = TimeUnit.DAYS

        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<LightBackupWorker>(repeatInterval, timeUnit)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            "LightAutoBackup",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
