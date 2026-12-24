package app.tehrawidg.domain

import java.time.LocalDate

/**
 * A date in the Solar Hijri calendar, written in English. The 33-year leap cycle used here agrees with the official
 * calendar for the years 1300 to 1500 (1921 to 2122).
 */
data class JalaliDate(val year: Int, val month: Int, val day: Int) {
    val monthName: String get() = MONTHS[month - 1]

    /** "3 Dey 1405" */
    override fun toString() = "$day $monthName $year"

    companion object {
        private val MONTHS = listOf(
            "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
            "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand",
        )
        private const val KNOWN_YEAR = 1405
        private val KNOWN_NOWRUZ = LocalDate.of(2026, 3, 21).toEpochDay()

        fun of(date: LocalDate): JalaliDate {
            val epochDay = date.toEpochDay()
            var year = date.year - 621
            if (nowruz(year) > epochDay) year--
            val dayOfYear = (epochDay - nowruz(year)).toInt()
            // Six months of 31 days, then months of 30. Esfand is whatever is left.
            return if (dayOfYear < 186) {
                JalaliDate(year, dayOfYear / 31 + 1, dayOfYear % 31 + 1)
            } else {
                JalaliDate(year, (dayOfYear - 186) / 30 + 7, (dayOfYear - 186) % 30 + 1)
            }
        }

        private fun nowruz(year: Int): Long =
            KNOWN_NOWRUZ + 365L * (year - KNOWN_YEAR) + leapYearsBefore(year) - leapYearsBefore(KNOWN_YEAR)

        private fun leapYearsBefore(year: Int) = (8 * year + 21).floorDiv(33)
    }
}
