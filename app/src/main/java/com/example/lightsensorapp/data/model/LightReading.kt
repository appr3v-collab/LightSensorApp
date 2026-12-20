package com.example.lightsensorapp.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "light_readings")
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
    val environmentLabel: String = "Unknown"
)
