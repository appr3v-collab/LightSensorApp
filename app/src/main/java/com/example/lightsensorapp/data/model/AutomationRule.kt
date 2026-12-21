package com.example.lightsensorapp.data.model

import org.json.JSONArray
import org.json.JSONObject

enum class RuleCondition(val label: String) {
    GREATER_THAN("Lux > Threshold"),
    LESS_THAN("Lux < Threshold")
}

enum class RuleDuration(val label: String, val seconds: Int) {
    INSTANT("Instant (0s)", 0),
    MIN_1("1 min", 60),
    MIN_5("5 min", 300),
    MIN_10("10 min", 600)
}

enum class RuleTimeWindowMode(val label: String) {
    ALL_DAY("All Day"),
    CUSTOM("Custom Start-End Hour")
}

data class AutomationRule(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "Rule 1",
    val enabled: Boolean = true,
    val condition: RuleCondition = RuleCondition.GREATER_THAN,
    val thresholdLux: Float = 500f,
    val duration: RuleDuration = RuleDuration.INSTANT,
    val timeWindow: RuleTimeWindowMode = RuleTimeWindowMode.ALL_DAY,
    val startHour: Int = 9,
    val endHour: Int = 17,
    val webhookUrl: String = "",
    val broadcastEnabled: Boolean = true,
    val cooldownSec: Int = 8
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("name", name)
            put("enabled", enabled)
            put("condition", condition.name)
            put("thresholdLux", thresholdLux.toDouble())
            put("duration", duration.name)
            put("timeWindow", timeWindow.name)
            put("startHour", startHour)
            put("endHour", endHour)
            put("webhookUrl", webhookUrl)
            put("broadcastEnabled", broadcastEnabled)
            put("cooldownSec", cooldownSec)
        }
    }

    companion object {
        fun fromJson(json: JSONObject): AutomationRule {
            return AutomationRule(
                id = json.optString("id", java.util.UUID.randomUUID().toString()),
                name = json.optString("name", "Rule"),
                enabled = json.optBoolean("enabled", true),
                condition = runCatching { RuleCondition.valueOf(json.optString("condition", "GREATER_THAN")) }.getOrDefault(RuleCondition.GREATER_THAN),
                thresholdLux = json.optDouble("thresholdLux", 500.0).toFloat(),
                duration = runCatching { RuleDuration.valueOf(json.optString("duration", "INSTANT")) }.getOrDefault(RuleDuration.INSTANT),
                timeWindow = runCatching { RuleTimeWindowMode.valueOf(json.optString("timeWindow", "ALL_DAY")) }.getOrDefault(RuleTimeWindowMode.ALL_DAY),
                startHour = json.optInt("startHour", 9),
                endHour = json.optInt("endHour", 17),
                webhookUrl = json.optString("webhookUrl", ""),
                broadcastEnabled = json.optBoolean("broadcastEnabled", true),
                cooldownSec = json.optInt("cooldownSec", 8)
            )
        }

        fun listToJsonString(rules: List<AutomationRule>): String {
            val arr = JSONArray()
            rules.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(str: String?): List<AutomationRule> {
            if (str.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(str)
                val list = mutableListOf<AutomationRule>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i)
                    if (obj != null) {
                        list.add(fromJson(obj))
                    }
                }
                list
            }.getOrDefault(emptyList())
        }
    }
}
