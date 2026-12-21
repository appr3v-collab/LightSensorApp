package com.example.lightsensorapp.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.AutomationRule
import com.example.lightsensorapp.data.model.RuleCondition
import com.example.lightsensorapp.data.model.RuleDuration
import com.example.lightsensorapp.data.model.RuleTimeWindowMode
import com.example.lightsensorapp.data.model.PresetProfile
import com.example.lightsensorapp.data.model.PresetStatus
import com.example.lightsensorapp.data.model.SparklineOverlay
import com.example.lightsensorapp.data.model.StabilityStatus
import com.example.lightsensorapp.data.model.ThermalRiskLevel
import com.example.lightsensorapp.data.model.TimeWindow
import com.example.lightsensorapp.data.preferences.AppPreferences
import com.example.lightsensorapp.ui.viewmodel.VltStep
import com.example.lightsensorapp.ui.viewmodel.VltResult
import com.example.lightsensorapp.ui.viewmodel.VltTestState
import com.example.lightsensorapp.ui.theme.AlertContainerDark
import com.example.lightsensorapp.ui.theme.AlertContainerLight
import com.example.lightsensorapp.ui.theme.AlertRed
import com.example.lightsensorapp.ui.theme.AlertRedBright
import com.example.lightsensorapp.ui.theme.AmberPrimary
import com.example.lightsensorapp.ui.theme.OverlayMotionCyan
import com.example.lightsensorapp.ui.theme.OverlayTempCoral
import com.example.lightsensorapp.ui.theme.OverlayTiltViolet
import com.example.lightsensorapp.ui.theme.StatusCoveredSlate
import com.example.lightsensorapp.ui.theme.StatusSteadyGreen
import com.example.lightsensorapp.ui.theme.StatusSteadyGreenLight
import com.example.lightsensorapp.ui.theme.ThermalCautionAmber
import com.example.lightsensorapp.ui.viewmodel.LightViewModel
import com.example.lightsensorapp.ui.viewmodel.UiEvent
import com.example.lightsensorapp.util.CsvExporter
import com.example.lightsensorapp.util.SummaryReportGenerator
import com.example.lightsensorapp.util.FusionAnalytics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LightDashboardScreen(viewModel: LightViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isDark = isSystemInDarkTheme()

    val currentLux by viewModel.currentLux.collectAsState()
    val lightUnit by viewModel.lightUnit.collectAsState()
    val rawLux by viewModel.rawLux.collectAsState()
    val calibrationMultiplier by viewModel.calibrationMultiplier.collectAsState()
    val calibrationOffset by viewModel.calibrationOffset.collectAsState()
    val isCalibrationActive by viewModel.isCalibrationActive.collectAsState()
    val audioFinderEnabled by viewModel.audioFinderEnabled.collectAsState()
    val audioFrequencyHz by viewModel.audioFrequencyHz.collectAsState()
    val hasReading by viewModel.hasReading.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()
    val isServiceRunning by viewModel.isServiceRunning.collectAsState()
    val backgroundRecordingEnabled by viewModel.backgroundRecordingEnabled.collectAsState()
    val alertEnabled by viewModel.alertEnabled.collectAsState()
    val thresholdLux by viewModel.thresholdLux.collectAsState()
    val webhookUrl by viewModel.webhookUrl.collectAsState()
    val broadcastEnabled by viewModel.broadcastEnabled.collectAsState()
    var webhookInput by remember(webhookUrl) { mutableStateOf(webhookUrl) }
    val isThresholdExceeded by viewModel.isThresholdExceeded.collectAsState()
    val isProximityCovered by viewModel.isProximityCovered.collectAsState()
    val ignoreCoveredReadings by viewModel.ignoreCoveredReadings.collectAsState()
    val orientation by viewModel.orientation.collectAsState()
    val stabilityMetrics by viewModel.stabilityMetrics.collectAsState()
    val thermalState by viewModel.thermalState.collectAsState()
    val peakDirectional by viewModel.peakDirectionalReading.collectAsState()
    val polarRadarData by viewModel.polarRadarData.collectAsState()
    val dailyLightSummary by viewModel.dailyLightSummary.collectAsState()
    val selectedPreset by viewModel.selectedPreset.collectAsState()
    val presetEvaluation by viewModel.presetEvaluation.collectAsState()
    val selectedWindow by viewModel.selectedWindow.collectAsState()
    val selectedOverlay by viewModel.selectedOverlay.collectAsState()
    val chartReadings by viewModel.chartReadings.collectAsState()
    val windowStats by viewModel.windowStats.collectAsState()
    val recentHistory by viewModel.recentHistory.collectAsState()
    val totalReadingCount by viewModel.totalReadingCount.collectAsState()
    val coveredReadingCount by viewModel.coveredReadingCount.collectAsState()
    val isExporting by viewModel.isExporting.collectAsState()
    val isSensorAvailable = viewModel.isSensorAvailable
    val capabilities = viewModel.capabilities

    val backupCadence by viewModel.backupCadence.collectAsState()
    val lastBackupTimestamp by viewModel.lastBackupTimestamp.collectAsState()
    var showBackupDialog by remember { mutableStateOf(false) }

    val plantTier by viewModel.plantTier.collectAsState()
    val plantGoalNotifEnabled by viewModel.plantGoalNotifEnabled.collectAsState()
    val plantCompletedHours by viewModel.plantCompletedHours.collectAsState()
    val workspaceCoachingInfo by viewModel.workspaceCoachingInfo.collectAsState()
    val workspaceCoachNotifEnabled by viewModel.workspaceCoachNotifEnabled.collectAsState()
    val selectedPresetName by viewModel.selectedPresetName.collectAsState()
    val spotReadings by viewModel.spotReadings.collectAsState()
    var selectedSpotLabelInput by remember { mutableStateOf("Balcony South Corner") }
    var customSpotInput by remember { mutableStateOf("") }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.setBackupConfig(treeUri, if (backupCadence == "OFF") "DAILY" else backupCadence)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val locale = remember { Locale.getDefault() }
    val timeFormatter = remember(locale) { SimpleDateFormat("HH:mm:ss", locale) }
    val fullTimestampFormatter = remember(locale) { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", locale) }

    var inspectedReading by remember { mutableStateOf<LightReading?>(null) }
    var sparklineZoom by remember { mutableFloatStateOf(1f) }
    var sparklinePan by remember { mutableFloatStateOf(0f) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkTargetReading by remember { mutableStateOf<LightReading?>(null) }
    var bookmarkNoteInput by remember { mutableStateOf("") }
    var thresholdInput by remember { mutableStateOf(formatThresholdInput(thresholdLux)) }
    var calibrationExpanded by remember { mutableStateOf(false) }
    var selectedTabIndex by remember { mutableStateOf(0) }
    var hourlyMetric by remember { mutableStateOf(HourlyChartMetric.AVG_LUX) }
    var exportMenuExpanded by remember { mutableStateOf(false) }

    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutomationRule?>(null) }
    var ruleNameInput by remember { mutableStateOf("") }
    var ruleCondition by remember { mutableStateOf(RuleCondition.GREATER_THAN) }
    var ruleThresholdInput by remember { mutableStateOf("500") }
    var ruleDuration by remember { mutableStateOf(RuleDuration.INSTANT) }
    var ruleTimeWindowMode by remember { mutableStateOf(RuleTimeWindowMode.ALL_DAY) }
    var ruleStartHourInput by remember { mutableStateOf("9") }
    var ruleEndHourInput by remember { mutableStateOf("17") }
    var ruleWebhookInput by remember { mutableStateOf("") }
    var ruleBroadcastEnabled by remember { mutableStateOf(true) }

    // Stop Audio Light Finder automatically when app goes to background.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.setAudioFinderEnabled(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(thresholdLux) {
        val currentParsed = thresholdInput.toFloatOrNull()
        if (currentParsed == null || kotlin.math.abs(currentParsed - thresholdLux) >= 0.5f) {
            thresholdInput = formatThresholdInput(thresholdLux)
        }
    }

    LaunchedEffect(selectedWindow, chartReadings.isEmpty()) {
        if (chartReadings.isEmpty()) {
            inspectedReading = null
        } else {
            val currentId = inspectedReading?.id
            if (currentId != null && chartReadings.none { it.id == currentId }) {
                inspectedReading = null
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShareCsv -> {
                    val shareIntent = CsvExporter.createShareIntent(event.uri, event.count)
                    context.startActivity(shareIntent)
                }
                is UiEvent.ShareReport -> {
                    val shareIntent = SummaryReportGenerator.createShareIntent(event.uri, event.title, event.mimeType, event.description)
                    context.startActivity(shareIntent)
                }
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Visual warnings and vibration remain active even if denied. */ }

    fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val warningColor = if (isDark) AlertRedBright else AlertRed
    val warningContainerColor = if (isDark) AlertContainerDark else AlertContainerLight
    val steadyGreen = if (isDark) StatusSteadyGreenLight else StatusSteadyGreen
    val isHighThermalRisk = thermalState.riskLevel == ThermalRiskLevel.HIGH
    val showCriticalVisual = isThresholdExceeded || isHighThermalRisk

    val overlayColor = when (selectedOverlay) {
        SparklineOverlay.MOTION -> OverlayMotionCyan
        SparklineOverlay.TILT -> OverlayTiltViolet
        SparklineOverlay.TEMP -> OverlayTempCoral
        SparklineOverlay.NONE -> AmberPrimary
    }

    val readoutCardColor by animateColorAsState(
        targetValue = when {
            showCriticalVisual -> warningContainerColor
            isProximityCovered -> StatusCoveredSlate.copy(alpha = if (isDark) 0.28f else 0.16f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        label = "readoutCardColor"
    )
    val readoutTextColor by animateColorAsState(
        targetValue = when {
            showCriticalVisual -> warningColor
            isProximityCovered -> StatusCoveredSlate
            else -> MaterialTheme.colorScheme.primary
        },
        label = "readoutTextColor"
    )
    val topBarContainerColor by animateColorAsState(
        targetValue = if (showCriticalVisual) warningContainerColor else MaterialTheme.colorScheme.primaryContainer,
        label = "topBarColor"
    )

    fun applyThresholdInput() {
        val parsed = thresholdInput.trim().replace(',', '.').toFloatOrNull()
        if (parsed != null && parsed >= LightViewModel.MIN_THRESHOLD_LUX) {
            viewModel.setThresholdLux(parsed)
            thresholdInput = formatThresholdInput(parsed.coerceAtMost(LightViewModel.MAX_THRESHOLD_LUX))
            focusManager.clearFocus()
        } else {
            thresholdInput = formatThresholdInput(thresholdLux)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Light Sensor Monitor",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (showCriticalVisual) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Active warning",
                                tint = warningColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                actions = {
                    val nightComfortEnabled by viewModel.nightComfortEnabled.collectAsState()
                    val nightComfortActive by viewModel.isNightComfortActive.collectAsState()
                    IconButton(onClick = { viewModel.setNightComfortEnabled(!nightComfortEnabled) }) {
                        Text(
                            text = if (nightComfortActive) "🌙" else if (nightComfortEnabled) "👁" else "☀️",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = topBarContainerColor,
                    titleContentColor = if (showCriticalVisual) {
                        warningColor
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val tabTitles = listOf("Monitor", "Spatial & DLI", "Config & Log")
            TabRow(selectedTabIndex = selectedTabIndex) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Missing light sensor banner (shown on all tabs)
            if (!isSensorAvailable) {
                item(key = "sensor_warning") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No physical light sensor (TYPE_LIGHT) detected on this device. Live monitoring and recording are disabled.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // --- TAB 0: MONITOR ---
            if (selectedTabIndex == 0) {
            // 1. Live Lux Readout Card
            item(key = "live_readout") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = readoutCardColor),
                    border = when {
                        showCriticalVisual -> BorderStroke(2.dp, warningColor)
                        isProximityCovered -> BorderStroke(1.5.dp, StatusCoveredSlate)
                        else -> null
                    },
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            val indicatorColor = when {
                                !isSensorAvailable -> MaterialTheme.colorScheme.error
                                showCriticalVisual -> warningColor
                                isProximityCovered -> StatusCoveredSlate
                                isRecording -> Color(0xFF4CAF50)
                                else -> MaterialTheme.colorScheme.outline
                            }
                            val statusText = when {
                                !isSensorAvailable -> "Sensor Unavailable"
                                isProximityCovered -> "Sensor Covered / Pocketed"
                                isHighThermalRisk -> "Thermal Risk • Direct Sun"
                                isThresholdExceeded && isServiceRunning -> "Alert • Background Recording"
                                isThresholdExceeded -> "Alert • Threshold Exceeded"
                                isServiceRunning -> "Recording in Background (1s)"
                                isRecording -> "Recording (1s interval)"
                                else -> "Idle"
                            }
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(indicatorColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    showCriticalVisual -> warningColor
                                    isProximityCovered -> StatusCoveredSlate
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val convertedLux = lightUnit.convert(currentLux)
                        val readoutText = when {
                            !isSensorAvailable -> "-- ${lightUnit.symbol}"
                            !hasReading -> "Waiting..."
                            else -> String.format(locale, "%.1f %s", convertedLux, lightUnit.symbol)
                        }
                        Text(
                            text = readoutText,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = readoutTextColor
                        )

                        if (isCalibrationActive && isSensorAvailable && hasReading) {
                            val offsetSign = if (calibrationOffset >= 0f) "+" else ""
                            Text(
                                text = String.format(
                                    locale,
                                    "Raw: %.1f lux  •  Cal: %.2f× %s%.0f lx",
                                    rawLux,
                                    calibrationMultiplier,
                                    offsetSign,
                                    calibrationOffset
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Environment + Battery Temp + Unit pills
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = thermalState.environmentLabel,
                                backgroundColor = if (isProximityCovered) {
                                    StatusCoveredSlate.copy(alpha = 0.2f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                            thermalState.batteryTempC?.let { tempC ->
                                val isHot = tempC > FusionAnalytics.HIGH_TEMP_C
                                StatusPill(
                                    text = String.format(locale, "%.1f °C", tempC),
                                    backgroundColor = if (isHot) {
                                        warningColor.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                    },
                                    contentColor = if (isHot) warningColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.cycleLightUnit() }
                            ) {
                                StatusPill(
                                    text = "Unit: ${lightUnit.label}",
                                    backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (isProximityCovered) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (ignoreCoveredReadings) {
                                    "Proximity triggered — excluded from stats & alerts."
                                } else {
                                    "Proximity triggered — reading flagged as covered."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusCoveredSlate
                            )
                        }

                        if (isThresholdExceeded) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = warningColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = String.format(
                                        locale,
                                        "Exceeds %.0f lux threshold",
                                        thresholdLux
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = warningColor
                                )
                            }
                        }

                        if (thermalState.riskLevel != ThermalRiskLevel.NORMAL) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val thermalColor = if (isHighThermalRisk) warningColor else ThermalCautionAmber
                            val thermalMsg = when (thermalState.riskLevel) {
                                ThermalRiskLevel.HIGH -> String.format(
                                    locale,
                                    "Direct sun (>10k lx for %ds) & battery %.1f°C!",
                                    thermalState.highLuxDurationSec,
                                    thermalState.batteryTempC ?: 0f
                                )
                                ThermalRiskLevel.ELEVATED -> String.format(
                                    locale,
                                    "Thermal caution: %.1f°C / %s",
                                    thermalState.batteryTempC ?: 0f,
                                    thermalState.environmentLabel
                                )
                                ThermalRiskLevel.NORMAL -> ""
                            }
                            Text(
                                text = thermalMsg,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = thermalColor
                            )
                        }
                    }
                }
            }

            // 2. Primary Controls: Start/Stop, Clear, Export
            item(key = "controls") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (!isRecording && backgroundRecordingEnabled) {
                                requestNotificationsIfNeeded()
                            }
                            viewModel.toggleRecording()
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        enabled = isSensorAvailable
                    ) {
                        Text(text = if (isRecording) "Stop" else "Start", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            inspectedReading = null
                            viewModel.clearActiveSessionReadings()
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        enabled = totalReadingCount > 0 || recentHistory.isNotEmpty()
                    ) {
                        Text(text = "Clear", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { viewModel.cleanSessionOutliers() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                        enabled = totalReadingCount > 0
                    ) {
                        Text(text = "Clean", maxLines = 1)
                    }

                    Box(modifier = Modifier.weight(1.1f)) {
                        OutlinedButton(
                            onClick = { exportMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            enabled = totalReadingCount > 0 && !isExporting
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "Export", maxLines = 1)
                            }
                        }
                        DropdownMenu(
                            expanded = exportMenuExpanded,
                            onDismissRequest = { exportMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export CSV Data") },
                                onClick = {
                                    exportMenuExpanded = false
                                    viewModel.exportActiveSessionCsv()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share Visual Summary (PNG)") },
                                onClick = {
                                    exportMenuExpanded = false
                                    viewModel.exportActiveSessionPng()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share Audit Report (PDF)") },
                                onClick = {
                                    exportMenuExpanded = false
                                    viewModel.exportActiveSessionPdf()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    val backupText = if (backupCadence == "OFF") "Schedule Auto-Backup" else "Backup ($backupCadence active)"
                                    Text(backupText)
                                },
                                onClick = {
                                    exportMenuExpanded = false
                                    showBackupDialog = true
                                }
                            )
                        }
                    }
                }
            }

            // 2b. Audio "Geiger / Pitch" Light Finder Toggle
            item(key = "audio_light_finder") {
                val activeColor = OverlayMotionCyan
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (audioFinderEnabled) {
                            activeColor.copy(alpha = if (isDark) 0.20f else 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    border = if (audioFinderEnabled) {
                        BorderStroke(1.5.dp, activeColor.copy(alpha = 0.75f))
                    } else {
                        null
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Audio Light Finder",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (audioFinderEnabled) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StatusPill(
                                        text = String.format(locale, "%.0f Hz", audioFrequencyHz),
                                        backgroundColor = activeColor.copy(alpha = 0.22f),
                                        contentColor = activeColor
                                    )
                                }
                            }
                            Text(
                                text = if (audioFinderEnabled) {
                                    "Continuous pitch tone active (220–1,760 Hz). Auto-mutes in background."
                                } else {
                                    "Sweeps pitch smoothly with brightness to locate light peaks by ear."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = audioFinderEnabled,
                            enabled = isSensorAvailable,
                            onCheckedChange = { viewModel.setAudioFinderEnabled(it) }
                        )
                    }
                }
            }

            // 3. Use-Case Preset Profiles selector & live status banner
            item(key = "preset_profiles") {
                val statusColor = when (presetEvaluation.status) {
                    PresetStatus.PASS -> steadyGreen
                    PresetStatus.ADJUST -> ThermalCautionAmber
                    PresetStatus.WARNING -> warningColor
                }
                val bannerContainerColor by animateColorAsState(
                    targetValue = when (presetEvaluation.status) {
                        PresetStatus.PASS -> steadyGreen.copy(alpha = if (isDark) 0.18f else 0.11f)
                        PresetStatus.ADJUST -> ThermalCautionAmber.copy(alpha = if (isDark) 0.20f else 0.12f)
                        PresetStatus.WARNING -> warningContainerColor
                    },
                    label = "presetBannerColor"
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Use-Case Preset Profiles",
                        style = MaterialTheme.typography.titleSmall
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = PresetProfile.entries,
                            key = { it.name }
                        ) { profile ->
                            FilterChip(
                                selected = selectedPresetName == profile.name,
                                onClick = { viewModel.selectPresetName(profile.name) },
                                label = {
                                    Text(
                                        text = profile.shortLabel,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                        item(key = "CIRCADIAN") {
                            FilterChip(
                                selected = selectedPresetName == "CIRCADIAN",
                                onClick = { viewModel.selectPresetName("CIRCADIAN") },
                                label = { Text("Circadian & Sleep", maxLines = 1) }
                            )
                        }
                    }

                    if (selectedPresetName == "CIRCADIAN") {
                        val circadianInfo by viewModel.circadianInfo.collectAsState()
                        val circStatus = when {
                            circadianInfo.score >= 80 -> PresetStatus.PASS
                            circadianInfo.score >= 60 -> PresetStatus.ADJUST
                            else -> PresetStatus.WARNING
                        }
                        val circColor = when (circStatus) {
                            PresetStatus.PASS -> steadyGreen
                            PresetStatus.ADJUST -> ThermalCautionAmber
                            PresetStatus.WARNING -> warningColor
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = circColor.copy(alpha = if (isDark) 0.18f else 0.11f)),
                            border = BorderStroke(1.5.dp, circColor.copy(alpha = 0.7f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Circadian Health & Melanopic Lux (EML)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    StatusPill(
                                        text = "Score ${circadianInfo.score}%",
                                        backgroundColor = circColor.copy(alpha = 0.22f),
                                        contentColor = circColor
                                    )
                                }
                                Text(
                                    text = circadianInfo.headline,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = circColor
                                )
                                Text(
                                    text = String.format(locale, "Live EML: %.1f • Score: %d%%", circadianInfo.eml, circadianInfo.score),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                circadianInfo.tips.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = bannerContainerColor),
                            border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.7f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = presetEvaluation.profile.fullTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StatusPill(
                                        text = presetEvaluation.status.label,
                                        backgroundColor = statusColor.copy(alpha = 0.22f),
                                        contentColor = statusColor
                                    )
                                }

                                Text(
                                    text = presetEvaluation.headline,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = statusColor
                                )

                                Text(
                                    text = presetEvaluation.keyMetric,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                presetEvaluation.tips.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (selectedPreset == PresetProfile.PLANT) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(text = "Plant Tier Target:", style = MaterialTheme.typography.labelMedium)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        com.example.lightsensorapp.ui.viewmodel.PlantTier.entries.forEach { tier ->
                                            FilterChip(
                                                selected = plantTier == tier,
                                                onClick = { viewModel.setPlantTier(tier) },
                                                label = { Text(tier.name, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        CircularProgressRing(
                                            progress = plantCompletedHours / plantTier.targetHours,
                                            modifier = Modifier.size(64.dp)
                                        ) {
                                            Text(
                                                text = String.format(locale, "%.1fh", plantCompletedHours),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                            Text(
                                                text = String.format(locale, "Photoperiod: %.1f / %.1f hrs (≥%.0f lx)", plantCompletedHours, plantTier.targetHours, plantTier.minLux),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                            ) {
                                                Text(text = "Daily Goal Alert", style = MaterialTheme.typography.labelSmall)
                                                Switch(
                                                    checked = plantGoalNotifEnabled,
                                                    onCheckedChange = { viewModel.setPlantGoalNotifEnabled(it) },
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (selectedPreset == PresetProfile.WORKSPACE) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "Ergonomics Coach (Last 60m)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = workspaceCoachingInfo.insight,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(text = "Gentle Coaching Alerts (60m cooldown)", style = MaterialTheme.typography.labelSmall)
                                                Switch(
                                                    checked = workspaceCoachNotifEnabled,
                                                    onCheckedChange = { viewModel.setWorkspaceCoachNotifEnabled(it) },
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Sensor Fusion Insights Card
            item(key = "fusion_insights") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Sensor Fusion Insights",
                            style = MaterialTheme.typography.titleSmall
                        )

                        // Stability / Flicker Index row
                        val stabilityColor = when (stabilityMetrics.status) {
                            StabilityStatus.STEADY -> steadyGreen
                            StabilityStatus.AMBIENT_FLICKER -> warningColor
                            StabilityStatus.MOTION_INDUCED -> OverlayMotionCyan
                            StabilityStatus.CALIBRATING -> MaterialTheme.colorScheme.outline
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Stability & Flicker Index",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stabilityMetrics.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${stabilityMetrics.status.label} • ${stabilityMetrics.flickerIndex}/100",
                                backgroundColor = stabilityColor.copy(alpha = 0.16f),
                                contentColor = stabilityColor
                            )
                        }

                        HorizontalDivider()

                        // Directional Light Mapper row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Orientation & Heading",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val orientText = if (capabilities.hasOrientation) {
                                    val pitchText = orientation.pitchDeg?.let {
                                        String.format(locale, "%.0f°", it)
                                    } ?: "--"
                                    val headingText = if (orientation.azimuthDeg != null) {
                                        String.format(
                                            locale,
                                            "%s (%.0f°)",
                                            orientation.compassLabel,
                                            orientation.azimuthDeg
                                        )
                                    } else {
                                        "No compass"
                                    }
                                    "${orientation.postureLabel} • Tilt $pitchText • $headingText"
                                } else {
                                    "Orientation sensors unavailable"
                                }
                                Text(
                                    text = orientText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                peakDirectional?.let { peak ->
                                    val compass = FusionAnalytics.azimuthToCompass(peak.azimuthDeg)
                                    val pitchStr = peak.pitchDeg?.let {
                                        String.format(locale, "%.0f°", it)
                                    } ?: "--"
                                    Text(
                                        text = String.format(
                                            locale,
                                            "Peak: %.0f lx (%s, tilt %s)",
                                            peak.lux,
                                            compass,
                                            pitchStr
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            stabilityMetrics.motionScore?.let { ms ->
                                StatusPill(
                                    text = String.format(locale, "Motion %.0f", ms),
                                    backgroundColor = OverlayMotionCyan.copy(alpha = 0.15f),
                                    contentColor = OverlayMotionCyan
                                )
                            }
                        }

                        // Compact sensor capability note if any secondary sensor is missing
                        if (!capabilities.hasProximity || !capabilities.hasCompass || !capabilities.hasMotion) {
                            val missing = buildList {
                                if (!capabilities.hasProximity) add("Proximity")
                                if (!capabilities.hasCompass) add("Compass")
                                if (!capabilities.hasMotion) add("Motion")
                            }.joinToString(", ")
                            Text(
                                text = "Optional sensors unavailable: $missing (graceful fallback active)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. Session Statistics & Time-Window Selector
            item(key = "stats_section") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val scopeSuffix = if (ignoreCoveredReadings && coveredReadingCount > 0) {
                            " • Excl. covered"
                        } else {
                            ""
                        }
                        Text(
                            text = "Session Statistics (${selectedWindow.label}$scopeSuffix)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (coveredReadingCount > 0) {
                                "$totalReadingCount ($coveredReadingCount cov.)"
                            } else {
                                "Total: $totalReadingCount"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimeWindow.entries.forEach { window ->
                            FilterChip(
                                selected = selectedWindow == window,
                                onClick = { viewModel.selectWindow(window) },
                                label = { Text(text = window.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatCard(
                            label = "Min",
                            value = windowStats.minLux?.let {
                                String.format(locale, "%.1f lx", it)
                            } ?: "--",
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = "Max",
                            value = windowStats.maxLux?.let {
                                String.format(locale, "%.1f lx", it)
                            } ?: "--",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatCard(
                            label = "Average",
                            value = windowStats.avgLux?.let {
                                String.format(locale, "%.1f lx", it)
                            } ?: "--",
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = "Samples",
                            value = windowStats.count.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Interactive Dual-Series Sparkline Card
            item(key = "sparkline_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = if (isThresholdExceeded) {
                        BorderStroke(1.5.dp, warningColor.copy(alpha = 0.7f))
                    } else {
                        null
                    },
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        // Inspection pill or title
                        if (inspectedReading != null) {
                            val selected = inspectedReading!!
                            val aboveThreshold = alertEnabled && !selected.proximityCovered && selected.lux > thresholdLux
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        color = when {
                                            aboveThreshold -> warningContainerColor
                                            selected.proximityCovered -> StatusCoveredSlate.copy(alpha = 0.2f)
                                            else -> MaterialTheme.colorScheme.secondaryContainer
                                        },
                                        shape = MaterialTheme.shapes.small
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val secondaryDetail = buildList {
                                        if (selected.proximityCovered) add("Covered")
                                        selected.motionScore?.let {
                                            add(String.format(locale, "Motion %.0f", it))
                                        }
                                        selected.pitchDeg?.let {
                                            add(String.format(locale, "Tilt %.0f°", it))
                                        }
                                        selected.batteryTempC?.let {
                                            add(String.format(locale, "%.1f°C", it))
                                        }
                                    }.joinToString(" • ")
                                    Text(
                                        text = String.format(locale, "%.1f lux", selected.lux) +
                                            if (selected.environmentLabel != "Unknown") "  (${selected.environmentLabel})" else "",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = when {
                                            aboveThreshold -> warningColor
                                            selected.proximityCovered -> StatusCoveredSlate
                                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                                        }
                                    )
                                    Text(
                                        text = fullTimestampFormatter.format(Date(selected.timestamp)) +
                                            if (secondaryDetail.isNotEmpty()) "  •  $secondaryDetail" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            bookmarkTargetReading = selected
                                            bookmarkNoteInput = selected.bookmarkNote ?: ""
                                            showBookmarkDialog = true
                                        },
                                        modifier = Modifier.height(28.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Pin Event",
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = if (selected.bookmarkNote.isNullOrBlank()) "Pin" else "Edit",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    IconButton(
                                        onClick = { inspectedReading = null },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear selected point",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Sparkline (${selectedWindow.label})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (chartReadings.isNotEmpty()) "Double-tap to pin, pinch to zoom" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Secondary Overlay Selector Chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SparklineOverlay.entries.forEach { overlay ->
                                FilterChip(
                                    selected = selectedOverlay == overlay,
                                    onClick = { viewModel.selectOverlay(overlay) },
                                    label = {
                                        Text(
                                            text = overlay.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Compact legend
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendItem(
                                color = if (isThresholdExceeded) warningColor else AmberPrimary,
                                label = "Lux"
                            )
                            if (selectedOverlay != SparklineOverlay.NONE) {
                                LegendItem(
                                    color = overlayColor,
                                    label = "${selectedOverlay.label} (dashed)"
                                )
                            }
                            if (alertEnabled) {
                                LegendItem(
                                    color = warningColor,
                                    label = String.format(locale, "Limit %.0f lx", thresholdLux)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        if (chartReadings.isNotEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                SparklineChart(
                                    readings = chartReadings,
                                    lineColor = AmberPrimary,
                                    fillColorStart = AmberPrimary.copy(alpha = 0.4f),
                                    fillColorEnd = AmberPrimary.copy(alpha = 0.0f),
                                    warningColor = warningColor,
                                    overlayColor = overlayColor,
                                    coveredColor = StatusCoveredSlate,
                                    selectedPointSurfaceColor = MaterialTheme.colorScheme.surface,
                                    thresholdLux = if (alertEnabled) thresholdLux else null,
                                    isAlertActive = isThresholdExceeded,
                                    overlay = selectedOverlay,
                                    selectedReadingId = inspectedReading?.id,
                                    onPointSelected = { reading -> inspectedReading = reading },
                                    onPointDoubleTapped = { reading ->
                                        bookmarkTargetReading = reading
                                        bookmarkNoteInput = reading.bookmarkNote ?: ""
                                        showBookmarkDialog = true
                                    },
                                    currentZoom = sparklineZoom,
                                    onZoomChanged = { sparklineZoom = it },
                                    currentPan = sparklinePan,
                                    onPanChanged = { sparklinePan = it }
                                )
                                if (sparklineZoom > 1.05f) {
                                    Surface(
                                        onClick = {
                                            sparklineZoom = 1f
                                            sparklinePan = 0f
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp),
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                                        tonalElevation = 2.dp
                                    ) {
                                        Text(
                                            text = "Reset Zoom",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = timeFormatter.format(Date(chartReadings.first().timestamp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = timeFormatter.format(Date(chartReadings.last().timestamp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isSensorAvailable) {
                                        "No recorded readings yet. Tap Start."
                                    } else {
                                        "No recorded readings available."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            } // end Tab 0

            // --- TAB 1: SPATIAL & DLI ---
            if (selectedTabIndex == 1) {
                item(key = "polar_radar_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "360° Polar Light Compass Radar",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (capabilities.hasCompass) {
                                            "Sweep slowly to map brightness across 24 sectors."
                                        } else {
                                            "Compass unavailable — showing recorded headings only."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { viewModel.resetRadar() }) {
                                    Text("Reset Radar")
                                }
                            }

                            PolarLightRadar(
                                radarData = polarRadarData,
                                currentAzimuthDeg = orientation.azimuthDeg,
                                peakColor = AmberPrimary,
                                avgColor = OverlayMotionCyan,
                                needleColor = warningColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LegendItem(color = AmberPrimary, label = "Peak lux")
                                LegendItem(color = OverlayMotionCyan, label = "Avg lux")
                                LegendItem(color = warningColor, label = "Heading")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val peakLabel = polarRadarData.peakSectorIndex?.let { idx ->
                                    val s = polarRadarData.sectors[idx]
                                    "${FusionAnalytics.azimuthToCompass(s.centerAngleDeg)} (${s.centerAngleDeg.toInt()}°)"
                                } ?: "--"
                                StatCard(
                                    label = "Peak Direction",
                                    value = peakLabel,
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    label = "Peak Brightness",
                                    value = if (polarRadarData.maxPeakLux > 0f) {
                                        String.format(locale, "%.0f lx", polarRadarData.maxPeakLux)
                                    } else {
                                        "--"
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatCard(
                                    label = "Sectors Mapped",
                                    value = "${polarRadarData.activeSectorCount} / 24",
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    label = "Radar Samples",
                                    value = polarRadarData.totalSamples.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val sweepPct = ((polarRadarData.activeSectorCount / 24f) * 100f).toInt()
                                val tiltPlane = if (kotlin.math.abs(orientation.pitchDeg ?: 0f) < 30f) {
                                    "Horizontal (Desk)"
                                } else {
                                    "Vertical (Window)"
                                }
                                StatCard(
                                    label = "Sweep Coverage",
                                    value = "$sweepPct%",
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    label = "Sensor Plane",
                                    value = tiltPlane,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item(key = "spot_mapper_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Room & Balcony Sun-Path Mapper",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Log 3s stabilized spot snapshots across rooms and times of day.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (spotReadings.isNotEmpty()) {
                                    TextButton(onClick = { viewModel.clearAllSpotReadings() }) {
                                        Text("Clear All")
                                    }
                                }
                            }

                            val quickSpots = listOf("Balcony South Corner", "Living Room Bookshelf", "Kitchen Counter", "Garden Patio")
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(quickSpots) { spot ->
                                    FilterChip(
                                        selected = selectedSpotLabelInput == spot && customSpotInput.isBlank(),
                                        onClick = {
                                            selectedSpotLabelInput = spot
                                            customSpotInput = ""
                                        },
                                        label = { Text(spot, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = customSpotInput,
                                onValueChange = { customSpotInput = it },
                                label = { Text("Custom Spot Name (optional)") },
                                placeholder = { Text("e.g. Office Window Sill") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    val targetLabel = customSpotInput.trim().ifEmpty { selectedSpotLabelInput }
                                    viewModel.logSpotSnapshot(targetLabel)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = isSensorAvailable
                            ) {
                                Text("Log Spot Snapshot (3s Stabilized)")
                            }

                            if (spotReadings.isNotEmpty()) {
                                HorizontalDivider()
                                Text(
                                    text = "Comparative Spatial & Sun-Path Breakdown (${spotReadings.size} snapshots)",
                                    style = MaterialTheme.typography.titleSmall
                                )

                                val grouped = spotReadings.groupBy { it.spotLabel }
                                grouped.forEach { (spotLabel, readings) ->
                                    val avgAll = readings.map { it.calibratedLux }.average().toFloat()
                                    val peakLux = readings.maxOfOrNull { it.calibratedLux } ?: 0f
                                    val recommendation = when {
                                        peakLux >= 10_000f -> "Best for High-Light Plants / Direct Sun"
                                        avgAll >= 1_000f -> "Bright Indirect Light (Tropical Foliage)"
                                        avgAll >= 300f -> "Moderate Light (Workspace / Low-Light Plants)"
                                        else -> "Deep Shade Zone"
                                    }
                                    val compassStr = readings.firstOrNull()?.azimuthDeg?.let {
                                        FusionAnalytics.azimuthToCompass(it) + " (${it.toInt()}°)"
                                    } ?: "N/A"

                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = spotLabel,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = String.format(locale, "Avg: %.0f lx • Peak: %.0f lx", avgAll, peakLux),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(
                                                text = "Recommendation: $recommendation",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = "Orientation: $compassStr • Snapshots: ${readings.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "dli_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            var selectedSpectrumIndex by remember { mutableStateOf(0) }
                            val spectrumOptions = listOf(
                                Triple("Sunlight", 0.0185, "0.0185"),
                                Triple("White LED", 0.0145, "0.0145"),
                                Triple("Grow LED", 0.0240, "0.0240"),
                                Triple("Fluorescent", 0.0135, "0.0135")
                            )
                            val activeSpectrum = spectrumOptions[selectedSpectrumIndex]
                            val adjustedDli = dailyLightSummary.estimatedDli * (activeSpectrum.second / 0.0185)
                            val adjustedZone = when {
                                dailyLightSummary.totalSamples == 0 -> "No Data"
                                adjustedDli < 2.0 -> "Low / Indoor"
                                adjustedDli < 6.0 -> "Shade Plants"
                                adjustedDli < 12.0 -> "Partial Sun"
                                adjustedDli < 20.0 -> "High / Flowering"
                                else -> "Full Direct Sun"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Daily Light & DLI (24h)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${activeSpectrum.first} conversion (${activeSpectrum.third} µmol/m²/s per lx)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = adjustedZone,
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(spectrumOptions.size) { idx ->
                                    val opt = spectrumOptions[idx]
                                    FilterChip(
                                        selected = selectedSpectrumIndex == idx,
                                        onClick = { selectedSpectrumIndex = idx },
                                        label = { Text(opt.first, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatCard(
                                    label = "Est. DLI (mol/m²/d)",
                                    value = String.format(locale, "%.2f", adjustedDli),
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    label = "Total Lux-Hours",
                                    value = String.format(locale, "%.1f", dailyLightSummary.totalLuxHours),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatCard(
                                    label = "Peak Hour",
                                    value = dailyLightSummary.peakHourOfDay?.let {
                                        String.format(locale, "%02d:00 (%.0f lx)", it, dailyLightSummary.peakHourAvgLux)
                                    } ?: "--",
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    label = "24h Samples",
                                    value = dailyLightSummary.totalSamples.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HourlyChartMetric.entries.forEach { metric ->
                                    FilterChip(
                                        selected = hourlyMetric == metric,
                                        onClick = { hourlyMetric = metric },
                                        label = { Text(metric.label, maxLines = 1) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (dailyLightSummary.totalSamples > 0) {
                                HourlyExposureChart(
                                    buckets = dailyLightSummary.buckets,
                                    metric = hourlyMetric,
                                    barColor = AmberPrimary,
                                    peakBarColor = OverlayTempCoral
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No recorded readings in the past 24 hours. Start logging to build your DLI curve.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "vlt_tester_card") {
                    val vltState by viewModel.vltTestState.collectAsState()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Window & Tint % VLT Tester",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Measure Visible Light Transmission (VLT) through glass or curtains.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (vltState.step != VltStep.IDLE) {
                                    TextButton(onClick = { viewModel.resetVltTest() }) {
                                        Text("Reset")
                                    }
                                }
                            }

                            when (vltState.step) {
                                VltStep.IDLE -> {
                                    Button(
                                        onClick = { viewModel.startVltStep1Reference() },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = isSensorAvailable && !vltState.isMeasuring
                                    ) {
                                        if (vltState.isMeasuring) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Text("1. Measure Reference / Outside (3s)")
                                        }
                                    }
                                }
                                VltStep.MEASURING_REF -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Measuring 3s reference baseline...", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                VltStep.REF_CAPTURED -> {
                                    Text(
                                        text = String.format(locale, "Reference / Outside: %.1f lx captured", vltState.referenceLux ?: 0f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = steadyGreen
                                    )
                                    Button(
                                        onClick = { viewModel.startVltStep2Filtered() },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = isSensorAvailable && !vltState.isMeasuring
                                    ) {
                                        Text("2. Measure Behind Glass / Curtain (3s)")
                                    }
                                }
                                VltStep.MEASURING_FILTERED -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Measuring 3s filtered reading...", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                VltStep.COMPLETED -> {
                                    val res = vltState.result
                                    if (res != null) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = String.format(locale, "VLT: %.1f%%", res.vltPercent),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    StatusPill(
                                                        text = res.rating,
                                                        backgroundColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                                Text(
                                                    text = String.format(
                                                        locale,
                                                        "Reference: %.1f lx • Filtered: %.1f lx",
                                                        res.referenceLux,
                                                        res.filteredLux
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    text = String.format(
                                                        locale,
                                                        "Light Blocked: %.1f%%  •  Lux Loss: %.1f lx",
                                                        res.blockedPercent,
                                                        res.luxLoss
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } // end Tab 1

            // --- TAB 2: CONFIG & LOG ---
            if (selectedTabIndex == 2) {
            // 6. Collapsible Calibration Card
            item(key = "calibration_card") {
                val offsetSign = if (calibrationOffset >= 0f) "+" else ""
                val badgeText = if (isCalibrationActive) {
                    String.format(locale, "%.2f× %s%.0f lx", calibrationMultiplier, offsetSign, calibrationOffset)
                } else {
                    "Default"
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = if (isCalibrationActive) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    } else {
                        null
                    },
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { calibrationExpanded = !calibrationExpanded }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Calibration",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    text = badgeText,
                                    backgroundColor = if (isCalibrationActive) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (isCalibrationActive) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Text(
                                text = if (calibrationExpanded) "Hide" else "Adjust",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        AnimatedVisibility(visible = calibrationExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider()

                                Text(
                                    text = "Formula: calibrated = max(0, raw × multiplier + offset)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Multiplier control (0.50x .. 2.00x)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Multiplier",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = String.format(locale, "%.2f×", calibrationMultiplier),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val stepped = ((calibrationMultiplier * 20f).toInt() - 1) / 20f
                                            viewModel.setCalibrationMultiplier(stepped)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("−") }
                                    Slider(
                                        value = calibrationMultiplier,
                                        onValueChange = { viewModel.setCalibrationMultiplier(it) },
                                        valueRange = AppPreferences.MIN_CALIBRATION_MULTIPLIER..AppPreferences.MAX_CALIBRATION_MULTIPLIER,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val stepped = ((calibrationMultiplier * 20f).toInt() + 1) / 20f
                                            viewModel.setCalibrationMultiplier(stepped)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("+") }
                                }

                                // Zero Offset control (-50 .. +50 lux)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Zero Offset",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = String.format(locale, "%s%.0f lux", offsetSign, calibrationOffset),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.setCalibrationOffset(calibrationOffset - 1f) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("−") }
                                    Slider(
                                        value = calibrationOffset,
                                        onValueChange = { viewModel.setCalibrationOffset(it) },
                                        valueRange = AppPreferences.MIN_CALIBRATION_OFFSET..AppPreferences.MAX_CALIBRATION_OFFSET,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { viewModel.setCalibrationOffset(calibrationOffset + 1f) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("+") }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { viewModel.resetCalibration() },
                                        enabled = isCalibrationActive
                                    ) {
                                        Text("Reset to Default")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Settings Card: Pocket Guard, Background Recording, Threshold Alert
            item(key = "settings_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Auto-Pause Corrupted Readings switch
                        val autoPauseEnabled by viewModel.autoPauseCorruptedEnabled.collectAsState()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Auto-Pause Corrupted Readings",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Automatically pause logging when covered, face-down, or during sudden lux spikes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = autoPauseEnabled,
                                onCheckedChange = { viewModel.setAutoPauseCorruptedEnabled(it) }
                            )
                        }

                        HorizontalDivider()

                        // Pocket / Covered-Sensor Guard switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Ignore Covered Readings",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (capabilities.hasProximity) {
                                        "Exclude pocketed/covered samples from stats & alerts."
                                    } else {
                                        "Proximity sensor unavailable on this device."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = ignoreCoveredReadings,
                                enabled = capabilities.hasProximity,
                                onCheckedChange = { viewModel.setIgnoreCoveredReadings(it) }
                            )
                        }

                        HorizontalDivider()

                        // Record in Background switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Record in Background",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Uses a foreground service notification to keep 1s multi-sensor sampling active.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = backgroundRecordingEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        requestNotificationsIfNeeded()
                                    }
                                    viewModel.setBackgroundRecordingEnabled(enabled)
                                }
                            )
                        }

                        HorizontalDivider()

                        // Live Threshold Alert toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = if (alertEnabled) warningColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Lux Threshold Alert",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Highlights UI, vibrates, and notifies when lux exceeds limit.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = alertEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        requestNotificationsIfNeeded()
                                    }
                                    viewModel.setAlertEnabled(enabled)
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = thresholdInput,
                                onValueChange = { value ->
                                    if (value.isEmpty() || value.matches(Regex("^\\d{0,6}([.,]\\d{0,1})?$"))) {
                                        thresholdInput = value
                                    }
                                },
                                label = { Text("Threshold (lux)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { applyThresholdInput() }
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { applyThresholdInput() }) {
                                Text("Apply")
                            }
                        }

                        val sliderMax = maxOf(2_000f, thresholdLux)
                        Slider(
                            value = thresholdLux.coerceIn(10f, sliderMax),
                            onValueChange = { viewModel.setThresholdLux(it) },
                            valueRange = 10f..sliderMax,
                            colors = SliderDefaults.colors(
                                thumbColor = if (alertEnabled) warningColor else MaterialTheme.colorScheme.primary,
                                activeTrackColor = if (alertEnabled) warningColor else MaterialTheme.colorScheme.primary
                            )
                        )

                        // Quick Lux Threshold Presets
                        Text(
                            text = "Quick Presets",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val presets = listOf(
                                "Dark Room (10 lx)" to 10f,
                                "Screen Dim (50 lx)" to 50f,
                                "Office Desk (400 lx)" to 400f,
                                "Grow Light (2k lx)" to 2_000f,
                                "Direct Sun (10k lx)" to 10_000f
                            )
                            items(presets.size) { index ->
                                val (label, value) = presets[index]
                                val selected = kotlin.math.abs(thresholdLux - value) < 1f
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        viewModel.setThresholdLux(value)
                                        thresholdInput = formatThresholdInput(value)
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        // Advanced Webhook Rule Builder (up to 5 rules)
                        val automationRules by viewModel.automationRules.collectAsState()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Advanced Automation Rules (${automationRules.size}/5)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Multi-condition rules with sustained duration & time windows.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    editingRule = null
                                    ruleNameInput = "Rule ${automationRules.size + 1}"
                                    ruleCondition = RuleCondition.GREATER_THAN
                                    ruleThresholdInput = "500"
                                    ruleDuration = RuleDuration.INSTANT
                                    ruleTimeWindowMode = RuleTimeWindowMode.ALL_DAY
                                    ruleStartHourInput = "9"
                                    ruleEndHourInput = "17"
                                    ruleWebhookInput = ""
                                    ruleBroadcastEnabled = true
                                    showRuleDialog = true
                                },
                                enabled = automationRules.size < 5,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("+ Add Rule", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        if (automationRules.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                automationRules.forEach { rule ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = rule.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Switch(
                                                        checked = rule.enabled,
                                                        onCheckedChange = { viewModel.saveAutomationRule(rule.copy(enabled = it)) },
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    TextButton(
                                                        onClick = {
                                                            editingRule = rule
                                                            ruleNameInput = rule.name
                                                            ruleCondition = rule.condition
                                                            ruleThresholdInput = rule.thresholdLux.toInt().toString()
                                                            ruleDuration = rule.duration
                                                            ruleTimeWindowMode = rule.timeWindow
                                                            ruleStartHourInput = rule.startHour.toString()
                                                            ruleEndHourInput = rule.endHour.toString()
                                                            ruleWebhookInput = rule.webhookUrl
                                                            ruleBroadcastEnabled = rule.broadcastEnabled
                                                            showRuleDialog = true
                                                        },
                                                        contentPadding = PaddingValues(4.dp)
                                                    ) {
                                                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    TextButton(
                                                        onClick = { viewModel.deleteAutomationRule(rule.id) },
                                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                        contentPadding = PaddingValues(4.dp)
                                                    ) {
                                                        Text("Del", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                            val condStr = "${rule.condition.label} ${rule.thresholdLux.toInt()} lx"
                                            val durStr = "Sustained: ${rule.duration.label}"
                                            val winStr = if (rule.timeWindow == RuleTimeWindowMode.ALL_DAY) "All Day" else "Window: ${rule.startHour}:00–${rule.endHour}:00"
                                            Text(
                                                text = "$condStr • $durStr • $winStr",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Recorded History Header
            item(key = "history_header") {
                val historyTitle = if (totalReadingCount > recentHistory.size) {
                    "Recorded History (Latest ${recentHistory.size} of $totalReadingCount)"
                } else {
                    "Recorded History ($totalReadingCount)"
                }
                Text(
                    text = historyTitle,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // 8. Recorded History Rows
            items(
                items = recentHistory,
                key = { it.id }
            ) { reading ->
                val aboveLimit = alertEnabled && !reading.proximityCovered && reading.lux > thresholdLux
                val bgColor = when {
                    aboveLimit -> warningContainerColor
                    reading.proximityCovered -> StatusCoveredSlate.copy(alpha = if (isDark) 0.24f else 0.14f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = bgColor, shape = MaterialTheme.shapes.small)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = timeFormatter.format(Date(reading.timestamp)) +
                                if (reading.proximityCovered) "  •  Covered" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (reading.proximityCovered) {
                                StatusCoveredSlate
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        val meta = buildList {
                            if (reading.environmentLabel != "Unknown") add(reading.environmentLabel)
                            reading.azimuthDeg?.let { add(FusionAnalytics.azimuthToCompass(it)) }
                            reading.pitchDeg?.let { add(String.format(locale, "%.0f°", it)) }
                            reading.batteryTempC?.let { add(String.format(locale, "%.1f°C", it)) }
                        }.joinToString(" • ")
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (aboveLimit) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Above threshold",
                                tint = warningColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = String.format(locale, "%.1f lux", reading.lux),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = when {
                                aboveLimit -> warningColor
                                reading.proximityCovered -> StatusCoveredSlate
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }
            } // end Tab 2
            }
        }
    }

    if (showBookmarkDialog && bookmarkTargetReading != null) {
        val target = bookmarkTargetReading!!
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text("Bookmark Event Marker") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Timestamp: " + fullTimestampFormatter.format(Date(target.timestamp)) + "\nLux: " + String.format(locale, "%.1f", target.lux),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = bookmarkNoteInput,
                        onValueChange = { bookmarkNoteInput = it },
                        label = { Text("Event Note / Label") },
                        placeholder = { Text("e.g. Opened Curtains, Desk Lamp On") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(text = "Quick Presets:", style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Opened Curtains", "Desk Lamp On", "Cloud Cover", "Light Off").forEach { preset ->
                            AssistChip(
                                onClick = { bookmarkNoteInput = preset },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.bookmarkReading(target.id, bookmarkNoteInput.trim().ifEmpty { null })
                        showBookmarkDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!target.bookmarkNote.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                viewModel.bookmarkReading(target.id, null)
                                showBookmarkDialog = false
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Remove Pin")
                        }
                    }
                    TextButton(onClick = { showBookmarkDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (showBackupDialog) {
        var selectedCadence by remember { mutableStateOf(backupCadence) }
        val lastBackupStr = if (lastBackupTimestamp > 0L) {
            fullTimestampFormatter.format(Date(lastBackupTimestamp))
        } else {
            "Never"
        }

        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Automated Scheduled Backups") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Automatically export CSV and summary report backups in the background using WorkManager.")
                    Text("Last backup: $lastBackupStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Cadence:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("OFF", "DAILY", "WEEKLY").forEach { cad ->
                            FilterChip(
                                selected = selectedCadence == cad,
                                onClick = { selectedCadence = cad },
                                label = { Text(cad) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBackupDialog = false
                        if (selectedCadence != "OFF") {
                            backupFolderLauncher.launch(null)
                        } else {
                            viewModel.setBackupConfig(null, "OFF")
                        }
                    }
                ) {
                    Text(if (selectedCadence == "OFF") "Turn Off" else "Choose Folder & Enable")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRuleDialog) {
        AlertDialog(
            onDismissRequest = { showRuleDialog = false },
            title = { Text(if (editingRule == null) "Create Automation Rule" else "Edit Automation Rule") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = ruleNameInput,
                        onValueChange = { ruleNameInput = it },
                        label = { Text("Rule Name (e.g. Close Blinds)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Condition:", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RuleCondition.entries.forEach { cond ->
                            FilterChip(
                                selected = ruleCondition == cond,
                                onClick = { ruleCondition = cond },
                                label = { Text(cond.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = ruleThresholdInput,
                        onValueChange = { ruleThresholdInput = it },
                        label = { Text("Threshold Lux") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Sustained Duration:", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(RuleDuration.entries.toTypedArray()) { dur ->
                            FilterChip(
                                selected = ruleDuration == dur,
                                onClick = { ruleDuration = dur },
                                label = { Text(dur.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Text("Active Time Window:", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RuleTimeWindowMode.entries.forEach { mode ->
                            FilterChip(
                                selected = ruleTimeWindowMode == mode,
                                onClick = { ruleTimeWindowMode = mode },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    if (ruleTimeWindowMode == RuleTimeWindowMode.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = ruleStartHourInput,
                                onValueChange = { ruleStartHourInput = it },
                                label = { Text("Start Hour (0-23)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = ruleEndHourInput,
                                onValueChange = { ruleEndHourInput = it },
                                label = { Text("End Hour (0-23)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = ruleWebhookInput,
                        onValueChange = { ruleWebhookInput = it },
                        label = { Text("Local HTTP POST Webhook URL") },
                        placeholder = { Text("http://192.168.1.50:8123/api/webhook/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Android Broadcast Intent (RULE_TRIGGERED)", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = ruleBroadcastEnabled,
                            onCheckedChange = { ruleBroadcastEnabled = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val thresh = ruleThresholdInput.toFloatOrNull() ?: 500f
                        val sHour = ruleStartHourInput.toIntOrNull()?.coerceIn(0, 23) ?: 9
                        val eHour = ruleEndHourInput.toIntOrNull()?.coerceIn(0, 23) ?: 17
                        val finalRule = AutomationRule(
                            id = editingRule?.id ?: java.util.UUID.randomUUID().toString(),
                            name = ruleNameInput.trim().ifEmpty { "Custom Rule" },
                            enabled = editingRule?.enabled ?: true,
                            condition = ruleCondition,
                            thresholdLux = thresh,
                            duration = ruleDuration,
                            timeWindow = ruleTimeWindowMode,
                            startHour = sHour,
                            endHour = eHour,
                            webhookUrl = ruleWebhookInput.trim(),
                            broadcastEnabled = ruleBroadcastEnabled
                        )
                        viewModel.saveAutomationRule(finalRule)
                        showRuleDialog = false
                    }
                ) {
                    Text("Save Rule")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRuleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CircularProgressRing(
    progress: Float, // 0f..1f
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable () -> Unit
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidth.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawCircle(color = trackColor, style = stroke)
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = (progress.coerceIn(0f, 1f) * 360f),
                useCenter = false,
                style = stroke
            )
        }
        content()
    }
}

@Composable
private fun StatusPill(
    text: String,
    backgroundColor: Color,
    contentColor: Color
) {
    Box(
        modifier = Modifier
            .background(backgroundColor, shape = RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatThresholdInput(value: Float): String {
    return if (value % 1f == 0f) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}
