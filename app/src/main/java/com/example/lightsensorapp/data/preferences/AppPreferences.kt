package com.example.lightsensorapp.data.preferences

import android.content.Context
import android.content.SharedPreferences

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

    companion object {
        private const val PREFS_NAME = "light_sensor_prefs"
        private const val KEY_ALERT_ENABLED = "alert_enabled"
        private const val KEY_THRESHOLD_LUX = "threshold_lux"
        private const val KEY_BACKGROUND_RECORDING = "background_recording_enabled"
        private const val KEY_IGNORE_COVERED = "ignore_covered_readings"
        private const val KEY_SELECTED_PRESET = "selected_preset"
        const val DEFAULT_THRESHOLD_LUX = 500f
    }
}
