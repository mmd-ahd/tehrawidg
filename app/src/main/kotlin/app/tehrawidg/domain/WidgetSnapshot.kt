package app.tehrawidg.domain

import app.tehrawidg.domain.design.WidgetDesign
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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

    /** The same moment, seen by one widget: its own place comes first. If that was removed, the first one is left. */
    fun forDesign(design: WidgetDesign): WidgetSnapshot {
        val own = places.firstOrNull { it.id == design.placeId }
        return copy(
            places = if (own == null) places else listOf(own) + (places - own),
            temperatureUnit = design.unit.unit ?: temperatureUnit,
        )
    }

    /** When any of the placed widgets would next look different without new data. */
    fun nextChange(): Instant = (designs.values.map { forDesign(it).ownNextChange() } + ownNextChange()).min()

    /**
     * Other light, a new day, or a measured temperature
     * that has become too old and gives way to the hourly forecast.
     */
    private fun ownNextChange(): Instant {
        val midnight = today.plusDays(1).atStartOfDay(phoneZone).toInstant()
        val reading = forecast?.at(now)
        val readingEnds = when {
            reading == null -> null
            reading.isForecast -> now.truncatedTo(ChronoUnit.HOURS).plus(Duration.ofHours(1))
            else -> forecast?.current?.time?.plus(Forecast.CURRENT_VALID_FOR)?.plusSeconds(1)
        }
        return listOfNotNull(midnight, readingEnds, weatherLight.nextDayPartChange(now), clockLight.nextDayPartChange(now)).min()
    }

    private val Place.spot get() = Spot(latitude, longitude)

    private companion object {
        const val SECONDS_PER_DEGREE = 240.0
    }
}
