package app.tehrawidg.domain.design

import kotlinx.serialization.Serializable
import java.time.ZoneId

/** A city on a world clock. It needs no weather, so it doesn't have to be one of the user's places. */
@Serializable
data class City(val name: String, val zoneId: String) {
    /** Null when this phone's time zone data doesn't know the zone. */
    val zone: ZoneId? get() = runCatching { ZoneId.of(zoneId) }.getOrNull()

    companion object {
        val COUNT = 2..4
        private const val MAX_NAME = 40

        /** Tehran and cities with many Iranians, from west to east. */
        val SUGGESTED = listOf(
            City("Tehran", "Asia/Tehran"),
            City("Los Angeles", "America/Los_Angeles"),
            City("Vancouver", "America/Vancouver"),
            City("Houston", "America/Chicago"),
            City("New York", "America/New_York"),
            City("Toronto", "America/Toronto"),
            City("London", "Europe/London"),
            City("Paris", "Europe/Paris"),
            City("Berlin", "Europe/Berlin"),
            City("Stockholm", "Europe/Stockholm"),
            City("Istanbul", "Europe/Istanbul"),
            City("Dubai", "Asia/Dubai"),
            City("Kabul", "Asia/Kabul"),
            City("Kuala Lumpur", "Asia/Kuala_Lumpur"),
            City("Tokyo", "Asia/Tokyo"),
            City("Sydney", "Australia/Sydney"),
        )
        val FIRST_CHOICE = SUGGESTED.filter { it.name in setOf("Tehran", "London", "Toronto") }

        /** Two to four different cities this phone can tell the time for, whatever file they came from. */
        fun repaired(cities: List<City>): List<City> {
            val good = cities.map { it.copy(name = it.name.filterNot(Char::isISOControl).trim().take(MAX_NAME)) }
                .filter { it.name.isNotEmpty() && it.zone != null }.distinct()
            return if (good.size >= COUNT.first) good.take(COUNT.last) else (good + (FIRST_CHOICE - good.toSet())).take(COUNT.first)
        }
    }
}
