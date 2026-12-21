package com.example.lightsensorapp.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.lightsensorapp.MainActivity
import com.example.lightsensorapp.R
import com.example.lightsensorapp.data.local.LightDatabase
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.OrientationState
import com.example.lightsensorapp.data.model.SamplingMode
import com.example.lightsensorapp.data.model.ThermalRiskLevel
import com.example.lightsensorapp.data.preferences.AppPreferences
import com.example.lightsensorapp.data.repository.LightRepository
import com.example.lightsensorapp.sensor.EnvironmentFusionMonitor
import com.example.lightsensorapp.sensor.LightSensorManager
import com.example.lightsensorapp.util.AlertNotifier
import com.example.lightsensorapp.util.FusionAnalytics
import com.example.lightsensorapp.util.SamplingPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class LightRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var repository: LightRepository
    private lateinit var sensorManager: LightSensorManager
    private lateinit var fusionMonitor: EnvironmentFusionMonitor
    private lateinit var preferences: AppPreferences
    private lateinit var alertNotifier: AlertNotifier
    private val samplingPolicy = SamplingPolicy()

    private val sensorJobs = mutableListOf<Job>()
    private var samplingJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile private var latestCovered: Boolean = false
    @Volatile private var latestOrientation: OrientationState = OrientationState()
    @Volatile private var latestMotionScore: Float? = null
    @Volatile private var latestBatteryTempC: Float? = null
    private var highLuxDurationSec: Int = 0

    override fun onCreate() {
        super.onCreate()
        val database = LightDatabase.getDatabase(applicationContext)
        repository = LightRepository(database.lightDao(), database.sessionDao())
        sensorManager = LightSensorManager(applicationContext)
        fusionMonitor = EnvironmentFusionMonitor(applicationContext)
        preferences = AppPreferences(applicationContext)
        alertNotifier = AlertNotifier(applicationContext)
        ensureRecordingChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRecordingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                startForegroundRecording()
                return START_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundRecording() {
        val initialNotification = buildNotification(
            text = if (_hasReading.value) formatNotificationLux(_currentLux.value, null) else "Waiting for light sensor..."
        )
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            initialNotification,
            serviceType
        )

        if (!sensorManager.isSensorAvailable) {
            stopRecordingAndSelf()
            return
        }

        if (_isRunning.value) return
        _isRunning.value = true
        highLuxDurationSec = 0
        samplingPolicy.reset()
        acquireWakeLock()

        cancelSensorJobs()

        sensorJobs += serviceScope.launch {
            sensorManager.getLightSensorFlow()
                .catch { /* Sensor stream ended */ }
                .collect { raw ->
                    if (!raw.isNaN() && raw.isFinite()) {
                        val calibrated = AppPreferences.applyCalibration(
                            rawLux = raw.coerceAtLeast(0f),
                            multiplier = preferences.calibrationMultiplier,
                            offset = preferences.calibrationOffset
                        )
                        _currentLux.value = calibrated
                        _hasReading.value = true
                        val suppressed = latestCovered && preferences.ignoreCoveredReadings
                        val envLabel = FusionAnalytics.classifyEnvironment(calibrated, latestCovered)
                        alertNotifier.evaluateThreshold(
                            currentLux = calibrated,
                            thresholdLux = preferences.thresholdLux,
                            alertEnabled = preferences.alertEnabled,
                            suppressedByCover = suppressed
                        )
                        alertNotifier.evaluateRules(calibrated, envLabel, suppressed)
                    }
                }
        }

        if (fusionMonitor.capabilities.hasProximity) {
            sensorJobs += serviceScope.launch {
                fusionMonitor.observeProximity()
                    .catch { /* Unavailable */ }
                    .collect { update -> latestCovered = update.isCovered }
            }
        }

        if (fusionMonitor.capabilities.hasOrientation) {
            sensorJobs += serviceScope.launch {
                fusionMonitor.observeOrientation()
                    .catch { /* Unavailable */ }
                    .collect { state -> latestOrientation = state }
            }
        }

        if (fusionMonitor.capabilities.hasMotion) {
            sensorJobs += serviceScope.launch {
                fusionMonitor.observeMotionScore()
                    .catch { /* Unavailable */ }
                    .collect { score -> latestMotionScore = score }
            }
        }

        sensorJobs += serviceScope.launch {
            fusionMonitor.observeBatteryTempC()
                .catch { /* Unavailable */ }
                .collect { temp -> latestBatteryTempC = temp }
        }

        samplingJob?.cancel()
        samplingJob = serviceScope.launch {
            if (!_hasReading.value) {
                _hasReading.first { it }
            }

            var lastSavedElapsedMs: Long? = null
            var prevLux: Float? = null
            while (isActive) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val actualIntervalMs = if (lastSavedElapsedMs == null) {
                    SamplingPolicy.STRICT_INTERVAL_MS
                } else {
                    (nowElapsed - lastSavedElapsedMs).coerceIn(500L, 60_000L)
                }

                val activeSessionId = repository.ensureSessionExists(preferences.activeSessionId)
                if (activeSessionId != preferences.activeSessionId) {
                    preferences.activeSessionId = activeSessionId
                }

                val lux = _currentLux.value
                val covered = latestCovered
                val orientation = latestOrientation
                val motion = latestMotionScore
                val tempC = latestBatteryTempC
                val envLabel = FusionAnalytics.classifyEnvironment(lux, covered)
                val autoPause = preferences.autoPauseCorrupted

                val isCorrupted = autoPause && (
                    covered ||
                    (orientation.pitchDeg != null && orientation.pitchDeg < -70f) ||
                    (prevLux != null && prevLux!! > 0f && lux > prevLux!! * 10f && (motion == null || motion < 15f))
                )

                if (!covered && lux > FusionAnalytics.DIRECT_SUN_LUX) {
                    highLuxDurationSec += (actualIntervalMs / 1000L).toInt().coerceAtLeast(1)
                } else {
                    highLuxDurationSec = 0
                }
                val riskLevel = FusionAnalytics.evaluateThermalRisk(
                    lux = lux,
                    batteryTempC = tempC,
                    isCovered = covered,
                    highLuxDurationSec = highLuxDurationSec
                )
                alertNotifier.evaluateThermalWarning(
                    isHighRisk = riskLevel == ThermalRiskLevel.HIGH,
                    currentLux = lux,
                    batteryTempC = tempC
                )

                if (!isCorrupted) {
                    val reading = LightReading(
                        timestamp = System.currentTimeMillis(),
                        lux = lux,
                        proximityCovered = covered,
                        pitchDeg = orientation.pitchDeg,
                        azimuthDeg = orientation.azimuthDeg,
                        motionScore = motion,
                        batteryTempC = tempC,
                        environmentLabel = envLabel,
                        sessionId = activeSessionId,
                        sampleIntervalMs = actualIntervalMs
                    )
                    repository.insertReading(reading)
                    samplingPolicy.markSaved(lux)
                    lastSavedElapsedMs = nowElapsed
                    prevLux = lux
                }

                val mode = currentSamplingMode()
                val targetIntervalMs = samplingPolicy.nextTargetIntervalMs(mode, lux, motion)
                _currentIntervalMs.value = targetIntervalMs

                val intervalTag = if (targetIntervalMs >= SamplingPolicy.ECO_INTERVAL_MS) "Eco 10s" else "1s"
                val statusSuffix = when {
                    covered -> "Covered • $intervalTag"
                    riskLevel == ThermalRiskLevel.HIGH -> "Thermal Risk!"
                    preferences.alertEnabled && lux > preferences.thresholdLux -> "Above threshold"
                    else -> "$envLabel • $intervalTag"
                }
                updateNotification(formatNotificationLux(lux, statusSuffix))

                var waitedMs = 0L
                while (isActive && waitedMs < targetIntervalMs) {
                    delay(SamplingPolicy.STRICT_INTERVAL_MS)
                    waitedMs += SamplingPolicy.STRICT_INTERVAL_MS
                    if (samplingPolicy.shouldWakeEarly(currentSamplingMode(), _currentLux.value, latestMotionScore)) {
                        break
                    }
                }
            }
        }
    }

    private fun currentSamplingMode(): SamplingMode {
        return preferences.samplingModeName
            ?.let { name -> SamplingMode.entries.firstOrNull { it.name == name } }
            ?: SamplingMode.STRICT_1S
    }

    private fun cancelSensorJobs() {
        sensorJobs.forEach { it.cancel() }
        sensorJobs.clear()
    }

    private fun stopRecordingAndSelf() {
        samplingJob?.cancel()
        samplingJob = null
        cancelSensorJobs()
        _isRunning.value = false
        _hasReading.value = false
        _currentIntervalMs.value = SamplingPolicy.STRICT_INTERVAL_MS
        highLuxDurationSec = 0
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        samplingJob?.cancel()
        cancelSensorJobs()
        _isRunning.value = false
        _hasReading.value = false
        _currentIntervalMs.value = SamplingPolicy.STRICT_INTERVAL_MS
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        if (wakeLock == null) {
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "LightSensorApp::RecordingWakeLock"
            ).apply {
                setReferenceCounted(false)
            }
        }
        if (wakeLock?.isHeld == false) {
            wakeLock?.acquire(MAX_WAKE_LOCK_MS)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock ->
            if (lock.isHeld) {
                lock.release()
            }
        }
    }

    private fun ensureRecordingChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.recording_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.recording_channel_description)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LightRecordingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQUEST_CODE_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_light)
            .setContentTitle("Recording Light Sensor")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentIntent)
            .addAction(
                R.drawable.ic_notification_light,
                getString(R.string.action_stop),
                stopPendingIntent
            )
            .build()
    }

    private fun formatNotificationLux(lux: Float, suffix: String?): String {
        return if (suffix.isNullOrBlank()) {
            String.format(Locale.getDefault(), "%.1f lux • Sampling", lux)
        } else {
            String.format(Locale.getDefault(), "%.1f lux • %s", lux, suffix)
        }
    }

    companion object {
        const val CHANNEL_ID = "lux_recording_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.example.lightsensorapp.action.START_RECORDING"
        const val ACTION_STOP = "com.example.lightsensorapp.action.STOP_RECORDING"

        private const val REQUEST_CODE_OPEN = 100
        private const val REQUEST_CODE_STOP = 101
        private const val MAX_WAKE_LOCK_MS = 12 * 60 * 60 * 1000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _currentLux = MutableStateFlow(0f)
        val currentLux: StateFlow<Float> = _currentLux.asStateFlow()

        private val _hasReading = MutableStateFlow(false)
        val hasReading: StateFlow<Boolean> = _hasReading.asStateFlow()

        private val _currentIntervalMs = MutableStateFlow(SamplingPolicy.STRICT_INTERVAL_MS)
        val currentIntervalMs: StateFlow<Long> = _currentIntervalMs.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, LightRecordingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LightRecordingService::class.java)
            context.stopService(intent)
        }
    }
}
