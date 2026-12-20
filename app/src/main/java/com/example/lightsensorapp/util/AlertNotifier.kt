package com.example.lightsensorapp.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.lightsensorapp.MainActivity
import com.example.lightsensorapp.R
import java.util.Locale

class AlertNotifier(private val context: Context) {

    private val appContext = context.applicationContext
    private var lastAlertElapsedMs: Long = 0L
    private var wasAboveThreshold: Boolean = false
    private var lastThermalAlertElapsedMs: Long = 0L
    private var wasHighThermalRisk: Boolean = false

    init {
        ensureNotificationChannel()
    }

    fun ensureNotificationChannel() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(ALERT_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                ALERT_CHANNEL_ID,
                appContext.getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = appContext.getString(R.string.alert_channel_description)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun evaluateThreshold(
        currentLux: Float,
        thresholdLux: Float,
        alertEnabled: Boolean,
        suppressedByCover: Boolean = false
    ): Boolean {
        if (!alertEnabled || suppressedByCover) {
            if (wasAboveThreshold) {
                wasAboveThreshold = false
                cancelAlertNotification()
            }
            return false
        }

        val isExceeded = currentLux > thresholdLux
        val hysteresisFloor = thresholdLux * HYSTERESIS_RATIO

        if (isExceeded) {
            val now = SystemClock.elapsedRealtime()
            val cooldownElapsed = (now - lastAlertElapsedMs) >= ALERT_COOLDOWN_MS
            if (!wasAboveThreshold && cooldownElapsed) {
                lastAlertElapsedMs = now
                triggerSubtleVibration()
                postNotification(
                    notificationId = ALERT_NOTIFICATION_ID,
                    title = "Light Threshold Exceeded",
                    text = String.format(
                        Locale.getDefault(),
                        "Current: %.1f lux (limit: %.0f lux)",
                        currentLux,
                        thresholdLux
                    )
                )
            }
            wasAboveThreshold = true
        } else if (wasAboveThreshold && currentLux <= hysteresisFloor) {
            wasAboveThreshold = false
            cancelAlertNotification()
        }

        return isExceeded
    }

    fun evaluateThermalWarning(
        isHighRisk: Boolean,
        currentLux: Float,
        batteryTempC: Float?
    ) {
        if (isHighRisk && batteryTempC != null) {
            val now = SystemClock.elapsedRealtime()
            if (!wasHighThermalRisk && (now - lastThermalAlertElapsedMs) >= THERMAL_COOLDOWN_MS) {
                lastThermalAlertElapsedMs = now
                triggerSubtleVibration()
                postNotification(
                    notificationId = THERMAL_NOTIFICATION_ID,
                    title = "Thermal Risk: Direct Sunlight",
                    text = String.format(
                        Locale.getDefault(),
                        "Battery %.1f°C under %.0f lux — move device to shade.",
                        batteryTempC,
                        currentLux
                    )
                )
            }
            wasHighThermalRisk = true
        } else if (!isHighRisk && wasHighThermalRisk) {
            wasHighThermalRisk = false
            NotificationManagerCompat.from(appContext).cancel(THERMAL_NOTIFICATION_ID)
        }
    }

    fun reset() {
        wasAboveThreshold = false
        cancelAlertNotification()
    }

    private fun triggerSubtleVibration() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(VIBRATION_DURATION_MS, VIBRATION_AMPLITUDE)
            )
        }
    }

    private fun postNotification(notificationId: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_light)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(appContext).notify(notificationId, notification)
    }

    private fun cancelAlertNotification() {
        NotificationManagerCompat.from(appContext).cancel(ALERT_NOTIFICATION_ID)
    }

    companion object {
        const val ALERT_CHANNEL_ID = "lux_alert_channel"
        private const val ALERT_NOTIFICATION_ID = 2002
        private const val THERMAL_NOTIFICATION_ID = 2003
        private const val ALERT_COOLDOWN_MS = 8_000L
        private const val THERMAL_COOLDOWN_MS = 60_000L
        private const val HYSTERESIS_RATIO = 0.95f
        private const val VIBRATION_DURATION_MS = 160L
        private const val VIBRATION_AMPLITUDE = 100
    }
}
