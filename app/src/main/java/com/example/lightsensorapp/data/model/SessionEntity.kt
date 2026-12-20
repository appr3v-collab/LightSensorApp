package com.example.lightsensorapp.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recording_sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    val notes: String = "",
    @ColumnInfo(name = "sample_count")
    val sampleCount: Int = 0,
    @ColumnInfo(name = "min_lux")
    val minLux: Float? = null,
    @ColumnInfo(name = "max_lux")
    val maxLux: Float? = null,
    @ColumnInfo(name = "avg_lux")
    val avgLux: Float? = null
)

enum class SamplingMode(val label: String, val detail: String) {
    STRICT_1S("Strict 1s", "Fixed 1-second sampling interval."),
    ADAPTIVE_ECO("Adaptive Eco", "1s on >5% light change or motion; throttles to 10s when static.")
}
