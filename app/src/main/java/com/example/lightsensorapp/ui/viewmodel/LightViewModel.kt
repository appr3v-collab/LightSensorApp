package com.example.lightsensorapp.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.lightsensorapp.audio.AudioLightFinder
import com.example.lightsensorapp.data.local.LightDatabase
import com.example.lightsensorapp.data.local.SpotReadingDao
import com.example.lightsensorapp.data.model.AutomationRule
import com.example.lightsensorapp.data.model.SpotReadingEntity
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.LightUnit
import com.example.lightsensorapp.data.model.OrientationState
import com.example.lightsensorapp.data.model.PresetEvaluation
import com.example.lightsensorapp.data.model.PresetProfile
import com.example.lightsensorapp.data.model.ReadingStats
import com.example.lightsensorapp.data.model.SamplingMode
import com.example.lightsensorapp.data.model.SensorCapabilities
import com.example.lightsensorapp.data.model.SessionEntity
import com.example.lightsensorapp.data.model.SparklineOverlay
import com.example.lightsensorapp.data.model.StabilityMetrics
import com.example.lightsensorapp.data.model.StabilityStatus
import com.example.lightsensorapp.data.model.ThermalRiskLevel
import com.example.lightsensorapp.data.model.ThermalState
import com.example.lightsensorapp.data.model.TimeWindow
import com.example.lightsensorapp.data.preferences.AppPreferences
import com.example.lightsensorapp.data.repository.LightRepository
import com.example.lightsensorapp.sensor.EnvironmentFusionMonitor
import com.example.lightsensorapp.sensor.LightSensorManager
import com.example.lightsensorapp.service.LightRecordingService
import com.example.lightsensorapp.util.AlertNotifier
import com.example.lightsensorapp.util.CsvExporter
import com.example.lightsensorapp.util.SummaryReportGenerator
import com.example.lightsensorapp.util.DailyLightSummary
import com.example.lightsensorapp.util.FusionAnalytics
import com.example.lightsensorapp.util.PolarRadarData
import com.example.lightsensorapp.util.PresetEvaluator
import com.example.lightsensorapp.util.SamplingPolicy
import com.example.lightsensorapp.util.SpatialAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PlantTier(val label: String, val targetHours: Float, val minLux: Float) {
    FOLIAGE("Low-Light Foliage (4h @ ≥500 lx)", 4.0f, 500f),
    TROPICAL("Tropical / Indoor (6h @ ≥1,000 lx)", 6.0f, 1000f),
    SUCCULENTS("Succulents / Seedlings (8h @ ≥3,000 lx)", 8.0f, 3000f)
}

data class WorkspaceCoachingInfo(
    val insight: String,
    val avgLux: Float,
    val hasFlicker: Boolean
)

data class CircadianInfo(
    val eml: Float,
    val score: Int,
    val headline: String,
    val tips: List<String>
)

enum class VltStep {
    IDLE, MEASURING_REF, REF_CAPTURED, MEASURING_FILTERED, COMPLETED
}

data class VltResult(
    val referenceLux: Float,
    val filteredLux: Float,
    val vltPercent: Float,
    val blockedPercent: Float,
    val luxLoss: Float,
    val rating: String
)

data class VltTestState(
    val step: VltStep = VltStep.IDLE,
    val referenceLux: Float? = null,
    val filteredLux: Float? = null,
    val isMeasuring: Boolean = false,
    val result: VltResult? = null
)

sealed interface UiEvent {
    data class ShareCsv(val uri: Uri, val count: Int, val label: String) : UiEvent
    data class ShareReport(val uri: Uri, val title: String, val mimeType: String, val description: String) : UiEvent
    data class ShowMessage(val message: String) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class LightViewModel(
    private val appContext: Context,
    private val repository: LightRepository,
    private val spotReadingDao: SpotReadingDao,
    private val sensorManager: LightSensorManager,
    private val fusionMonitor: EnvironmentFusionMonitor,
    private val preferences: AppPreferences,
    private val alertNotifier: AlertNotifier,
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val currentTimeMs: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    val isSensorAvailable: Boolean = sensorManager.isSensorAvailable
    val capabilities: SensorCapabilities = fusionMonitor.capabilities

    // Sessions
    val allSessions: StateFlow<List<SessionEntity>> =
        repository.allSessions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _activeSessionId = MutableStateFlow(preferences.activeSessionId)
    val activeSessionId: StateFlow<Long> = _activeSessionId.asStateFlow()

    val activeSession: StateFlow<SessionEntity?> = _activeSessionId
        .flatMapLatest { id -> repository.observeSession(id) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    // Comparison session for Sparkline overlay
    private val _compareEnabled = MutableStateFlow(false)
    val compareEnabled: StateFlow<Boolean> = _compareEnabled.asStateFlow()

    private val _compareSessionId = MutableStateFlow<Long?>(null)
    val compareSessionId: StateFlow<Long?> = _compareSessionId.asStateFlow()

    val compareReadings: StateFlow<List<LightReading>> = combine(
        _compareEnabled,
        _compareSessionId,
        _activeSessionId
    ) { enabled, cmpId, activeId ->
        if (enabled && cmpId != null && cmpId != activeId) cmpId else null
    }.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.getAllReadingsForSessionAscending(id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    // Sampling Mode
    private val _samplingMode = MutableStateFlow(
        preferences.samplingModeName
            ?.let { name -> SamplingMode.entries.firstOrNull { it.name == name } }
            ?: SamplingMode.STRICT_1S
    )
    val samplingMode: StateFlow<SamplingMode> = _samplingMode.asStateFlow()

    private val _localIntervalMs = MutableStateFlow(SamplingPolicy.STRICT_INTERVAL_MS)
    val currentSamplingIntervalMs: StateFlow<Long> = combine(
        LightRecordingService.isRunning,
        LightRecordingService.currentIntervalMs,
        _localIntervalMs
    ) { serviceRunning, serviceInterval, localInterval ->
        if (serviceRunning) serviceInterval else localInterval
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SamplingPolicy.STRICT_INTERVAL_MS
    )

    // Live Lux & Calibration
    private val _rawLux = MutableStateFlow(0f)
    val rawLux: StateFlow<Float> = _rawLux.asStateFlow()

    private val _currentLux = MutableStateFlow(0f)
    val currentLux: StateFlow<Float> = _currentLux.asStateFlow()

    private val _calibrationMultiplier = MutableStateFlow(preferences.calibrationMultiplier)
    val calibrationMultiplier: StateFlow<Float> = _calibrationMultiplier.asStateFlow()

    private val _calibrationOffset = MutableStateFlow(preferences.calibrationOffset)
    val calibrationOffset: StateFlow<Float> = _calibrationOffset.asStateFlow()

    val isCalibrationActive: StateFlow<Boolean> = combine(
        _calibrationMultiplier,
        _calibrationOffset
    ) { multiplier, offset ->
        AppPreferences.isCalibrationActive(multiplier, offset)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppPreferences.isCalibrationActive(
            preferences.calibrationMultiplier,
            preferences.calibrationOffset
        )
    )

    // Audio Light Finder
    private val audioLightFinder = AudioLightFinder()

    private val _audioFinderEnabled = MutableStateFlow(false)
    val audioFinderEnabled: StateFlow<Boolean> = _audioFinderEnabled.asStateFlow()

    private val _audioFrequencyHz = MutableStateFlow(AudioLightFinder.MIN_FREQ_HZ.toFloat())
    val audioFrequencyHz: StateFlow<Float> = _audioFrequencyHz.asStateFlow()

    private val _hasReading = MutableStateFlow(false)
    val hasReading: StateFlow<Boolean> = _hasReading.asStateFlow()

    // Secondary sensor fusion states
    private val _isProximityCovered = MutableStateFlow(false)
    val isProximityCovered: StateFlow<Boolean> = _isProximityCovered.asStateFlow()

    private val _ignoreCoveredReadings = MutableStateFlow(preferences.ignoreCoveredReadings)
    val ignoreCoveredReadings: StateFlow<Boolean> = _ignoreCoveredReadings.asStateFlow()

    private val _orientation = MutableStateFlow(OrientationState())
    val orientation: StateFlow<OrientationState> = _orientation.asStateFlow()

    private val _motionScore = MutableStateFlow<Float?>(null)
    val motionScore: StateFlow<Float?> = _motionScore.asStateFlow()

    private val _batteryTempC = MutableStateFlow<Float?>(null)
    val batteryTempC: StateFlow<Float?> = _batteryTempC.asStateFlow()

    private val _stabilityMetrics = MutableStateFlow(StabilityMetrics())
    val stabilityMetrics: StateFlow<StabilityMetrics> = _stabilityMetrics.asStateFlow()

    private val _highLuxDurationSec = MutableStateFlow(0)

    val thermalState: StateFlow<ThermalState> = combine(
        _currentLux,
        _batteryTempC,
        _isProximityCovered,
        _highLuxDurationSec
    ) { lux, tempC, covered, highLuxSec ->
        ThermalState(
            batteryTempC = tempC,
            environmentLabel = if (_hasReading.value) {
                FusionAnalytics.classifyEnvironment(lux, covered)
            } else {
                "Waiting..."
            },
            riskLevel = if (_hasReading.value) {
                FusionAnalytics.evaluateThermalRisk(
                    lux = lux,
                    batteryTempC = tempC,
                    isCovered = covered,
                    highLuxDurationSec = highLuxSec
                )
            } else {
                ThermalRiskLevel.NORMAL
            },
            highLuxDurationSec = highLuxSec
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ThermalState()
    )

    // Recording & Alerts
    private val _isLocalRecording = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = LightRecordingService.isRunning

    val isRecording: StateFlow<Boolean> = combine(
        _isLocalRecording,
        LightRecordingService.isRunning
    ) { local, service -> local || service }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = LightRecordingService.isRunning.value
        )

    private val _backgroundRecordingEnabled =
        MutableStateFlow(preferences.backgroundRecordingEnabled)
    val backgroundRecordingEnabled: StateFlow<Boolean> = _backgroundRecordingEnabled.asStateFlow()

    private val _alertEnabled = MutableStateFlow(preferences.alertEnabled)
    val alertEnabled: StateFlow<Boolean> = _alertEnabled.asStateFlow()

    private val _thresholdLux = MutableStateFlow(preferences.thresholdLux)
    val thresholdLux: StateFlow<Float> = _thresholdLux.asStateFlow()

    private val _webhookUrl = MutableStateFlow(preferences.webhookUrl)
    val webhookUrl: StateFlow<String> = _webhookUrl.asStateFlow()

    private val _broadcastEnabled = MutableStateFlow(preferences.broadcastEnabled)
    val broadcastEnabled: StateFlow<Boolean> = _broadcastEnabled.asStateFlow()

    private val _automationRules = MutableStateFlow(AutomationRule.listFromJsonString(preferences.automationRulesJson))
    val automationRules: StateFlow<List<AutomationRule>> = _automationRules.asStateFlow()

    fun saveAutomationRule(rule: AutomationRule) {
        val list = _automationRules.value.toMutableList()
        val index = list.indexOfFirst { it.id == rule.id }
        if (index >= 0) {
            list[index] = rule
        } else {
            if (list.size >= 5) {
                viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Maximum 5 automation rules allowed.")) }
                return
            }
            list.add(rule)
        }
        _automationRules.value = list
        preferences.automationRulesJson = AutomationRule.listToJsonString(list)
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Rule saved: ${rule.name}")) }
    }

    fun deleteAutomationRule(ruleId: String) {
        val list = _automationRules.value.filter { it.id != ruleId }
        _automationRules.value = list
        preferences.automationRulesJson = AutomationRule.listToJsonString(list)
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Rule deleted")) }
    }

    private val _vltTestState = MutableStateFlow(VltTestState())
    val vltTestState: StateFlow<VltTestState> = _vltTestState.asStateFlow()

    fun startVltStep1Reference() {
        if (_vltTestState.value.isMeasuring) return
        viewModelScope.launch {
            _vltTestState.value = _vltTestState.value.copy(isMeasuring = true, step = VltStep.MEASURING_REF)
            val samples = mutableListOf<Float>()
            val startTime = elapsedRealtimeMs()
            while (isActive && (elapsedRealtimeMs() - startTime) < 3000L) {
                samples.add(_currentLux.value)
                delay(200L)
            }
            val avgRef = if (samples.isNotEmpty()) samples.average().toFloat() else _currentLux.value
            _vltTestState.value = VltTestState(
                step = VltStep.REF_CAPTURED,
                referenceLux = avgRef,
                isMeasuring = false
            )
            _events.emit(UiEvent.ShowMessage("Reference lux measured: ${String.format(Locale.US, "%.1f", avgRef)} lx"))
        }
    }

    fun startVltStep2Filtered() {
        val ref = _vltTestState.value.referenceLux ?: return
        if (_vltTestState.value.isMeasuring) return
        viewModelScope.launch {
            _vltTestState.value = _vltTestState.value.copy(isMeasuring = true, step = VltStep.MEASURING_FILTERED)
            val samples = mutableListOf<Float>()
            val startTime = elapsedRealtimeMs()
            while (isActive && (elapsedRealtimeMs() - startTime) < 3000L) {
                samples.add(_currentLux.value)
                delay(200L)
            }
            val avgFiltered = if (samples.isNotEmpty()) samples.average().toFloat() else _currentLux.value
            val vlt = if (ref > 0f) (avgFiltered / ref) * 100f else 0f
            val blocked = (100f - vlt).coerceIn(0f, 100f)
            val loss = (ref - avgFiltered).coerceAtLeast(0f)
            val rating = when {
                vlt >= 80f -> "Clear Glass (~85–95%)"
                vlt >= 45f -> "Light Sheer / Tint (~50–75%)"
                vlt >= 10f -> "Solar / Car Tint (~20–45%)"
                else -> "Blackout Curtain (<5%)"
            }
            val result = VltResult(ref, avgFiltered, vlt.coerceAtLeast(0f), blocked, loss, rating)
            _vltTestState.value = VltTestState(
                step = VltStep.COMPLETED,
                referenceLux = ref,
                filteredLux = avgFiltered,
                isMeasuring = false,
                result = result
            )
            _events.emit(UiEvent.ShowMessage("VLT computed: ${String.format(Locale.US, "%.1f%%", vlt)}"))
        }
    }

    fun resetVltTest() {
        _vltTestState.value = VltTestState()
    }

    private val _lightUnit = MutableStateFlow(
        preferences.lightUnitName.let { name -> LightUnit.entries.firstOrNull { it.name == name } } ?: LightUnit.LUX
    )
    val lightUnit: StateFlow<LightUnit> = _lightUnit.asStateFlow()

    private val _nightComfortEnabled = MutableStateFlow(preferences.nightComfortEnabled)
    val nightComfortEnabled: StateFlow<Boolean> = _nightComfortEnabled.asStateFlow()

    private val _isNightComfortActive = MutableStateFlow(false)
    val isNightComfortActive: StateFlow<Boolean> = _isNightComfortActive.asStateFlow()

    private val _backupCadence = MutableStateFlow(preferences.backupCadence)
    val backupCadence: StateFlow<String> = _backupCadence.asStateFlow()

    private val _backupUri = MutableStateFlow(preferences.backupUriString)
    val backupUri: StateFlow<String?> = _backupUri.asStateFlow()

    private val _lastBackupTimestamp = MutableStateFlow(preferences.lastBackupTimestamp)
    val lastBackupTimestamp: StateFlow<Long> = _lastBackupTimestamp.asStateFlow()

    private val appPrefs = appContext.getSharedPreferences("light_sensor_prefs", Context.MODE_PRIVATE)

    private val _plantTier = MutableStateFlow(
        appPrefs.getString("plant_tier", "TROPICAL")?.let { name -> PlantTier.entries.firstOrNull { it.name == name } } ?: PlantTier.TROPICAL
    )
    val plantTier: StateFlow<PlantTier> = _plantTier.asStateFlow()

    private val _plantGoalNotifEnabled = MutableStateFlow(appPrefs.getBoolean("plant_goal_notif", true))
    val plantGoalNotifEnabled: StateFlow<Boolean> = _plantGoalNotifEnabled.asStateFlow()

    private val _workspaceCoachNotifEnabled = MutableStateFlow(appPrefs.getBoolean("workspace_coach_notif", true))
    val workspaceCoachNotifEnabled: StateFlow<Boolean> = _workspaceCoachNotifEnabled.asStateFlow()

    fun setPlantTier(tier: PlantTier) {
        _plantTier.value = tier
        appPrefs.edit().putString("plant_tier", tier.name).apply()
    }

    fun setPlantGoalNotifEnabled(enabled: Boolean) {
        _plantGoalNotifEnabled.value = enabled
        appPrefs.edit().putBoolean("plant_goal_notif", enabled).apply()
    }

    fun setWorkspaceCoachNotifEnabled(enabled: Boolean) {
        _workspaceCoachNotifEnabled.value = enabled
        appPrefs.edit().putBoolean("workspace_coach_notif", enabled).apply()
    }

    private val _selectedPresetName = MutableStateFlow(preferences.selectedPresetName ?: "WORKSPACE")
    val selectedPresetName: StateFlow<String> = _selectedPresetName.asStateFlow()

    fun selectPresetName(name: String) {
        _selectedPresetName.value = name
        preferences.selectedPresetName = name
        PresetProfile.entries.firstOrNull { it.name == name }?.let {
            _selectedPreset.value = it
        }
    }

    private val _autoPauseCorruptedEnabled = MutableStateFlow(preferences.autoPauseCorrupted)
    val autoPauseCorruptedEnabled: StateFlow<Boolean> = _autoPauseCorruptedEnabled.asStateFlow()

    fun setAutoPauseCorruptedEnabled(enabled: Boolean) {
        _autoPauseCorruptedEnabled.value = enabled
        preferences.autoPauseCorrupted = enabled
    }

    val circadianInfo: StateFlow<CircadianInfo> = _currentLux.map { lux ->
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val isDaytime = hour in 6..18
        val emlFactor = if (isDaytime) 1.10f else 0.85f
        val eml = lux * emlFactor

        val score = when {
            isDaytime && eml >= 1000f -> 95
            isDaytime && eml >= 250f -> 85
            isDaytime -> 65
            !isDaytime && eml <= 50f -> 90
            else -> 50
        }

        val headline = when {
            !isDaytime && eml > 50f -> "Evening Melatonin Disruption Risk (>50 EML)"
            isDaytime && eml >= 1000f -> "Optimal Morning Bright Light for Alertness"
            isDaytime && eml >= 250f -> "Good Daytime Ambient Lighting"
            else -> "Low Light Level"
        }

        val tips = mutableListOf<String>()
        if (!isDaytime && eml > 50f) {
            tips += "Evening light exposure exceeds 50 EML near bedtime — risk of sleep disruption."
            tips += "Recommendation: Enable Night-Comfort Auto-Theme (moon icon in top bar) to reduce blue glare."
        } else if (isDaytime && eml < 250f) {
            tips += "Daytime EML is low (${String.format(Locale.US, "%.1f", eml)}) — seek brighter windows or workspace lights."
        } else {
            tips += "Circadian lighting exposure aligns well with current time-of-day biological window."
        }

        CircadianInfo(eml, score, headline, tips)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CircadianInfo(0f, 70, "Evaluating circadian exposure...", emptyList())
    )

    fun cleanSessionOutliers() {
        val sessionId = _activeSessionId.value
        viewModelScope.launch(Dispatchers.IO) {
            val readings = repository.getAllReadingsForSessionSnapshot(sessionId)
            var prev: Float? = null
            val valid = mutableListOf<LightReading>()
            val autoPause = _autoPauseCorruptedEnabled.value
            readings.forEach { r ->
                val isSpike = autoPause && prev != null && prev!! > 0f && r.lux > prev!! * 10f && (r.motionScore == null || r.motionScore < 15f)
                val isFaceDown = autoPause && r.pitchDeg != null && r.pitchDeg < -70f
                val isCovered = autoPause && r.proximityCovered
                if (!isCovered && !isFaceDown && !isSpike) {
                    valid.add(r)
                }
                prev = r.lux
            }
            repository.clearSessionReadings(sessionId)
            valid.forEach { repository.insertReading(it) }
            _events.emit(UiEvent.ShowMessage("Cleaned session outliers (${readings.size - valid.size} removed)."))
        }
    }

    private val _dliRefreshTick = MutableStateFlow(0L)

    val plantCompletedHours: StateFlow<Float> = combine(
        repository.allReadingsAscending,
        _plantTier,
        _dliRefreshTick
    ) { readings, tier, _ ->
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        val startOfDayMs = calendar.timeInMillis

        var totalMs = 0L
        readings.forEach { r ->
            if (r.timestamp >= startOfDayMs && !r.proximityCovered && r.lux >= tier.minLux) {
                val interval = if (r.sampleIntervalMs > 0L) r.sampleIntervalMs else 1000L
                totalMs += interval
            }
        }
        (totalMs / 3_600_000.0f).coerceAtMost(tier.targetHours)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = 0f
    )

    val workspaceCoachingInfo: StateFlow<WorkspaceCoachingInfo> = combine(
        repository.allReadingsAscending,
        stabilityMetrics,
        _dliRefreshTick
    ) { readings, stability, _ ->
        val cutoff = currentTimeMs() - 3600_000L
        val recent = readings.filter { it.timestamp >= cutoff && !it.proximityCovered }
        if (recent.isEmpty()) {
            WorkspaceCoachingInfo("Gathering last 60m workspace data...", 0f, false)
        } else {
            val avg = recent.map { it.lux }.average().toFloat()
            val hasFlicker = stability.status == StabilityStatus.AMBIENT_FLICKER && stability.flickerIndex >= 30
            val insight = when {
                hasFlicker -> "High stationary flicker detected (${stability.flickerIndex}/100) — check overhead LED/bulb stability."
                avg < 300f -> String.format(Locale.US, "Last 60m avg: %.0f lx — below 300 lx desk target; consider turning on a task lamp.", avg)
                avg > 750f -> String.format(Locale.US, "Last 60m avg: %.0f lx — above 750 lx glare threshold; consider adjusting blinds or lighting.", avg)
                else -> String.format(Locale.US, "Last 60m avg: %.0f lx — optimal ergonomic workspace comfort.", avg)
            }
            WorkspaceCoachingInfo(insight, avg, hasFlicker)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WorkspaceCoachingInfo("Gathering last 60m workspace data...", 0f, false)
    )

    fun setNightComfortEnabled(enabled: Boolean) {
        _nightComfortEnabled.value = enabled
        preferences.nightComfortEnabled = enabled
        if (!enabled) {
            _isNightComfortActive.value = false
        }
    }

    fun setBackupConfig(uri: Uri?, cadence: String) {
        val uriStr = uri?.toString()
        if (uri != null) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            _backupUri.value = uriStr
            preferences.backupUriString = uriStr
        }
        _backupCadence.value = cadence
        preferences.backupCadence = cadence

        com.example.lightsensorapp.worker.WorkManagerHelper.scheduleAutoBackup(appContext, cadence, _backupUri.value)
        _lastBackupTimestamp.value = preferences.lastBackupTimestamp
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Auto-backup scheduled ($cadence)"))
        }
    }

    fun cycleLightUnit() {
        val next = _lightUnit.value.next()
        _lightUnit.value = next
        preferences.lightUnitName = next.name
    }

    val isThresholdExceeded: StateFlow<Boolean> = combine(
        _hasReading,
        _currentLux,
        _alertEnabled,
        _thresholdLux,
        combine(_isProximityCovered, _ignoreCoveredReadings) { c, i -> c && i }
    ) { hasReading, lux, enabled, threshold, suppressedByCover ->
        hasReading && enabled && !suppressedByCover && lux > threshold
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = false
    )

    private val _selectedWindow = MutableStateFlow(TimeWindow.LAST_1M)
    val selectedWindow: StateFlow<TimeWindow> = _selectedWindow.asStateFlow()

    private val _selectedOverlay = MutableStateFlow(SparklineOverlay.MOTION)
    val selectedOverlay: StateFlow<SparklineOverlay> = _selectedOverlay.asStateFlow()

    private val _selectedPreset = MutableStateFlow(
        preferences.selectedPresetName
            ?.let { name -> PresetProfile.entries.firstOrNull { it.name == name } }
            ?: PresetProfile.WORKSPACE
    )
    val selectedPreset: StateFlow<PresetProfile> = _selectedPreset.asStateFlow()

    // Spatial Radar & DLI
    private val _radarResetTimestampMs = MutableStateFlow(0L)
    private val _liveRadarSamples = MutableStateFlow<List<LightReading>>(emptyList())

    val chartReadings: StateFlow<List<LightReading>> = combine(
        _activeSessionId,
        _selectedWindow
    ) { sessionId, window -> sessionId to window }
        .flatMapLatest { (sessionId, window) ->
            val durationMs = window.durationMs
            if (durationMs == null) {
                repository.getAllReadingsForSessionAscending(sessionId)
            } else {
                repository.getLatestTimestampForSession(sessionId).flatMapLatest { latestTs ->
                    if (latestTs == null) flowOf(emptyList())
                    else repository.getReadingsForSessionSince(
                        sessionId = sessionId,
                        sinceTimestamp = (latestTs - durationMs).coerceAtLeast(0L)
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val windowStats: StateFlow<ReadingStats> = combine(
        _activeSessionId,
        _selectedWindow,
        _ignoreCoveredReadings
    ) { sessionId, window, excludeCovered -> Triple(sessionId, window, excludeCovered) }
        .flatMapLatest { (sessionId, window, excludeCovered) ->
            val durationMs = window.durationMs
            if (durationMs == null) {
                repository.getStatsForSession(sessionId, excludeCovered)
            } else {
                repository.getLatestTimestampForSession(sessionId).flatMapLatest { latestTs ->
                    if (latestTs == null) flowOf(ReadingStats())
                    else repository.getStatsForSessionSince(
                        sessionId = sessionId,
                        sinceTimestamp = (latestTs - durationMs).coerceAtLeast(0L),
                        excludeCovered = excludeCovered
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ReadingStats()
        )

    val peakDirectionalReading: StateFlow<LightReading?> = _activeSessionId
        .flatMapLatest { sessionId -> repository.getPeakDirectionalReadingForSession(sessionId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    val polarRadarData: StateFlow<PolarRadarData> = combine(
        _activeSessionId.flatMapLatest { id -> repository.getAllReadingsForSessionAscending(id) },
        _liveRadarSamples,
        _radarResetTimestampMs
    ) { dbReadings, liveReadings, resetTs ->
        val combined = ArrayList<LightReading>(dbReadings.size + liveReadings.size)
        dbReadings.forEach {
            if (it.timestamp >= resetTs && it.azimuthDeg != null && !it.proximityCovered) combined.add(it)
        }
        combined.addAll(liveReadings)
        SpatialAnalytics.computePolarRadar(combined, resetTs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SpatialAnalytics.computePolarRadar(emptyList(), 0L)
    )

    // DLI spans the past 24 hours across all sessions so full-day exposure stays accurate.
    val dailyLightSummary: StateFlow<DailyLightSummary> = combine(
        repository.allReadingsAscending,
        _dliRefreshTick
    ) { readings, _ ->
        SpatialAnalytics.computeDailyLightSummary(readings, currentTimeMs())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SpatialAnalytics.computeDailyLightSummary(emptyList(), currentTimeMs())
    )

    private data class PresetInputsA(
        val profile: PresetProfile,
        val hasReading: Boolean,
        val lux: Float,
        val isCovered: Boolean
    )

    private data class PresetInputsB(
        val orientation: OrientationState,
        val stability: StabilityMetrics,
        val thermal: ThermalState,
        val peak: LightReading?
    )

    val presetEvaluation: StateFlow<PresetEvaluation> = combine(
        combine(_selectedPreset, _hasReading, _currentLux, _isProximityCovered) { p, h, l, c ->
            PresetInputsA(p, h, l, c)
        },
        combine(_orientation, _stabilityMetrics, thermalState, peakDirectionalReading) { o, s, t, pk ->
            PresetInputsB(o, s, t, pk)
        }
    ) { a, b ->
        PresetEvaluator.evaluate(
            profile = a.profile,
            hasReading = a.hasReading,
            lux = a.lux,
            isCovered = a.isCovered,
            orientation = b.orientation,
            stability = b.stability,
            thermal = b.thermal,
            peakDirectional = b.peak
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PresetEvaluator.evaluate(
            profile = _selectedPreset.value,
            hasReading = false,
            lux = 0f,
            isCovered = false,
            orientation = OrientationState(),
            stability = StabilityMetrics(),
            thermal = ThermalState(),
            peakDirectional = null
        )
    )

    val recentHistory: StateFlow<List<LightReading>> = _activeSessionId
        .flatMapLatest { id -> repository.getRecentReadingsForSession(id, HISTORY_DISPLAY_LIMIT) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val sessionReadingCount: StateFlow<Int> = _activeSessionId
        .flatMapLatest { id -> repository.getReadingCountForSession(id) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = 0
        )

    val totalReadingCount: StateFlow<Int> = repository.totalReadingCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = 0
        )

    val coveredReadingCount: StateFlow<Int> = _activeSessionId
        .flatMapLatest { id -> repository.getCoveredReadingCountForSession(id) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = 0
        )

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var samplingJob: Job? = null
    private val samplingPolicy = SamplingPolicy()
    private val rollingSamples = ArrayDeque<FusionAnalytics.LuxMotionSample>()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val ensuredId = repository.ensureSessionExists(preferences.activeSessionId)
            preferences.activeSessionId = ensuredId
            _activeSessionId.value = ensuredId
        }
        if (isSensorAvailable) {
            observeLightSensor()
        }
        observeSecondarySensors()
        startLiveFusionTicker()
        startNightComfortHysteresisTicker()
    }

    private fun startNightComfortHysteresisTicker() {
        viewModelScope.launch {
            var lowLuxStartMs = 0L
            var highLuxStartMs = 0L
            while (isActive) {
                delay(1_000L)
                val enabled = _nightComfortEnabled.value
                if (!enabled || !isSensorAvailable) {
                    if (_isNightComfortActive.value) _isNightComfortActive.value = false
                    lowLuxStartMs = 0L
                    highLuxStartMs = 0L
                    continue
                }

                val lux = _currentLux.value
                val now = elapsedRealtimeMs()

                if (lux < 50f) {
                    highLuxStartMs = 0L
                    if (lowLuxStartMs == 0L) lowLuxStartMs = now
                    else if (now - lowLuxStartMs >= 5_000L && !_isNightComfortActive.value) {
                        _isNightComfortActive.value = true
                    }
                } else if (lux > 55f) {
                    lowLuxStartMs = 0L
                    if (highLuxStartMs == 0L) highLuxStartMs = now
                    else if (now - highLuxStartMs >= 5_000L && _isNightComfortActive.value) {
                        _isNightComfortActive.value = false
                    }
                } else {
                    lowLuxStartMs = 0L
                    highLuxStartMs = 0L
                }
            }
        }
    }

    private fun observeLightSensor() {
        viewModelScope.launch {
            sensorManager.getLightSensorFlow()
                .catch { /* Unavailable */ }
                .collect { raw ->
                    if (!raw.isNaN() && raw.isFinite()) {
                        val sanitizedRaw = raw.coerceAtLeast(0f)
                        _rawLux.value = sanitizedRaw
                        val calibrated = AppPreferences.applyCalibration(
                            rawLux = sanitizedRaw,
                            multiplier = _calibrationMultiplier.value,
                            offset = _calibrationOffset.value
                        )
                        applyCalibratedLux(calibrated)
                    }
                }
        }
    }

    private fun observeSecondarySensors() {
        if (capabilities.hasProximity) {
            viewModelScope.launch {
                fusionMonitor.observeProximity()
                    .catch { /* Unavailable */ }
                    .collect { update -> _isProximityCovered.value = update.isCovered }
            }
        }

        if (capabilities.hasOrientation) {
            viewModelScope.launch {
                fusionMonitor.observeOrientation()
                    .catch { /* Unavailable */ }
                    .collect { state -> _orientation.value = state }
            }
        }

        if (capabilities.hasMotion) {
            viewModelScope.launch {
                fusionMonitor.observeMotionScore()
                    .catch { /* Unavailable */ }
                    .collect { score -> _motionScore.value = score }
            }
        }

        viewModelScope.launch {
            fusionMonitor.observeBatteryTempC()
                .catch { /* Unavailable */ }
                .collect { temp -> _batteryTempC.value = temp }
        }
    }

    private fun startLiveFusionTicker() {
        viewModelScope.launch {
            var tickCount = 0
            while (isActive) {
                delay(1_000L)
                tickCount += 1
                if (_hasReading.value) {
                    val lux = _currentLux.value
                    val covered = _isProximityCovered.value
                    recordRollingSample(lux, _motionScore.value)

                    if (!covered && lux > FusionAnalytics.DIRECT_SUN_LUX) {
                        _highLuxDurationSec.value += 1
                    } else {
                        _highLuxDurationSec.value = 0
                    }

                    val risk = FusionAnalytics.evaluateThermalRisk(
                        lux = lux,
                        batteryTempC = _batteryTempC.value,
                        isCovered = covered,
                        highLuxDurationSec = _highLuxDurationSec.value
                    )
                    if (!LightRecordingService.isRunning.value) {
                        alertNotifier.evaluateThermalWarning(
                            isHighRisk = risk == ThermalRiskLevel.HIGH,
                            currentLux = lux,
                            batteryTempC = _batteryTempC.value
                        )
                    }

                    val azimuth = _orientation.value.azimuthDeg
                    if (!covered && azimuth != null && !isRecording.value) {
                        val sample = LightReading(
                            timestamp = currentTimeMs(),
                            lux = lux,
                            proximityCovered = false,
                            pitchDeg = _orientation.value.pitchDeg,
                            azimuthDeg = azimuth
                        )
                        _liveRadarSamples.value =
                            (_liveRadarSamples.value + sample).takeLast(MAX_LIVE_RADAR_SAMPLES)
                    }
                }
                if (tickCount % 60 == 0) {
                    _dliRefreshTick.value += 1L
                }

                if (tickCount % 10 == 0 && _hasReading.value) {
                    val tier = _plantTier.value
                    val completed = plantCompletedHours.value
                    if (completed >= tier.targetHours && _plantGoalNotifEnabled.value) {
                        val todayStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(currentTimeMs()))
                        val lastNotifDate = appPrefs.getString("last_plant_goal_date", "")
                        if (lastNotifDate != todayStr) {
                            appPrefs.edit().putString("last_plant_goal_date", todayStr).apply()
                            _events.emit(UiEvent.ShowMessage("🌱 Plant photoperiod goal reached! (${tier.label})"))
                        }
                    }

                    val coachInfo = workspaceCoachingInfo.value
                    if (_workspaceCoachNotifEnabled.value && (coachInfo.hasFlicker || coachInfo.avgLux < 300f || coachInfo.avgLux > 750f)) {
                        val nowMs = elapsedRealtimeMs()
                        val lastCoachMs = appPrefs.getLong("last_coach_notif_ms", 0L)
                        if (nowMs - lastCoachMs >= 60 * 60 * 1000L) {
                            appPrefs.edit().putLong("last_coach_notif_ms", nowMs).apply()
                            _events.emit(UiEvent.ShowMessage("💡 Ergonomics Coach: ${coachInfo.insight}"))
                        }
                    }
                }
            }
        }
    }

    private fun recordRollingSample(lux: Float, motion: Float?) {
        val now = elapsedRealtimeMs()
        rollingSamples.addLast(
            FusionAnalytics.LuxMotionSample(
                timestampMs = now,
                lux = lux,
                motionScore = motion
            )
        )
        val cutoff = now - STABILITY_WINDOW_MS
        while (rollingSamples.isNotEmpty() && rollingSamples.first().timestampMs < cutoff) {
            rollingSamples.removeFirst()
        }
        _stabilityMetrics.value = FusionAnalytics.evaluateStability(
            samples = rollingSamples.toList(),
            currentMotionScore = motion,
            hasMotionSensor = capabilities.hasMotion
        )
    }

    // Session actions
    fun selectSession(sessionId: Long) {
        if (_activeSessionId.value == sessionId) return
        _activeSessionId.value = sessionId
        preferences.activeSessionId = sessionId
        if (_compareSessionId.value == sessionId) {
            _compareSessionId.value = null
            _compareEnabled.value = false
        }
        samplingPolicy.reset()
        resetRadar()
    }

    fun createNewSession(nameInput: String, notesInput: String = "") {
        viewModelScope.launch {
            val defaultName = "Session " + SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date())
            val finalName = nameInput.trim().ifEmpty { defaultName }
            val newId = withContext(Dispatchers.IO) {
                repository.createSession(finalName, notesInput)
            }
            _activeSessionId.value = newId
            preferences.activeSessionId = newId
            samplingPolicy.reset()
            resetRadar()
            _events.emit(UiEvent.ShowMessage("Started session: $finalName"))
        }
    }

    fun renameActiveSession(newName: String, newNotes: String) {
        val sessionId = _activeSessionId.value
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSessionMeta(sessionId, trimmed, newNotes)
            _events.emit(UiEvent.ShowMessage("Updated session: $trimmed"))
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            val nextId = withContext(Dispatchers.IO) {
                repository.deleteSession(sessionId)
                repository.ensureSessionExists(
                    if (_activeSessionId.value == sessionId) 1L else _activeSessionId.value
                )
            }
            if (_compareSessionId.value == sessionId) {
                _compareSessionId.value = null
                _compareEnabled.value = false
            }
            _activeSessionId.value = nextId
            preferences.activeSessionId = nextId
            samplingPolicy.reset()
            _events.emit(UiEvent.ShowMessage("Session deleted"))
        }
    }

    fun setCompareEnabled(enabled: Boolean) {
        _compareEnabled.value = enabled
        if (enabled && (_compareSessionId.value == null || _compareSessionId.value == _activeSessionId.value)) {
            val fallback = allSessions.value.firstOrNull { it.id != _activeSessionId.value }?.id
            _compareSessionId.value = fallback
            if (fallback == null) {
                _events.tryEmit(UiEvent.ShowMessage("Create another session to compare."))
            }
        }
    }

    fun selectCompareSession(sessionId: Long) {
        if (sessionId == _activeSessionId.value) return
        _compareSessionId.value = sessionId
        _compareEnabled.value = true
    }

    // Sampling mode
    fun setSamplingMode(mode: SamplingMode) {
        _samplingMode.value = mode
        preferences.samplingModeName = mode.name
        if (mode == SamplingMode.STRICT_1S) {
            _localIntervalMs.value = SamplingPolicy.STRICT_INTERVAL_MS
        }
    }

    // UI selectors
    fun selectWindow(window: TimeWindow) {
        _selectedWindow.value = window
    }

    fun selectOverlay(overlay: SparklineOverlay) {
        _selectedOverlay.value = overlay
    }

    fun selectPreset(profile: PresetProfile) {
        _selectedPreset.value = profile
        preferences.selectedPresetName = profile.name
    }

    fun resetRadar() {
        _radarResetTimestampMs.value = currentTimeMs()
        _liveRadarSamples.value = emptyList()
    }

    private fun applyCalibratedLux(calibrated: Float) {
        _currentLux.value = calibrated
        _hasReading.value = true
        val freqHz = AudioLightFinder.luxToFrequencyHz(calibrated)
        _audioFrequencyHz.value = freqHz
        if (_audioFinderEnabled.value) {
            audioLightFinder.setLux(calibrated)
        }
        recordRollingSample(calibrated, _motionScore.value)
        if (!LightRecordingService.isRunning.value) {
            val suppressed = _isProximityCovered.value && _ignoreCoveredReadings.value
            val envLabel = FusionAnalytics.classifyEnvironment(calibrated, _isProximityCovered.value)
            alertNotifier.evaluateThreshold(
                currentLux = calibrated,
                thresholdLux = _thresholdLux.value,
                alertEnabled = _alertEnabled.value,
                suppressedByCover = suppressed
            )
            alertNotifier.evaluateRules(calibrated, envLabel, suppressed)
        }
    }

    fun setCalibrationMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(
            AppPreferences.MIN_CALIBRATION_MULTIPLIER,
            AppPreferences.MAX_CALIBRATION_MULTIPLIER
        )
        _calibrationMultiplier.value = clamped
        preferences.calibrationMultiplier = clamped
        if (_hasReading.value) {
            applyCalibratedLux(
                AppPreferences.applyCalibration(_rawLux.value, clamped, _calibrationOffset.value)
            )
        }
    }

    fun setCalibrationOffset(offset: Float) {
        val clamped = offset.coerceIn(
            AppPreferences.MIN_CALIBRATION_OFFSET,
            AppPreferences.MAX_CALIBRATION_OFFSET
        )
        _calibrationOffset.value = clamped
        preferences.calibrationOffset = clamped
        if (_hasReading.value) {
            applyCalibratedLux(
                AppPreferences.applyCalibration(_rawLux.value, _calibrationMultiplier.value, clamped)
            )
        }
    }

    fun resetCalibration() {
        _calibrationMultiplier.value = AppPreferences.DEFAULT_CALIBRATION_MULTIPLIER
        _calibrationOffset.value = AppPreferences.DEFAULT_CALIBRATION_OFFSET
        preferences.calibrationMultiplier = AppPreferences.DEFAULT_CALIBRATION_MULTIPLIER
        preferences.calibrationOffset = AppPreferences.DEFAULT_CALIBRATION_OFFSET
        if (_hasReading.value) {
            applyCalibratedLux(_rawLux.value)
        }
    }

    fun setAudioFinderEnabled(enabled: Boolean) {
        if (!isSensorAvailable && enabled) return
        if (_audioFinderEnabled.value == enabled) return
        _audioFinderEnabled.value = enabled
        if (enabled) {
            val lux = _currentLux.value
            _audioFrequencyHz.value = AudioLightFinder.luxToFrequencyHz(lux)
            audioLightFinder.start(lux)
        } else {
            audioLightFinder.stop()
        }
    }

    fun setIgnoreCoveredReadings(ignore: Boolean) {
        _ignoreCoveredReadings.value = ignore
        preferences.ignoreCoveredReadings = ignore
        if (_hasReading.value && !LightRecordingService.isRunning.value) {
            alertNotifier.evaluateThreshold(
                currentLux = _currentLux.value,
                thresholdLux = _thresholdLux.value,
                alertEnabled = _alertEnabled.value,
                suppressedByCover = _isProximityCovered.value && ignore
            )
        }
    }

    fun setAlertEnabled(enabled: Boolean) {
        _alertEnabled.value = enabled
        preferences.alertEnabled = enabled
        if (!enabled) {
            alertNotifier.reset()
        } else if (_hasReading.value && !LightRecordingService.isRunning.value) {
            alertNotifier.evaluateThreshold(
                currentLux = _currentLux.value,
                thresholdLux = _thresholdLux.value,
                alertEnabled = true,
                suppressedByCover = _isProximityCovered.value && _ignoreCoveredReadings.value
            )
        }
    }

    fun setThresholdLux(value: Float) {
        if (value.isNaN() || !value.isFinite()) return
        val clamped = value.coerceIn(MIN_THRESHOLD_LUX, MAX_THRESHOLD_LUX)
        _thresholdLux.value = clamped
        preferences.thresholdLux = clamped
        if (_alertEnabled.value && _hasReading.value && !LightRecordingService.isRunning.value) {
            alertNotifier.evaluateThreshold(
                currentLux = _currentLux.value,
                thresholdLux = clamped,
                alertEnabled = true,
                suppressedByCover = _isProximityCovered.value && _ignoreCoveredReadings.value
            )
        }
    }

    fun setWebhookUrl(url: String) {
        _webhookUrl.value = url
        preferences.webhookUrl = url
    }

    fun setBroadcastEnabled(enabled: Boolean) {
        _broadcastEnabled.value = enabled
        preferences.broadcastEnabled = enabled
    }

    fun setBackgroundRecordingEnabled(enabled: Boolean) {
        if (_backgroundRecordingEnabled.value == enabled) return
        _backgroundRecordingEnabled.value = enabled
        preferences.backgroundRecordingEnabled = enabled

        if (!isSensorAvailable) return

        if (enabled && _isLocalRecording.value) {
            stopLocalRecording()
            LightRecordingService.start(appContext)
            _events.tryEmit(UiEvent.ShowMessage("Switched to background recording"))
        } else if (!enabled && LightRecordingService.isRunning.value) {
            LightRecordingService.stop(appContext)
            startLocalRecording()
            _events.tryEmit(UiEvent.ShowMessage("Switched to foreground recording"))
        }
    }

    fun toggleRecording() {
        if (isRecording.value) stopRecording() else startRecording()
    }

    fun startRecording() {
        if (!isSensorAvailable || isRecording.value) return
        if (_backgroundRecordingEnabled.value) {
            LightRecordingService.start(appContext)
        } else {
            startLocalRecording()
        }
    }

    fun stopRecording() {
        stopLocalRecording()
        if (LightRecordingService.isRunning.value) {
            LightRecordingService.stop(appContext)
        }
    }

    private fun startLocalRecording() {
        if (!isSensorAvailable || _isLocalRecording.value) return
        _isLocalRecording.value = true
        samplingPolicy.reset()
        samplingJob?.cancel()
        samplingJob = viewModelScope.launch {
            if (!_hasReading.value) {
                _hasReading.first { it }
            }

            var lastSavedElapsedMs: Long? = null
            var prevLux: Float? = null
            while (isActive) {
                val nowElapsed = elapsedRealtimeMs()
                val actualIntervalMs = if (lastSavedElapsedMs == null) {
                    SamplingPolicy.STRICT_INTERVAL_MS
                } else {
                    (nowElapsed - lastSavedElapsedMs).coerceIn(500L, 60_000L)
                }

                val sessionId = withContext(Dispatchers.IO) {
                    repository.ensureSessionExists(_activeSessionId.value)
                }
                if (sessionId != _activeSessionId.value) {
                    _activeSessionId.value = sessionId
                    preferences.activeSessionId = sessionId
                }

                val lux = _currentLux.value
                val covered = _isProximityCovered.value
                val orient = _orientation.value
                val motion = _motionScore.value
                val autoPause = _autoPauseCorruptedEnabled.value

                val isCorrupted = autoPause && (
                    covered ||
                    (orient.pitchDeg != null && orient.pitchDeg < -70f) ||
                    (prevLux != null && prevLux!! > 0f && lux > prevLux!! * 10f && (motion == null || motion < 15f))
                )

                if (!isCorrupted) {
                    val reading = LightReading(
                        timestamp = currentTimeMs(),
                        lux = lux,
                        proximityCovered = covered,
                        pitchDeg = orient.pitchDeg,
                        azimuthDeg = orient.azimuthDeg,
                        motionScore = motion,
                        batteryTempC = _batteryTempC.value,
                        environmentLabel = FusionAnalytics.classifyEnvironment(lux, covered),
                        sessionId = sessionId,
                        sampleIntervalMs = actualIntervalMs
                    )
                    withContext(Dispatchers.IO) {
                        repository.insertReading(reading)
                    }
                    samplingPolicy.markSaved(lux)
                    lastSavedElapsedMs = nowElapsed
                    prevLux = lux
                }

                val targetIntervalMs = samplingPolicy.nextTargetIntervalMs(_samplingMode.value, lux, motion)
                _localIntervalMs.value = targetIntervalMs

                var waitedMs = 0L
                while (isActive && waitedMs < targetIntervalMs) {
                    delay(SamplingPolicy.STRICT_INTERVAL_MS)
                    waitedMs += SamplingPolicy.STRICT_INTERVAL_MS
                    if (samplingPolicy.shouldWakeEarly(_samplingMode.value, _currentLux.value, _motionScore.value)) {
                        break
                    }
                }
            }
        }
    }

    private fun stopLocalRecording() {
        samplingJob?.cancel()
        samplingJob = null
        _isLocalRecording.value = false
        _localIntervalMs.value = SamplingPolicy.STRICT_INTERVAL_MS
    }

    fun clearActiveSessionReadings() {
        val sessionId = _activeSessionId.value
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.clearSessionReadings(sessionId)
            }
            resetRadar()
        }
    }

    fun bookmarkReading(readingId: Long, note: String?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateBookmarkNote(readingId, note)
            }
            val msg = if (note.isNullOrBlank()) "Bookmark removed" else "Bookmarked: $note"
            _events.emit(UiEvent.ShowMessage(msg))
        }
    }

    fun exportActiveSessionCsv() {
        exportCsvInternal(singleSessionId = _activeSessionId.value)
    }

    fun exportAllSessionsCsv() {
        exportCsvInternal(singleSessionId = null)
    }

    fun exportActiveSessionPng() {
        exportReportInternal(singleSessionId = _activeSessionId.value, isPdf = false)
    }

    fun exportActiveSessionPdf() {
        exportReportInternal(singleSessionId = _activeSessionId.value, isPdf = true)
    }

    private fun exportReportInternal(singleSessionId: Long?, isPdf: Boolean) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    val sessions = repository.getAllSessionsSnapshot()
                    val namesMap = sessions.associate { it.id to it.name }
                    val snapshot = if (singleSessionId != null) {
                        repository.getAllReadingsForSessionSnapshot(singleSessionId)
                    } else {
                        repository.getAllReadingsSnapshot()
                    }
                    if (snapshot.isEmpty()) {
                        null
                    } else {
                        val sessionName = if (singleSessionId != null) namesMap[singleSessionId] ?: "Session $singleSessionId" else "All Sessions"
                        val tag = if (singleSessionId != null) namesMap[singleSessionId] ?: "session_$singleSessionId" else "all_sessions"
                        val presetName = _selectedPreset.value.fullTitle
                        val unit = _lightUnit.value

                        val uri = if (isPdf) {
                            SummaryReportGenerator.generatePdfReport(appContext, snapshot, sessionName, presetName, unit, tag)
                        } else {
                            SummaryReportGenerator.generatePngReport(appContext, snapshot, sessionName, presetName, unit, tag)
                        }
                        val title = if (isPdf) "Light Audit Report (PDF)" else "Visual Summary Report (PNG)"
                        val mime = if (isPdf) "application/pdf" else "image/png"
                        val desc = if (isPdf) "Exported professional audit report PDF for $sessionName." else "Exported high-contrast visual summary PNG for $sessionName."
                        UiEvent.ShareReport(uri, title, mime, desc)
                    }
                }
                if (result == null) {
                    _events.emit(UiEvent.ShowMessage("No readings to export report yet."))
                } else {
                    _events.emit(result)
                }
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Report export failed: ${e.message ?: "unknown error"}"))
            } finally {
                _isExporting.value = false
            }
        }
    }

    private fun exportCsvInternal(singleSessionId: Long?) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    val sessions = repository.getAllSessionsSnapshot()
                    val namesMap = sessions.associate { it.id to it.name }
                    val snapshot = if (singleSessionId != null) {
                        repository.getAllReadingsForSessionSnapshot(singleSessionId)
                    } else {
                        repository.getAllReadingsSnapshot()
                    }
                    if (snapshot.isEmpty()) {
                        null
                    } else {
                        val tag = if (singleSessionId != null) namesMap[singleSessionId] ?: "session_$singleSessionId" else "all_sessions"
                        val label = if (singleSessionId != null) namesMap[singleSessionId] ?: "Light Session" else "All Light Sessions"
                        val uri = CsvExporter.exportReadingsToCache(appContext, snapshot, namesMap, tag)
                        Triple(uri, snapshot.size, label)
                    }
                }
                if (result == null) {
                    _events.emit(UiEvent.ShowMessage("No readings to export yet."))
                } else {
                    _events.emit(UiEvent.ShareCsv(result.first, result.second, result.third))
                }
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Export failed: ${e.message ?: "unknown error"}"))
            } finally {
                _isExporting.value = false
            }
        }
    }

    val spotReadings: StateFlow<List<SpotReadingEntity>> = spotReadingDao.getAllSpotReadings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val distinctSpotLabels: StateFlow<List<String>> = spotReadingDao.getDistinctSpotLabels()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    fun logSpotSnapshot(spotLabel: String) {
        val label = spotLabel.trim().ifEmpty { "Spot ${System.currentTimeMillis() % 10000}" }
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Capturing 3-second stabilized spot reading for '$label'..."))
            val luxSamples = mutableListOf<Float>()
            val azimuthSamples = mutableListOf<Float>()
            val pitchSamples = mutableListOf<Float>()

            for (i in 0..2) {
                luxSamples.add(_currentLux.value)
                _orientation.value.azimuthDeg?.let { azimuthSamples.add(it) }
                _orientation.value.pitchDeg?.let { pitchSamples.add(it) }
                if (i < 2) delay(1_000L)
            }

            val avgLux = if (luxSamples.isNotEmpty()) luxSamples.average().toFloat() else _currentLux.value
            val avgAzimuth = if (azimuthSamples.isNotEmpty()) azimuthSamples.average().toFloat() else _orientation.value.azimuthDeg
            val avgPitch = if (pitchSamples.isNotEmpty()) pitchSamples.average().toFloat() else _orientation.value.pitchDeg
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val envLabel = FusionAnalytics.classifyEnvironment(avgLux, _isProximityCovered.value)

            val entity = SpotReadingEntity(
                spotLabel = label,
                timestamp = currentTimeMs(),
                hourOfDay = hour,
                calibratedLux = avgLux,
                azimuthDeg = avgAzimuth,
                pitchDeg = avgPitch,
                environmentLabel = envLabel
            )

            withContext(Dispatchers.IO) {
                spotReadingDao.insertSpotReading(entity)
            }
            _events.emit(UiEvent.ShowMessage(String.format(Locale.US, "Logged spot '%s': %.1f lx", label, avgLux)))
        }
    }

    fun clearAllSpotReadings() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                spotReadingDao.clearAllSpotReadings()
            }
            _events.emit(UiEvent.ShowMessage("Cleared all spot readings"))
        }
    }

    fun deleteSpotReading(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                spotReadingDao.deleteSpotReading(id)
            }
        }
    }

    override fun onCleared() {
        audioLightFinder.stop()
        _audioFinderEnabled.value = false
        stopLocalRecording()
        super.onCleared()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LightViewModel::class.java)) {
                val appContext = context.applicationContext
                val database = LightDatabase.getDatabase(appContext)
                val repository = LightRepository(database.lightDao(), database.sessionDao())
                val spotReadingDao = database.spotReadingDao()
                val sensorManager = LightSensorManager(appContext)
                val fusionMonitor = EnvironmentFusionMonitor(appContext)
                val preferences = AppPreferences(appContext)
                val alertNotifier = AlertNotifier(appContext)
                return LightViewModel(
                    appContext = appContext,
                    repository = repository,
                    spotReadingDao = spotReadingDao,
                    sensorManager = sensorManager,
                    fusionMonitor = fusionMonitor,
                    preferences = preferences,
                    alertNotifier = alertNotifier
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    companion object {
        const val HISTORY_DISPLAY_LIMIT = 100
        const val STABILITY_WINDOW_MS = 6_000L
        const val MAX_LIVE_RADAR_SAMPLES = 720
        const val MIN_THRESHOLD_LUX = 1f
        const val MAX_THRESHOLD_LUX = 100_000f
    }
}
