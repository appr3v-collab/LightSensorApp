package com.example.lightsensorapp.data.model

enum class PresetProfile(
    val shortLabel: String,
    val fullTitle: String,
    val description: String
) {
    WORKSPACE(
        shortLabel = "Workspace",
        fullTitle = "Workspace & Eye Comfort",
        description = "Target 300–500 lux, low glare tilt, low flicker"
    ),
    PLANT(
        shortLabel = "Plant Light",
        fullTitle = "Plant Grow-Light & Window",
        description = "Sustained lux zone, window heading, obstruction check"
    ),
    PHOTOGRAPHY(
        shortLabel = "Photo / Video",
        fullTitle = "Photography & Video Exposure",
        description = "EV100 estimate, light direction, AE stability"
    ),
    OUTDOOR_HEAT(
        shortLabel = "Outdoor Heat",
        fullTitle = "Outdoor & Heat Safety",
        description = "High sunlight (>10k lux) + battery temperature guard"
    )
}

enum class PresetStatus(val label: String) {
    PASS("PASS"),
    ADJUST("ADJUST"),
    WARNING("WARNING")
}

data class PresetEvaluation(
    val profile: PresetProfile,
    val status: PresetStatus,
    val headline: String,
    val keyMetric: String,
    val tips: List<String>
)
