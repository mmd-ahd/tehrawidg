package app.tehrawidg.domain

import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.SceneView
import java.time.LocalDate
import java.time.LocalTime

/** The weather as a scene can show it. */
enum class SceneWeather {
    CLEAR, FAIR, CLOUDY, RAIN, SNOW, FOG, DUST, SMOG, STORM;

    companion object {
        /** Tehran's worst smog days have an index above 150. Below that the haze is hard to see. */
        private const val SMOG_FROM = 151

        /** Micrograms of desert dust per cubic metre at which the sky turns yellow. */
        private const val DUST_FROM = 200.0

        /** Rain and snow clean the air, so dust and smog only show in dry weather. */
        fun of(condition: Condition?, usAqi: Int?, dust: Double?): SceneWeather = when (condition) {
            Condition.DRIZZLE, Condition.RAIN, Condition.HEAVY_RAIN, Condition.FREEZING_RAIN -> RAIN
            Condition.SNOW, Condition.HEAVY_SNOW -> SNOW
            Condition.STORM -> STORM
            Condition.FOG -> FOG
            else -> when {
                dust != null && dust >= DUST_FROM -> DUST
                usAqi != null && usAqi >= SMOG_FROM -> SMOG
                condition == Condition.CLOUDY -> CLOUDY
                condition == Condition.PARTLY_CLOUDY -> FAIR
                else -> CLEAR
            }
        }
    }
}

enum class Season {
    SPRING, SUMMER, AUTUMN, WINTER;

    companion object {
        /** The Iranian year starts with spring, and each season has three of its months. */
        fun of(date: JalaliDate) = entries[(date.month - 1) / 3]
    }
}

enum class Holiday {
    NOWRUZ, YALDA;

    companion object {
        /**
         * Nowruz lasts from the last days of Esfand, when the haft-sin table is laid, to the picnic day of 13 Farvardin.
         * Yalda is the evening of the last day of Azar and the night after it.
         */
        fun of(date: LocalDate, time: LocalTime): Holiday? {
            val today = JalaliDate.of(date)
            val yesterday = JalaliDate.of(date.minusDays(1))
            return when {
                today.month == 12 && today.day >= 25 || today.month == 1 && today.day <= 13 -> NOWRUZ
                today.month == 9 && today.day == 30 && time.hour >= 16 -> YALDA
                yesterday.month == 9 && yesterday.day == 30 && time.hour < 7 -> YALDA
                else -> null
            }
        }
    }
}

/** Everything about a moment that changes how a scene is drawn. */
data class SceneMoment(
    val part: DayPart,
    val weather: SceneWeather = SceneWeather.CLEAR,
    val season: Season = Season.SUMMER,
    val holiday: Holiday? = null,
    /** Null when the moon is below the horizon. */
    val moonAge: Double? = null,
)

/** The landmark this choice stands for on [date] in this [weather]. */
fun SceneView.landmark(date: LocalDate, weather: SceneWeather): Landmark = landmark ?: when (this) {
    SceneView.ROTATE -> Landmark.entries[date.toEpochDay().mod(Landmark.entries.size)]
    else -> when (weather) {
        SceneWeather.CLEAR -> Landmark.DAMAVAND
        SceneWeather.FAIR -> Landmark.TABIAT
        SceneWeather.CLOUDY -> Landmark.GOLESTAN
        SceneWeather.RAIN -> Landmark.VALIASR
        SceneWeather.SNOW -> Landmark.DARBAND
        SceneWeather.FOG, SceneWeather.SMOG -> Landmark.MILAD
        SceneWeather.DUST -> Landmark.AZADI
        SceneWeather.STORM -> Landmark.BAZAAR
    }
}
