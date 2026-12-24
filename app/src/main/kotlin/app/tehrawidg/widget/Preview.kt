package app.tehrawidg.widget

import app.tehrawidg.domain.AirQuality
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.PlaceWeather
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WidgetSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A clear winter day in Tehran, used only for pictures in the launcher's widget picker. */
fun previewSnapshot(time: LocalTime = LocalTime.NOON): WidgetSnapshot {
    val zone = ZoneId.of(Place.Tehran.zoneId)
    val today = LocalDate.of(2026, 12, 24)
    val now: Instant = today.atTime(time).atZone(zone).toInstant()
    val midnight = today.atStartOfDay(zone).toInstant()
    val day = listOf(3, 2, 2, 1, 1, 1, 1, 2, 4, 6, 8, 9, 9, 10, 10, 9, 8, 7, 6, 5, 5, 4, 4, 3)
    val sky = listOf(Condition.CLEAR, Condition.PARTLY_CLOUDY, Condition.CLOUDY, Condition.RAIN, Condition.SNOW, Condition.PARTLY_CLOUDY, Condition.CLEAR)
    val rain = listOf(0, 0, 10, 70, 60, 10, 0)
    val forecast = Forecast(
        fetchedAt = now,
        zoneId = zone.id,
        current = Forecast.Current(now, temperature = 9.0, feelsLike = 7.0, humidity = null, windSpeed = null, condition = Condition.CLEAR),
        hours = List(48) { hour ->
            val evening = if (hour in 18..24) Condition.PARTLY_CLOUDY else Condition.CLEAR
            Forecast.Hour(midnight.plus(hour.toLong(), ChronoUnit.HOURS), day[hour % 24].toDouble(), evening, precipitationChance = 0)
        },
        days = List(7) {
            Forecast.Day(today.plusDays(it.toLong()), high = listOf(10, 11, 9, 7, 4, 6, 8)[it].toDouble(), low = listOf(1, 2, 3, 2, -1, -2, 0)[it].toDouble(), condition = sky[it], precipitationChance = rain[it])
        },
    )
    val air = AirQuality(
        fetchedAt = now,
        current = AirQuality.Current(now, usAqi = 118, pm25 = 42.0, pm10 = 76.0, nitrogenDioxide = null, ozone = null, dust = null),
        hours = emptyList(),
    )
    return WidgetSnapshot(
        now = now,
        phoneZone = zone,
        is24Hour = false,
        temperatureUnit = TemperatureUnit.CELSIUS,
        places = listOf(Place.Tehran),
        weather = mapOf(Place.Tehran.id to PlaceWeather(forecast, air)),
    )
}
