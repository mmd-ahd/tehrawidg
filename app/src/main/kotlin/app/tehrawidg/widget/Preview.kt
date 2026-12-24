package app.tehrawidg.widget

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

/** A clear day in Tehran, used only for pictures in the launcher's widget picker. */
fun previewSnapshot(time: LocalTime = LocalTime.NOON): WidgetSnapshot {
    val zone = ZoneId.of(Place.Tehran.zoneId)
    val now: Instant = LocalDate.of(2026, 12, 24).atTime(time).atZone(zone).toInstant()
    val forecast = Forecast(
        fetchedAt = now,
        zoneId = zone.id,
        current = Forecast.Current(now, temperature = 9.0, feelsLike = 7.0, humidity = null, windSpeed = null, condition = Condition.CLEAR),
        hours = emptyList(),
        days = listOf(Forecast.Day(LocalDate.of(2026, 12, 24), high = 10.0, low = 1.0, condition = Condition.CLEAR, precipitationChance = null)),
    )
    return WidgetSnapshot(
        now = now,
        phoneZone = zone,
        is24Hour = false,
        temperatureUnit = TemperatureUnit.CELSIUS,
        places = listOf(Place.Tehran),
        weather = mapOf(Place.Tehran.id to PlaceWeather(forecast, air = null)),
    )
}
