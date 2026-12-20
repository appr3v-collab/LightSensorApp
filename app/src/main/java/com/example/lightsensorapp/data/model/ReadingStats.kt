package com.example.lightsensorapp.data.model

data class ReadingStats(
    val count: Int = 0,
    val minLux: Float? = null,
    val maxLux: Float? = null,
    val avgLux: Float? = null
)

enum class TimeWindow(val label: String, val durationMs: Long?) {
    LAST_30S("30s", 30_000L),
    LAST_1M("1m", 60_000L),
    LAST_5M("5m", 5 * 60_000L),
    ALL("All", null)
}
