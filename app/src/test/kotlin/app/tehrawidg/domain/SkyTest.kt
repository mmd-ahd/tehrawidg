package app.tehrawidg.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SkyTest {
    private val tehran = Spot(Place.Tehran.latitude, Place.Tehran.longitude)
    private val zone = ZoneId.of("Asia/Tehran")

    private fun at(date: String, time: String): Instant = LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(zone).toInstant()

    /** Sunrise and sunset in Tehran on the winter and summer solstice, from published tables: 7:11, 16:55, 4:48, 19:23. */
    @Test
    fun `scenes change around the real sunrise and sunset`() {
        assertEquals(DayPart.NIGHT, tehran.dayPart(at("2026-12-21", "06:30")))
        assertEquals(DayPart.DAWN, tehran.dayPart(at("2026-12-21", "07:11")))
        assertEquals(DayPart.DAY, tehran.dayPart(at("2026-12-21", "12:00")))
        assertEquals(DayPart.SUNSET, tehran.dayPart(at("2026-12-21", "16:55")))
        assertEquals(DayPart.NIGHT, tehran.dayPart(at("2026-12-21", "17:45")))
        assertEquals(DayPart.DAWN, tehran.dayPart(at("2026-06-21", "04:48")))
        assertEquals(DayPart.DAY, tehran.dayPart(at("2026-06-21", "18:30")))
        assertEquals(DayPart.SUNSET, tehran.dayPart(at("2026-06-21", "19:23")))
    }

    @Test
    fun `a day in Tehran has four changes and each one is found to the minute`() {
        var time = at("2026-12-24", "00:00")
        val seen = List(4) {
            time = tehran.nextDayPartChange(time)!!
            assertTrue(tehran.dayPart(time) != tehran.dayPart(time.minusSeconds(60)))
            tehran.dayPart(time)
        }
        assertEquals(listOf(DayPart.DAWN, DayPart.DAY, DayPart.SUNSET, DayPart.NIGHT), seen)
        assertTrue(time < at("2026-12-24", "18:00"))
    }

    @Test
    fun `polar night and midnight sun work`() {
        val tromso = Spot(69.65, 18.96)
        assertEquals(DayPart.NIGHT, tromso.dayPart(Instant.parse("2026-12-21T23:00:00Z")))
        val pole = Spot(89.9, 0.0)
        assertEquals(DayPart.DAY, pole.dayPart(Instant.parse("2026-06-21T00:00:00Z")))
        assertNull(pole.nextDayPartChange(Instant.parse("2026-06-21T00:00:00Z")))
    }

    /** Published: new moon 2026-08-12 17:37 UTC (the solar eclipse), full moon 2026-12-24 01:28 UTC. */
    @Test
    fun `the moon has the right phase`() {
        val month = 29.53
        val newMoon = moonAge(Instant.parse("2026-08-12T17:37:00Z"))
        assertTrue("$newMoon", minOf(newMoon, 1 - newMoon) * month < 1)
        assertEquals(0.5, moonAge(Instant.parse("2026-12-24T01:28:00Z")), 1 / month)
        assertEquals(0.25, moonAge(Instant.parse("2026-12-24T01:28:00Z").minus(Duration.ofDays(7))), 1.5 / month)
    }

    @Test
    fun `sunrise and sunset match the published tables`() {
        fun close(expected: String, actual: Instant?, date: String) =
            assertTrue("$date $expected: ${actual?.atZone(zone)}", Duration.between(at(date, expected), actual).abs() <= Duration.ofMinutes(2))
        val winter = tehran.sunDay(LocalDate.parse("2026-12-21"), zone)
        close("07:11", winter.sunrise, "2026-12-21")
        close("16:55", winter.sunset, "2026-12-21")
        val summer = tehran.sunDay(LocalDate.parse("2026-06-21"), zone)
        close("04:48", summer.sunrise, "2026-06-21")
        close("19:23", summer.sunset, "2026-06-21")
        assertEquals("no sunrise in the polar night", SunDay(null, null), Spot(69.65, 18.96).sunDay(LocalDate.parse("2026-12-21"), ZoneId.of("Europe/Oslo")))
    }

    @Test
    fun `the moon rises when the full moon should`() {
        // A full moon stands opposite the sun: up all night and down at noon.
        assertTrue(tehran.isMoonUp(at("2026-12-24", "00:30")))
        assertTrue(!tehran.isMoonUp(at("2026-12-24", "12:00")))
        assertEquals(MoonPhase.FULL, MoonPhase.of(moonAge(at("2026-12-24", "05:00"))))
        assertEquals(MoonPhase.NEW, MoonPhase.of(0.99))
        assertEquals(MoonPhase.FIRST_QUARTER, MoonPhase.of(0.25))
        assertEquals(listOf(0, 50, 100, 50), listOf(0.0, 0.25, 0.5, 0.75).map(::moonLight))
    }
}
