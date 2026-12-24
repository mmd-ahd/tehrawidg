package app.tehrawidg.domain

import app.tehrawidg.Noon
import app.tehrawidg.air
import app.tehrawidg.forecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class WeatherTest {
    private fun hours(n: Long) = Duration.ofHours(n)

    @Test
    fun `every WMO code Open-Meteo documents has a condition`() {
        val documented = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99)
        assertEquals(emptyList<Int>(), documented.filter { Condition.fromWmo(it) == null })
        assertNull(Condition.fromWmo(42))
    }

    @Test
    fun `a recent measurement is used as it is`() {
        val reading = forecast().at(Noon.plus(Duration.ofMinutes(89)))!!
        assertEquals(7.5, reading.temperature, 0.0)
        assertFalse(reading.isForecast)
    }

    @Test
    fun `an old cache falls back to the forecast for the present hour`() {
        val reading = forecast().at(Noon.plus(hours(5)).plusSeconds(1800))!!
        assertEquals(2.5, reading.temperature, 0.0)
        assertEquals(Condition.CLOUDY, reading.condition)
        assertNull(reading.feelsLike)
        assertTrue(reading.isForecast)
    }

    @Test
    fun `nothing is shown once the cached forecast has run out`() {
        assertEquals(-39.5, forecast().at(Noon.plus(hours(48)).minusSeconds(1))!!.temperature, 0.0)
        assertNull(forecast().at(Noon.plus(hours(48))))
        assertNull(air().aqiAt(Noon.plus(hours(24))))
    }

    @Test
    fun `a phone clock set to the past shows nothing instead of a wrong hour`() {
        assertNull(forecast().at(Noon.minus(hours(5))))
    }

    @Test
    fun `AQI bands change exactly at the EPA limits`() {
        val edges = listOf(0, 50, 51, 100, 101, 150, 151, 200, 201, 300, 301, 500).map(AqiLevel::of)
        assertEquals(AqiLevel.entries.flatMap { listOf(it, it) }, edges)
    }

    @Test
    fun `units convert`() {
        assertEquals(-40.0, TemperatureUnit.FAHRENHEIT.fromCelsius(-40.0), 1e-9)
        assertEquals(10.0, WindUnit.MS.fromKmh(36.0), 1e-9)
        assertEquals(1.0, WindUnit.MPH.fromKmh(1.609344), 1e-9)
    }

    @Test
    fun `an unknown time zone gives no clock rather than a wrong one`() {
        assertNull(Place.Tehran.copy(zoneId = "Asia/Nowhere").zone)
        assertEquals("Asia/Tehran", Place.Tehran.zone!!.id)
    }
}
