package app.tehrawidg.domain

import app.tehrawidg.Noon
import app.tehrawidg.Toronto
import app.tehrawidg.forecast
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class WidgetSnapshotTest {
    private val tehranZone = ZoneId.of("Asia/Tehran")

    private fun snapshot(now: Instant, zone: ZoneId = tehranZone, places: List<Place> = listOf(Place.Tehran), forecast: Forecast? = null) =
        WidgetSnapshot(now, zone, true, TemperatureUnit.CELSIUS, places, places.take(1).associate { it.id to PlaceWeather(forecast, null) })

    @Test
    fun `the clock has the light of the phone's time, wherever the first place is`() {
        val noonInToronto = Instant.parse("2026-12-24T17:00:00Z")
        val inToronto = snapshot(noonInToronto, Toronto.zone!!, listOf(Place.Tehran, Toronto))
        assertEquals(DayPart.DAY, inToronto.clockLight.dayPart(noonInToronto))
        assertEquals(DayPart.NIGHT, inToronto.weatherLight.dayPart(noonInToronto))
        // No saved place shares this time zone, so the light is estimated from the zone.
        for (zone in listOf("America/Vancouver", "Europe/Berlin", "Australia/Perth", "Asia/Tokyo")) {
            val noon = Instant.parse("2026-12-24T00:00:00Z").atZone(ZoneId.of(zone)).withHour(12).toInstant()
            assertEquals(zone, DayPart.DAY, snapshot(noon, ZoneId.of(zone)).clockLight.dayPart(noon))
        }
    }

    @Test
    fun `the next change is whatever comes first`() {
        // The measured temperature is good for 90 minutes.
        assertEquals(Noon.plus(Duration.ofMinutes(90)).plusSeconds(1), snapshot(Noon, forecast = forecast(Noon)).nextChange())
        // After that the hourly forecast takes over, hour by hour.
        val later = Noon.plus(Duration.ofMinutes(100))
        assertEquals(DayPart.DAY, snapshot(later).weatherLight.dayPart(later))
        assertEquals(Instant.parse("2026-12-24T11:00:00Z"), snapshot(later, forecast = forecast(Noon)).nextChange())
        // Without weather only the light and the date are left.
        assertEquals(DayPart.SUNSET, Spot(35.69, 51.42).dayPart(snapshot(Noon).nextChange()))
        val evening = Instant.parse("2026-12-24T18:00:00Z")
        assertEquals(Instant.parse("2026-12-24T20:30:00Z"), snapshot(evening).nextChange())
    }

    @Test
    fun `the next change is always in the future`() {
        var now = Instant.parse("2026-12-24T00:00:00Z")
        val weather = forecast(now)
        repeat(60) {
            val next = snapshot(now, forecast = weather).nextChange()
            assert(next > now) { "$now -> $next" }
            now = next
        }
    }
}
