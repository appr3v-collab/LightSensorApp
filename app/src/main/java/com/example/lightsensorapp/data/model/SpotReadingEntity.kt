package com.example.lightsensorapp.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "spot_readings")
data class SpotReadingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "spot_label")
    val spotLabel: String,
    val timestamp: Long,
    @ColumnInfo(name = "hour_of_day")
    val hourOfDay: Int,
    @ColumnInfo(name = "calibrated_lux")
    val calibratedLux: Float,
    @ColumnInfo(name = "azimuth_deg")
    val azimuthDeg: Float?,
    @ColumnInfo(name = "pitch_deg")
    val pitchDeg: Float?,
    @ColumnInfo(name = "environment_label")
    val environmentLabel: String
)
