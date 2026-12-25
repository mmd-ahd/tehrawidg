package app.tehrawidg.domain

import app.tehrawidg.Isfahan
import app.tehrawidg.Noon
import app.tehrawidg.Toronto
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.platform.hasOldIranianTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId

class WakeHistoryTest {
    private var now = Wake(Noon, boot = 7, running = Duration.ofHours(5), awake = Duration.ofHours(2))
    private var history = WakeHistory().woken(now)

    private fun after(hours: Long, used: Long, boot: Int = now.boot) {
        val time = Duration.ofHours(hours)
        now = Wake(now.at + time, boot, now.running + time, now.awake + Duration.ofHours(used))
        history = history.woken(now)
    }

    @Test
    fun `a day of normal use is never late`() {
        repeat(24 * 20) { after(hours = 1, used = 1) }
        after(hours = 9, used = 0)
        assertEquals(0, history.late.size)
    }

    @Test
    fun `one late update can be chance, two are a habit`() {
        after(hours = 14, used = 3)
        assertFalse(history.isOftenLate)
        after(hours = 14, used = 3)
        assertTrue(history.isOftenLate)
    }

    @Test
    fun `a phone nobody touched isn't late`() {
        after(hours = 60, used = 0)
        assertEquals(0, history.late.size)
    }

    @Test
    fun `days of sleep count twice, but a phone that was off doesn't`() {
        after(hours = 80, used = 20)
        assertEquals(2, history.late.size)
        history = WakeHistory().woken(now)
        after(hours = 80, used = 20, boot = 8)
        assertEquals(0, history.late.size)
    }

    @Test
    fun `old late updates are forgotten`() {
        after(hours = 80, used = 20)
        repeat(15 * 24) { after(hours = 1, used = 0) }
        assertEquals(0, history.late.size)
    }

    @Test
    fun `only places that a widget shows are refreshed in the background`() {
        val places = listOf(Place.Tehran, Isfahan, Toronto)
        assertEquals(listOf(Place.Tehran), places.shownBy(emptyList()))
        val designs = listOf(WidgetDesign(WidgetKind.WEATHER, placeId = Toronto.id), WidgetDesign(WidgetKind.CLOCK), WidgetDesign(WidgetKind.AIR, placeId = "gone"))
        assertEquals(listOf(Place.Tehran, Toronto), places.shownBy(designs))
        assertEquals(emptyList<Place>(), emptyList<Place>().shownBy(designs))
    }

    @Test
    fun `old time zone data is noticed`() {
        assertFalse("this computer knows Iran stopped changing its clocks", hasOldIranianTime(year = 2026))
        assertTrue("as it was in 2021", hasOldIranianTime(year = 2021))
        assertTrue(hasOldIranianTime(ZoneId.of("Europe/Berlin"), 2026))
    }
}
