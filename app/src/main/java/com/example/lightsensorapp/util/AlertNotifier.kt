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
import com.example.lightsensorapp.data.preferences.AppPreferences
import com.example.lightsensorapp.data.model.AutomationRule
import com.example.lightsensorapp.data.model.RuleCondition
import com.example.lightsensorapp.data.model.RuleDuration
import com.example.lightsensorapp.data.model.RuleTimeWindowMode
import java.net.HttpURLConnection
import java.net.URL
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
                triggerWebhookAndBroadcast(currentLux, thresholdLux, true)
            }
            wasAboveThreshold = true
        } else if (wasAboveThreshold && currentLux <= hysteresisFloor) {
            wasAboveThreshold = false
            cancelAlertNotification()
            triggerWebhookAndBroadcast(currentLux, thresholdLux, false)
        }

        return isExceeded
    }

    private data class RuleRuntimeState(
        var consecutiveMatchSec: Int = 0,
        var lastFiredElapsedMs: Long = 0L
    )
    private val ruleRuntimeStates = mutableMapOf<String, RuleRuntimeState>()

    fun evaluateRules(
        currentLux: Float,
        environmentLabel: String,
        suppressedByCover: Boolean = false
    ) {
        val prefs = AppPreferences(appContext)
        if (suppressedByCover) return
        val rules = AutomationRule.listFromJsonString(prefs.automationRulesJson)
        if (rules.isEmpty()) return

        val calendar = java.util.Calendar.getInstance()
        val currentHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val nowElapsed = SystemClock.elapsedRealtime()

        rules.forEach { rule ->
            if (!rule.enabled) return@forEach

            val inTimeWindow = when (rule.timeWindow) {
                RuleTimeWindowMode.ALL_DAY -> true
                RuleTimeWindowMode.CUSTOM -> {
                    if (rule.startHour <= rule.endHour) {
                        currentHour in rule.startHour..rule.endHour
                    } else {
                        currentHour >= rule.startHour || currentHour <= rule.endHour
                    }
                }
            }

            if (!inTimeWindow) return@forEach

            val conditionMet = when (rule.condition) {
                RuleCondition.GREATER_THAN -> currentLux > rule.thresholdLux
                RuleCondition.LESS_THAN -> currentLux < rule.thresholdLux
            }

            val state = ruleRuntimeStates.getOrPut(rule.id) { RuleRuntimeState() }

            if (conditionMet) {
                state.consecutiveMatchSec += 1
                val requiredSec = rule.duration.seconds
                if (state.consecutiveMatchSec >= requiredSec) {
                    val cooldownMs = rule.cooldownSec * 1000L
                    if ((nowElapsed - state.lastFiredElapsedMs) >= cooldownMs) {
                        state.lastFiredElapsedMs = nowElapsed
                        triggerRuleAction(rule, currentLux, environmentLabel)
                    }
                }
            } else {
                state.consecutiveMatchSec = 0
            }
        }
    }

    private fun triggerRuleAction(rule: AutomationRule, currentLux: Float, environmentLabel: String) {
        triggerSubtleVibration()
        postNotification(
            notificationId = ALERT_NOTIFICATION_ID + (rule.id.hashCode() and 0x7FFFFFFF) % 1000,
            title = "Rule Triggered: ${rule.name}",
            text = String.format(Locale.getDefault(), "Lux: %.1f • %s", currentLux, rule.condition.label)
        )

        if (rule.broadcastEnabled) {
            val intent = Intent("com.example.lightsensorapp.RULE_TRIGGERED").apply {
                putExtra("rule_name", rule.name)
                putExtra("rule_id", rule.id)
                putExtra("lux", currentLux)
                putExtra("environment", environmentLabel)
                putExtra("timestamp", System.currentTimeMillis())
                setPackage(appContext.packageName)
            }
            appContext.sendBroadcast(intent)
        }

        val urlStr = rule.webhookUrl.trim()
        if (urlStr.isNotBlank()) {
            Thread {
                try {
                    val url = URL(urlStr)
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        setRequestProperty("Content-Type", "application/json; utf-8")
                        doOutput = true
                        connectTimeout = 3000
                        readTimeout = 3000
                    }
                    val json = String.format(
                        Locale.US,
                        "{\"rule_name\":\"%s\",\"lux\":%.2f,\"environment\":\"%s\",\"timestamp_ms\":%d}",
                        rule.name.replace("\"", "\\\""),
                        currentLux,
                        environmentLabel,
                        System.currentTimeMillis()
                    )
                    conn.outputStream.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    }
                    conn.responseCode
                    conn.disconnect()
                } catch (_: Exception) {
                }
            }.start()
        }
    }

    private fun triggerWebhookAndBroadcast(currentLux: Float, thresholdLux: Float, exceeded: Boolean) {
        val prefs = AppPreferences(appContext)

        if (prefs.broadcastEnabled) {
            val intent = Intent("com.example.lightsensorapp.LUX_THRESHOLD_EVENT").apply {
                putExtra("lux", currentLux)
                putExtra("threshold", thresholdLux)
                putExtra("exceeded", exceeded)
                setPackage(appContext.packageName)
            }
            appContext.sendBroadcast(intent)
        }

        val urlStr = prefs.webhookUrl
        if (urlStr.isNotBlank()) {
            Thread {
                try {
                    val url = URL(urlStr)
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        setRequestProperty("Content-Type", "application/json; utf-8")
                        doOutput = true
                        connectTimeout = 3000
                        readTimeout = 3000
                    }
                    val json = String.format(
                        Locale.US,
                        "{\"event\":\"lux_threshold\",\"lux\":%.2f,\"threshold\":%.2f,\"exceeded\":%b,\"timestamp_ms\":%d}",
                        currentLux,
                        thresholdLux,
                        exceeded,
                        System.currentTimeMillis()
                    )
                    conn.outputStream.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    }
                    conn.responseCode
                    conn.disconnect()
                } catch (_: Exception) {
                }
            }.start()
        }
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
