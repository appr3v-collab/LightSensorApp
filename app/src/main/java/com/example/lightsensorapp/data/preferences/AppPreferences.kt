package com.example.lightsensorapp.data.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlin.math.abs

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    var alertEnabled: Boolean
        get() = prefs.getBoolean(KEY_ALERT_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ALERT_ENABLED, value).apply()

    var thresholdLux: Float
        get() = prefs.getFloat(KEY_THRESHOLD_LUX, DEFAULT_THRESHOLD_LUX)
        set(value) = prefs.edit().putFloat(KEY_THRESHOLD_LUX, value.coerceAtLeast(1f)).apply()

    var backgroundRecordingEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND_RECORDING, false)
        set(value) = prefs.edit().putBoolean(KEY_BACKGROUND_RECORDING, value).apply()

    var ignoreCoveredReadings: Boolean
        get() = prefs.getBoolean(KEY_IGNORE_COVERED, true)
        set(value) = prefs.edit().putBoolean(KEY_IGNORE_COVERED, value).apply()

    var selectedPresetName: String?
        get() = prefs.getString(KEY_SELECTED_PRESET, null)
        set(value) = prefs.edit().putString(KEY_SELECTED_PRESET, value).apply()

    var calibrationMultiplier: Float
        get() = prefs.getFloat(KEY_CALIBRATION_MULTIPLIER, DEFAULT_CALIBRATION_MULTIPLIER)
            .coerceIn(MIN_CALIBRATION_MULTIPLIER, MAX_CALIBRATION_MULTIPLIER)
        set(value) = prefs.edit()
            .putFloat(
                KEY_CALIBRATION_MULTIPLIER,
                value.coerceIn(MIN_CALIBRATION_MULTIPLIER, MAX_CALIBRATION_MULTIPLIER)
            )
            .apply()

    var calibrationOffset: Float
        get() = prefs.getFloat(KEY_CALIBRATION_OFFSET, DEFAULT_CALIBRATION_OFFSET)
            .coerceIn(MIN_CALIBRATION_OFFSET, MAX_CALIBRATION_OFFSET)
        set(value) = prefs.edit()
            .putFloat(
                KEY_CALIBRATION_OFFSET,
                value.coerceIn(MIN_CALIBRATION_OFFSET, MAX_CALIBRATION_OFFSET)
            )
            .apply()

    var activeSessionId: Long
        get() = prefs.getLong(KEY_ACTIVE_SESSION_ID, 1L).coerceAtLeast(1L)
        set(value) = prefs.edit().putLong(KEY_ACTIVE_SESSION_ID, value.coerceAtLeast(1L)).apply()

    var samplingModeName: String?
        get() = prefs.getString(KEY_SAMPLING_MODE, null)
        set(value) = prefs.edit().putString(KEY_SAMPLING_MODE, value).apply()

    var webhookUrl: String
        get() = prefs.getString(KEY_WEBHOOK_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_WEBHOOK_URL, value.trim()).apply()

    var automationRulesJson: String
        get() = prefs.getString(KEY_AUTOMATION_RULES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_AUTOMATION_RULES, value).apply()

    var broadcastEnabled: Boolean
        get() = prefs.getBoolean(KEY_BROADCAST_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BROADCAST_ENABLED, value).apply()

    var lightUnitName: String
        get() = prefs.getString(KEY_LIGHT_UNIT, "LUX") ?: "LUX"
        set(value) = prefs.edit().putString(KEY_LIGHT_UNIT, value).apply()

    var nightComfortEnabled: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_COMFORT_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_NIGHT_COMFORT_ENABLED, value).apply()

    var autoPauseCorrupted: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PAUSE_CORRUPTED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PAUSE_CORRUPTED, value).apply()

    var backupCadence: String
        get() = prefs.getString(KEY_BACKUP_CADENCE, "OFF") ?: "OFF"
        set(value) = prefs.edit().putString(KEY_BACKUP_CADENCE, value).apply()

    var backupUriString: String?
        get() = prefs.getString(KEY_BACKUP_URI, null)
        set(value) = prefs.edit().putString(KEY_BACKUP_URI, value).apply()

    var lastBackupTimestamp: Long
        get() = prefs.getLong(KEY_LAST_BACKUP_TIMESTAMP, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_BACKUP_TIMESTAMP, value).apply()

    companion object {
        private const val PREFS_NAME = "light_sensor_prefs"
        private const val KEY_ALERT_ENABLED = "alert_enabled"
        private const val KEY_THRESHOLD_LUX = "threshold_lux"
        private const val KEY_BACKGROUND_RECORDING = "background_recording_enabled"
        private const val KEY_IGNORE_COVERED = "ignore_covered_readings"
        private const val KEY_SELECTED_PRESET = "selected_preset"
        private const val KEY_CALIBRATION_MULTIPLIER = "calibration_multiplier"
        private const val KEY_CALIBRATION_OFFSET = "calibration_offset"
        private const val KEY_ACTIVE_SESSION_ID = "active_session_id"
        private const val KEY_SAMPLING_MODE = "sampling_mode"
        private const val KEY_WEBHOOK_URL = "webhook_url"
        private const val KEY_AUTOMATION_RULES = "automation_rules_json"
        private const val KEY_BROADCAST_ENABLED = "broadcast_enabled"
        private const val KEY_LIGHT_UNIT = "light_unit"
        private const val KEY_NIGHT_COMFORT_ENABLED = "night_comfort_enabled"
        private const val KEY_AUTO_PAUSE_CORRUPTED = "auto_pause_corrupted"
        private const val KEY_BACKUP_CADENCE = "backup_cadence"
        private const val KEY_BACKUP_URI = "backup_uri"
        private const val KEY_LAST_BACKUP_TIMESTAMP = "last_backup_timestamp"

        const val DEFAULT_THRESHOLD_LUX = 500f
        const val DEFAULT_CALIBRATION_MULTIPLIER = 1.0f
        const val MIN_CALIBRATION_MULTIPLIER = 0.5f
        const val MAX_CALIBRATION_MULTIPLIER = 2.0f
        const val DEFAULT_CALIBRATION_OFFSET = 0.0f
        const val MIN_CALIBRATION_OFFSET = -50.0f
        const val MAX_CALIBRATION_OFFSET = 50.0f

        fun applyCalibration(rawLux: Float, multiplier: Float, offset: Float): Float {
            if (rawLux.isNaN() || !rawLux.isFinite()) return 0f
            return ((rawLux * multiplier) + offset).coerceAtLeast(0f)
        }

        fun isCalibrationActive(multiplier: Float, offset: Float): Boolean {
            return abs(multiplier - DEFAULT_CALIBRATION_MULTIPLIER) >= 0.005f ||
                abs(offset - DEFAULT_CALIBRATION_OFFSET) >= 0.05f
        }
    }
}
