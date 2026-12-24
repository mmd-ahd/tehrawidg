package app.tehrawidg.domain

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class JalaliDateTest {
    @Test
    fun `known dates`() {
        assertEquals("3 Dey 1405", JalaliDate.of(LocalDate.of(2026, 12, 24)).toString())
        assertEquals("1 Farvardin 1405", JalaliDate.of(LocalDate.of(2026, 3, 21)).toString())
        assertEquals("29 Esfand 1404", JalaliDate.of(LocalDate.of(2026, 3, 20)).toString())
        assertEquals("30 Esfand 1403", JalaliDate.of(LocalDate.of(2025, 3, 20)).toString())
        assertEquals("22 Bahman 1357", JalaliDate.of(LocalDate.of(1979, 2, 11)).toString())
    }

    /** Every day of two centuries against the calendar built into Android. */
    @Test
    fun `agrees with ICU from 1300 to 1500`() {
        val icu = Calendar.getInstance(TimeZone.GMT_ZONE, ULocale("en@calendar=persian"))
        val end = LocalDate.of(2122, 3, 1).toEpochDay()
        for (day in LocalDate.of(1921, 3, 21).toEpochDay()..end) {
            icu.timeInMillis = day * 86_400_000
            val expected = JalaliDate(icu.get(Calendar.YEAR), icu.get(Calendar.MONTH) + 1, icu.get(Calendar.DAY_OF_MONTH))
            assertEquals(expected, JalaliDate.of(LocalDate.ofEpochDay(day)))
        }
    }
}
