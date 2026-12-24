package app.tehrawidg.domain

/** Weather as the app shows it. Open-Meteo reports WMO codes; [fromWmo] is the only place that knows them. */
enum class Condition {
    CLEAR, MOSTLY_CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, HEAVY_RAIN, FREEZING_RAIN, SNOW, HEAVY_SNOW, STORM;

    companion object {
        fun fromWmo(code: Int): Condition? = when (code) {
            0 -> CLEAR
            1 -> MOSTLY_CLEAR
            2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55 -> DRIZZLE
            56, 57, 66, 67 -> FREEZING_RAIN
            61, 63, 80, 81 -> RAIN
            65, 82 -> HEAVY_RAIN
            71, 73, 77, 85 -> SNOW
            75, 86 -> HEAVY_SNOW
            95, 96, 99 -> STORM
            else -> null
        }
    }
}
