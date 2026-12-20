package com.example.lightsensorapp.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.lightsensorapp.audio.AudioLightFinder
import com.example.lightsensorapp.data.local.LightDatabase
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.OrientationState
import com.example.lightsensorapp.data.model.PresetEvaluation
import com.example.lightsensorapp.data.model.PresetProfile
import com.example.lightsensorapp.data.model.ReadingStats
import com.example.lightsensorapp.data.model.SensorCapabilities
import com.example.lightsensorapp.data.model.SparklineOverlay
import com.example.lightsensorapp.data.model.StabilityMetrics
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
import com.example.lightsensorapp.util.DailyLightSummary
import com.example.lightsensorapp.util.FusionAnalytics
import com.example.lightsensorapp.util.PolarRadarData
import com.example.lightsensorapp.util.PresetEvaluator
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiEvent {
    data class ShareCsv(val uri: Uri, val count: Int) : UiEvent
    data class ShowMessage(val message: String) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class LightViewModel(
    private val appContext: Context,
    private val repository: LightRepository,
    private val sensorManager: LightSensorManager,
    private val fusionMonitor: EnvironmentFusionMonitor,
    private val preferences: AppPreferences,
    private val alertNotifier: AlertNotifier,
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val currentTimeMs: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    val isSensorAvailable: Boolean = sensorManager.isSensorAvailable
    val capabilities: SensorCapabilities = fusionMonitor.capabilities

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

    private val _proximityDistanceCm = MutableStateFlow<Float?>(null)
    val proximityDistanceCm: StateFlow<Float?> = _proximityDistanceCm.asStateFlow()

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

    private val _radarResetTimestampMs = MutableStateFlow(0L)
    private val _liveRadarSamples = MutableStateFlow<List<LightReading>>(emptyList())
    private val _dliRefreshTick = MutableStateFlow(0L)

    val polarRadarData: StateFlow<PolarRadarData> = combine(
        repository.allReadingsAscending,
        _liveRadarSamples,
        _radarResetTimestampMs
    ) { dbReadings, liveReadings, resetTs ->
        val combined = ArrayList<LightReading>(dbReadings.size + liveReadings.size)
        dbReadings.forEach { if (it.timestamp >= resetTs && it.azimuthDeg != null && !it.proximityCovered) combined.add(it) }
        combined.addAll(liveReadings)
        SpatialAnalytics.computePolarRadar(combined, resetTs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SpatialAnalytics.computePolarRadar(emptyList(), 0L)
    )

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

    val chartReadings: StateFlow<List<LightReading>> = combine(
        _selectedWindow,
        repository.latestTimestamp
    ) { window, latestTs -> window to latestTs }
        .flatMapLatest { (window, latestTs) ->
            val durationMs = window.durationMs
            when {
                latestTs == null -> flowOf(emptyList())
                durationMs == null -> repository.allReadingsAscending
                else -> repository.getReadingsSince((latestTs - durationMs).coerceAtLeast(0L))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val windowStats: StateFlow<ReadingStats> = combine(
        _selectedWindow,
        repository.latestTimestamp,
        _ignoreCoveredReadings
    ) { window, latestTs, excludeCovered -> Triple(window, latestTs, excludeCovered) }
        .flatMapLatest { (window, latestTs, excludeCovered) ->
            val durationMs = window.durationMs
            when {
                latestTs == null -> flowOf(ReadingStats())
                durationMs == null -> repository.getOverallStats(excludeCovered)
                else -> repository.getStatsSince(
                    sinceTimestamp = (latestTs - durationMs).coerceAtLeast(0L),
                    excludeCovered = excludeCovered
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ReadingStats()
        )

    val peakDirectionalReading: StateFlow<LightReading?> =
        repository.peakDirectionalReading
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = null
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

    val recentHistory: StateFlow<List<LightReading>> =
        repository.getRecentReadings(HISTORY_DISPLAY_LIMIT)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = emptyList()
            )

    val totalReadingCount: StateFlow<Int> =
        repository.readingCount
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = 0
            )

    val coveredReadingCount: StateFlow<Int> =
        repository.coveredReadingCount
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
    private val rollingSamples = ArrayDeque<FusionAnalytics.LuxMotionSample>()

    init {
        if (isSensorAvailable) {
            observeLightSensor()
        }
        observeSecondarySensors()
        startLiveFusionTicker()
    }

    private fun observeLightSensor() {
        viewModelScope.launch {
            sensorManager.getLightSensorFlow()
                .catch { /* Sensor stream ended or unavailable */ }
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
                    .collect { update ->
                        _isProximityCovered.value = update.isCovered
                        _proximityDistanceCm.value = update.distanceCm
                    }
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

                    // Keep live radar sweep responsive even when DB recording is paused.
                    val azimuth = _orientation.value.azimuthDeg
                    if (!covered && azimuth != null && !isRecording.value) {
                        val sample = LightReading(
                            timestamp = currentTimeMs(),
                            lux = lux,
                            proximityCovered = false,
                            pitchDeg = _orientation.value.pitchDeg,
                            azimuthDeg = azimuth
                        )
                        val updated = (_liveRadarSamples.value + sample).takeLast(MAX_LIVE_RADAR_SAMPLES)
                        _liveRadarSamples.value = updated
                    }
                }
                if (tickCount % 60 == 0) {
                    _dliRefreshTick.value += 1L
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
            alertNotifier.evaluateThreshold(
                currentLux = calibrated,
                thresholdLux = _thresholdLux.value,
                alertEnabled = _alertEnabled.value,
                suppressedByCover = suppressed
            )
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
            val calibrated = AppPreferences.applyCalibration(
                rawLux = _rawLux.value,
                multiplier = clamped,
                offset = _calibrationOffset.value
            )
            applyCalibratedLux(calibrated)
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
            val calibrated = AppPreferences.applyCalibration(
                rawLux = _rawLux.value,
                multiplier = _calibrationMultiplier.value,
                offset = clamped
            )
            applyCalibratedLux(calibrated)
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

    fun toggleAudioFinder() {
        setAudioFinderEnabled(!_audioFinderEnabled.value)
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
            val suppressed = _isProximityCovered.value && _ignoreCoveredReadings.value
            alertNotifier.evaluateThreshold(
                currentLux = _currentLux.value,
                thresholdLux = _thresholdLux.value,
                alertEnabled = true,
                suppressedByCover = suppressed
            )
        }
    }

    fun setThresholdLux(value: Float) {
        if (value.isNaN() || !value.isFinite()) return
        val clamped = value.coerceIn(MIN_THRESHOLD_LUX, MAX_THRESHOLD_LUX)
        _thresholdLux.value = clamped
        preferences.thresholdLux = clamped
        if (_alertEnabled.value && _hasReading.value && !LightRecordingService.isRunning.value) {
            val suppressed = _isProximityCovered.value && _ignoreCoveredReadings.value
            alertNotifier.evaluateThreshold(
                currentLux = _currentLux.value,
                thresholdLux = clamped,
                alertEnabled = true,
                suppressedByCover = suppressed
            )
        }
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
        if (isRecording.value) {
            stopRecording()
        } else {
            startRecording()
        }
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
        samplingJob?.cancel()
        samplingJob = viewModelScope.launch {
            if (!_hasReading.value) {
                _hasReading.first { it }
            }

            var nextTickElapsed = elapsedRealtimeMs()
            while (isActive) {
                val lux = _currentLux.value
                val covered = _isProximityCovered.value
                val orient = _orientation.value
                val reading = LightReading(
                    timestamp = currentTimeMs(),
                    lux = lux,
                    proximityCovered = covered,
                    pitchDeg = orient.pitchDeg,
                    azimuthDeg = orient.azimuthDeg,
                    motionScore = _motionScore.value,
                    batteryTempC = _batteryTempC.value,
                    environmentLabel = FusionAnalytics.classifyEnvironment(lux, covered)
                )
                repository.insertReading(reading)

                nextTickElapsed += SAMPLING_INTERVAL_MS
                val now = elapsedRealtimeMs()
                if (now - nextTickElapsed > SAMPLING_INTERVAL_MS) {
                    nextTickElapsed = now + SAMPLING_INTERVAL_MS
                }
                val delayMs = (nextTickElapsed - now).coerceAtLeast(0L)
                delay(delayMs)
            }
        }
    }

    private fun stopLocalRecording() {
        samplingJob?.cancel()
        samplingJob = null
        _isLocalRecording.value = false
    }

    fun clearReadings() {
        viewModelScope.launch {
            repository.clearAll()
            resetRadar()
        }
    }

    fun exportReadingsCsv() {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    val snapshot = repository.getAllReadingsSnapshot()
                    if (snapshot.isEmpty()) {
                        null
                    } else {
                        val uri = CsvExporter.exportReadingsToCache(appContext, snapshot)
                        uri to snapshot.size
                    }
                }
                if (result == null) {
                    _events.emit(UiEvent.ShowMessage("No readings to export yet."))
                } else {
                    _events.emit(UiEvent.ShareCsv(result.first, result.second))
                }
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Export failed: ${e.message ?: "unknown error"}"))
            } finally {
                _isExporting.value = false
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
                val repository = LightRepository(database.lightDao())
                val sensorManager = LightSensorManager(appContext)
                val fusionMonitor = EnvironmentFusionMonitor(appContext)
                val preferences = AppPreferences(appContext)
                val alertNotifier = AlertNotifier(appContext)
                return LightViewModel(
                    appContext = appContext,
                    repository = repository,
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
        const val SAMPLING_INTERVAL_MS = 1_000L
        const val HISTORY_DISPLAY_LIMIT = 100
        const val STABILITY_WINDOW_MS = 6_000L
        const val MAX_LIVE_RADAR_SAMPLES = 720
        const val MIN_THRESHOLD_LUX = 1f
        const val MAX_THRESHOLD_LUX = 100_000f
    }
}
