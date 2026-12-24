package app.tehrawidg.domain

import app.tehrawidg.air
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.SceneLight
import app.tehrawidg.domain.design.SceneView
import app.tehrawidg.forecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SceneWeatherTest {
    @Test
    fun `every kind of weather has a scene`() {
        assertEquals(SceneWeather.CLEAR, SceneWeather.of(Condition.CLEAR, 60, 10.0))
        assertEquals(SceneWeather.FAIR, SceneWeather.of(Condition.PARTLY_CLOUDY, null, null))
        assertEquals(SceneWeather.CLOUDY, SceneWeather.of(Condition.CLOUDY, 120, null))
        assertEquals(SceneWeather.RAIN, SceneWeather.of(Condition.DRIZZLE, 190, 500.0))
        assertEquals(SceneWeather.SNOW, SceneWeather.of(Condition.HEAVY_SNOW, 190, null))
        assertEquals(SceneWeather.STORM, SceneWeather.of(Condition.STORM, null, null))
        assertEquals(SceneWeather.FOG, SceneWeather.of(Condition.FOG, 190, null))
        assertEquals(SceneWeather.SMOG, SceneWeather.of(Condition.CLEAR, 151, 20.0))
        assertEquals(SceneWeather.DUST, SceneWeather.of(Condition.CLOUDY, 300, 200.0))
        assertEquals(SceneWeather.CLEAR, SceneWeather.of(null, null, null))
    }

    /** From the calendar: 1 Farvardin 1405 was 21 March 2026, 30 Azar 1405 is 21 December 2026. */
    @Test
    fun `seasons and feast days follow the Iranian calendar`() {
        fun season(date: String) = Season.of(JalaliDate.of(LocalDate.parse(date)))
        assertEquals(listOf(Season.WINTER, Season.SPRING, Season.SPRING, Season.SUMMER), listOf("2026-03-20", "2026-03-21", "2026-06-21", "2026-06-22").map(::season))
        assertEquals(listOf(Season.AUTUMN, Season.AUTUMN, Season.WINTER), listOf("2026-09-23", "2026-12-21", "2026-12-22").map(::season))
        fun holiday(date: String, time: String = "12:00") = Holiday.of(LocalDate.parse(date), LocalTime.parse(time))
        assertEquals(listOf(null, Holiday.NOWRUZ, Holiday.NOWRUZ, Holiday.NOWRUZ, null), listOf("2026-03-15", "2026-03-16", "2026-03-21", "2026-04-02", "2026-04-03").map { holiday(it) })
        assertNull(holiday("2026-12-21", "15:59"))
        assertEquals(Holiday.YALDA, holiday("2026-12-21", "16:00"))
        assertEquals(Holiday.YALDA, holiday("2026-12-22", "06:59"))
        assertNull(holiday("2026-12-22", "07:00"))
        assertNull(holiday("2026-12-22", "18:00"))
    }

    private val zone = ZoneId.of("Asia/Tehran")
    private val noon = Instant.parse("2026-12-24T08:30:00Z")
    private fun snapshot(now: Instant = noon, condition: Condition = Condition.RAIN, aqi: Int = 80): WidgetSnapshot {
        val rainy = forecast(now).let { it.copy(current = it.current.copy(condition = condition)) }
        return WidgetSnapshot(now, zone, true, TemperatureUnit.CELSIUS, listOf(Place.Tehran), mapOf(Place.Tehran.id to PlaceWeather(rainy, air(now, aqi))))
    }

    private fun WidgetSnapshot.scene(background: Background.Scene) = scene(background, weatherLight)

    @Test
    fun `a scene shows the weather, season and light outside`() {
        val (place, moment) = snapshot().scene(Background.Scene())
        assertEquals(Landmark.AZADI, place)
        assertEquals(SceneMoment(DayPart.DAY, SceneWeather.RAIN, Season.WINTER, null, moonAge = null), moment)
        assertEquals(SceneWeather.SMOG, snapshot(condition = Condition.CLEAR, aqi = 180).scene(Background.Scene()).second.weather)
        val plain = snapshot().scene(Background.Scene(weather = false, calendar = false)).second
        assertEquals(SceneWeather.CLEAR to Season.SUMMER, plain.weather to plain.season)
    }

    @Test
    fun `a scene that is always at night always has a moon`() {
        val (_, moment) = snapshot().scene(Background.Scene(SceneLight.NIGHT))
        assertEquals(DayPart.NIGHT, moment.part)
        assertNotNull(moment.moonAge)
        assertNotNull("the full moon is up at night", snapshot(Instant.parse("2026-12-23T21:00:00Z")).scene(Background.Scene()).second.moonAge)
    }

    @Test
    fun `rotating shows every place in turn, matching follows the weather`() {
        val day = LocalDate.parse("2026-12-24")
        val week = List(Landmark.entries.size) { SceneView.ROTATE.landmark(day.plusDays(it.toLong()), SceneWeather.CLEAR) }
        assertEquals(Landmark.entries.toSet(), week.toSet())
        assertEquals("the same place all day, whatever the weather", week[0], SceneView.ROTATE.landmark(day, SceneWeather.RAIN))
        assertEquals("every place suits some weather", Landmark.entries.toSet(), SceneWeather.entries.map { SceneView.MATCH.landmark(day, it) }.toSet())
    }
}
