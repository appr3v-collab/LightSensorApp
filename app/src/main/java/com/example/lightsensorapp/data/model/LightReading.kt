package com.example.lightsensorapp.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "light_readings",
    indices = [Index(value = ["session_id"], name = "index_light_readings_session_id")]
)
data class LightReading(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestamp: Long,
    val lux: Float,
    @ColumnInfo(name = "proximity_covered")
    val proximityCovered: Boolean = false,
    @ColumnInfo(name = "pitch_deg")
    val pitchDeg: Float? = null,
    @ColumnInfo(name = "azimuth_deg")
    val azimuthDeg: Float? = null,
    @ColumnInfo(name = "motion_score")
    val motionScore: Float? = null,
    @ColumnInfo(name = "battery_temp_c")
    val batteryTempC: Float? = null,
    @ColumnInfo(name = "environment_label")
    val environmentLabel: String = "Unknown",
    @ColumnInfo(name = "session_id", defaultValue = "1")
    val sessionId: Long = DEFAULT_SESSION_ID,
    @ColumnInfo(name = "sample_interval_ms", defaultValue = "1000")
    val sampleIntervalMs: Long = DEFAULT_SAMPLE_INTERVAL_MS,
    @ColumnInfo(name = "bookmark_note")
    val bookmarkNote: String? = null
) {
    companion object {
        const val DEFAULT_SESSION_ID = 1L
        const val DEFAULT_SAMPLE_INTERVAL_MS = 1_000L
    }
}
