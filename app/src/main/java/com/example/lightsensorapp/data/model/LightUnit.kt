package com.example.lightsensorapp.data.model

enum class LightUnit(val label: String, val symbol: String) {
    LUX("Lux", "lux"),
    FOOT_CANDLES("Foot-Candles", "fc"),
    PPFD("PPFD", "µmol/m²/s");

    fun convert(calibratedLux: Float): Float {
        return when (this) {
            LUX -> calibratedLux
            FOOT_CANDLES -> calibratedLux * 0.092903f
            PPFD -> calibratedLux * 0.0185f
        }
    }

    fun next(): LightUnit {
        return when (this) {
            LUX -> FOOT_CANDLES
            FOOT_CANDLES -> PPFD
            PPFD -> LUX
        }
    }
}
