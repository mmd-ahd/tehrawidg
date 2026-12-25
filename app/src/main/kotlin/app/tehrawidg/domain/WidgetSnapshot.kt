package app.tehrawidg.domain

import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.City
import app.tehrawidg.domain.design.Hours
import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.SceneLight
import app.tehrawidg.domain.design.WidgetDesign
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Everything a widget shows, at one moment. */
data class WidgetSnapshot(
    val now: Instant,
    val phoneZone: ZoneId,
    val is24Hour: Boolean,
    val temperatureUnit: TemperatureUnit,
    /** In the user's order. A widget without a place of its own shows the first one. */
    val places: List<Place>,
    val weather: Map<String, PlaceWeather>,
    /** How each placed widget looks, by its Android widget ID. */
    val designs: Map<Int, WidgetDesign> = emptyMap(),
    val windUnit: WindUnit = WindUnit.KMH,
) {
    val place: Place? get() = places.firstOrNull()
    val forecast: Forecast? get() = place?.let { weather[it.id]?.forecast }
    val today: LocalDate get() = now.atZone(phoneZone).toLocalDate()

    /** The light at the first place, to go with its weather. */
    val weatherLight: Spot get() = place?.spot ?: clockLight

    /**
     * The light that goes with the phone's clock: that of a saved place with the same time. Without one, the sun is
     * guessed from the time zone, which is right to within an hour or so nearly everywhere.
     */
    val clockLight: Spot
        get() {
            val offset = phoneZone.rules.getOffset(now)
            return places.firstOrNull { it.zone?.rules?.getOffset(now) == offset }?.spot
                ?: Spot(Place.Tehran.latitude, offset.totalSeconds / SECONDS_PER_DEGREE)
        }

    /** The weather outside at the first place, as a scene can show it. Clear when nothing recent is known. */
    val sceneWeather: SceneWeather
        get() {
            val here = place?.let { weather[it.id] } ?: return SceneWeather.CLEAR
            val air = here.air
            val dust = air?.current?.takeIf { Duration.between(it.time, now).abs() <= DUST_VALID_FOR }?.dust
            return SceneWeather.of(here.forecast?.at(now)?.condition, air?.aqiAt(now), dust)
        }

    /** The place a scene shows now and what it looks like there. [light] is where a scene with real light gets it from. */
    fun scene(background: Background.Scene, light: Spot): Pair<Landmark, SceneMoment> {
        val local = now.atZone(phoneZone)
        val part = when (background.light) {
            SceneLight.REAL -> light.dayPart(now)
            SceneLight.DAWN -> DayPart.DAWN
            SceneLight.DAY -> DayPart.DAY
            SceneLight.SUNSET -> DayPart.SUNSET
            SceneLight.NIGHT -> DayPart.NIGHT
        }
        // One step of the drawn moon is about a day, so a new picture isn't needed more often.
        val moon = ((moonAge(now) * 30).roundToInt() / 30.0).mod(1.0)
        return background.view.landmark(today, sceneWeather) to SceneMoment(
            part = part,
            weather = if (background.weather) sceneWeather else SceneWeather.CLEAR,
            season = if (background.calendar) Season.of(JalaliDate.of(today)) else Season.SUMMER,
            holiday = if (background.calendar) Holiday.of(today, local.toLocalTime()) else null,
            // A scene that is always at night always has its moon.
            moonAge = moon.takeIf { background.light != SceneLight.REAL || light.isMoonUp(now) },
        )
    }

    /** The same moment, seen by one widget: its own place comes first. If that was removed, the first one is left. */
    fun forDesign(design: WidgetDesign): WidgetSnapshot {
        val own = places.firstOrNull { it.id == design.placeId }
        return copy(
            places = if (own == null) places else listOf(own) + (places - own),
            temperatureUnit = design.unit.unit ?: temperatureUnit,
            windUnit = design.wind.unit ?: windUnit,
            is24Hour = when (design.hours) {
                Hours.PHONE -> is24Hour
                Hours.H12 -> false
                Hours.H24 -> true
            },
        )
    }

    /** When any of the placed widgets would next look different without new data. */
    fun nextChange(): Instant = (designs.values.map { forDesign(it).ownNextChange(it.cities) } + ownNextChange()).min()

    /**
     * Other light, a new day, or a measured temperature
     * that has become too old and gives way to the hourly forecast.
     */
    private fun ownNextChange(cities: List<City> = emptyList()): Instant {
        val midnight = today.plusDays(1).atStartOfDay(phoneZone).toInstant()
        val reading = forecast?.at(now)
        val readingEnds = when {
            reading == null -> null
            reading.isForecast -> now.truncatedTo(ChronoUnit.HOURS).plus(Duration.ofHours(1))
            else -> forecast?.current?.time?.plus(Forecast.CURRENT_VALID_FOR)?.plusSeconds(1)
        }
        // Every zone that matters has a midnight of its own, and hourly forecasts and holidays change on the hour.
        val midnights = (cities.mapNotNull { it.zone } + listOfNotNull(place?.zone)).map { zone ->
            now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
        }
        // A city that moves its clocks changes the difference on a world clock.
        val shifts = cities.mapNotNull { it.zone?.rules?.nextTransition(now)?.instant }
        val hour = if (forecast == null) null else now.truncatedTo(ChronoUnit.HOURS).plus(Duration.ofHours(1))
        return (midnights + shifts + listOfNotNull(midnight, hour, readingEnds, weatherLight.nextDayPartChange(now), clockLight.nextDayPartChange(now))).min()
    }

    private val Place.spot get() = Spot(latitude, longitude)

    private companion object {
        const val SECONDS_PER_DEGREE = 240.0
        val DUST_VALID_FOR: Duration = Duration.ofHours(6)
    }
}

/** The places that placed widgets need weather for: the first one, and those that a widget chose itself. */
fun List<Place>.shownBy(designs: Collection<WidgetDesign>): List<Place> {
    val chosen = designs.mapNotNull { it.placeId }.toSet()
    return filterIndexed { index, place -> index == 0 || place.id in chosen }
}
