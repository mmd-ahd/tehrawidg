@file:UseSerializers(InstantSerializer::class, LocalDateSerializer::class)

package app.tehrawidg.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Temperatures are always °C and wind always km/h here. Conversion happens when text is made. */
@Serializable
data class Forecast(
    val fetchedAt: Instant,
    val zoneId: String,
    val current: Current,
    val hours: List<Hour>,
    val days: List<Day>,
) {
    @Serializable
    data class Current(
        val time: Instant,
        val temperature: Double,
        val feelsLike: Double?,
        val humidity: Int?,
        val windSpeed: Double?,
        val condition: Condition?,
    )

    @Serializable
    data class Hour(
        val time: Instant,
        val temperature: Double,
        val condition: Condition?,
        val precipitationChance: Int?,
    )

    @Serializable
    data class Day(
        val date: LocalDate,
        val high: Double,
        val low: Double,
        val condition: Condition?,
        val precipitationChance: Int?,
    )

    /**
     * The best reading for [now]. A measured value is used while it is recent. After that the cached hourly forecast
     * takes over, so an offline widget doesn't show this morning's temperature at night. Null once the cache runs out.
     */
    fun at(now: Instant): Reading? {
        if (Duration.between(current.time, now).abs() <= CURRENT_VALID_FOR) {
            return Reading(current.temperature, current.condition, current.feelsLike, current.humidity, current.windSpeed, isForecast = false)
        }
        val hour = hours.lastOrNull { it.time <= now }?.takeIf { now < it.time.plus(HOUR) } ?: return null
        return Reading(hour.temperature, hour.condition, feelsLike = null, humidity = null, windSpeed = null, isForecast = true)
    }

    companion object {
        private val HOUR = Duration.ofHours(1)
        val CURRENT_VALID_FOR: Duration = Duration.ofMinutes(90)
    }
}

data class Reading(
    val temperature: Double,
    val condition: Condition?,
    val feelsLike: Double?,
    val humidity: Int?,
    val windSpeed: Double?,
    /** True when the value comes from an older forecast rather than a recent measurement. */
    val isForecast: Boolean,
)

/** Pollutants are in μg/m³. The index is the US AQI, estimated by a model rather than read from a local station. */
@Serializable
data class AirQuality(
    val fetchedAt: Instant,
    val current: Current,
    val hours: List<Hour>,
) {
    @Serializable
    data class Current(
        val time: Instant,
        val usAqi: Int,
        val pm25: Double?,
        val pm10: Double?,
        val nitrogenDioxide: Double?,
        val ozone: Double?,
        val dust: Double?,
    )

    @Serializable
    data class Hour(val time: Instant, val usAqi: Int)

    /** The index for the hour containing [now], or null when the cached forecast doesn't reach it. */
    fun aqiAt(now: Instant): Int? =
        hours.lastOrNull { it.time <= now }?.takeIf { now < it.time.plus(Duration.ofHours(1)) }?.usAqi
            ?: current.usAqi.takeIf { Duration.between(current.time, now).abs() <= Duration.ofMinutes(90) }
}

/** The six US EPA bands. */
enum class AqiLevel {
    GOOD, MODERATE, UNHEALTHY_FOR_SENSITIVE, UNHEALTHY, VERY_UNHEALTHY, HAZARDOUS;

    companion object {
        fun of(usAqi: Int): AqiLevel = when {
            usAqi <= 50 -> GOOD
            usAqi <= 100 -> MODERATE
            usAqi <= 150 -> UNHEALTHY_FOR_SENSITIVE
            usAqi <= 200 -> UNHEALTHY
            usAqi <= 300 -> VERY_UNHEALTHY
            else -> HAZARDOUS
        }
    }
}

/** Everything cached for one place. Either half can be missing or older than the other. */
data class PlaceWeather(val forecast: Forecast?, val air: AirQuality?)
