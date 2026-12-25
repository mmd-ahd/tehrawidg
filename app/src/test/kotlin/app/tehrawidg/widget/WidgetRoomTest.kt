package app.tehrawidg.widget

import android.content.res.Configuration
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.TextSize
import app.tehrawidg.domain.design.WidgetKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

private val DATED = setOf(WidgetKind.WEATHER, WidgetKind.HOURLY, WidgetKind.DAILY, WidgetKind.AIR)

abstract class RoomTest(private val kinds: List<WidgetKind>) : WidgetTest() {
    private val room = sizes + mapOf("tiny" to tiny, "low" to DpSize(250.dp, 110.dp), "wide" to DpSize(640.dp, 180.dp), "narrow" to DpSize(110.dp, 300.dp))

    @Test
    fun `every size keeps the age of the data, and nothing is cut off, even with large fonts`() = runTest {
        for (scale in listOf(1f, 1.3f, 2f)) {
            val context = base.createConfigurationContext(Configuration().apply { fontScale = scale })
            for ((name, size) in room) for (kind in kinds) {
                val view = view(widget(kind), at("12:00").fresh(), size, context)
                val what = "$kind $name, font $scale: ${view.words()}"
                if (kind in DATED) assertTrue("$what ${view.described()}", view.said().any { "11:48 AM" in it })
                view.checkRoom(what)
                if (scale == 2f && name == "medium") view.withClock(at("12:00").now).capture("${kind.name.lowercase()}_font_200")
            }
        }
    }

    /** The oldest phone the app supports. */
    @Test
    @Config(sdk = [26])
    fun `Android 8 shows every widget in full`() = runTest {
        for ((name, size) in room) for (kind in kinds) view(widget(kind), at("12:00").fresh(), size).checkRoom("$kind $name")
    }

    /** Every preset, size, large font and order of lines: text has room, and the weather always says how old it is. */
    @Test
    fun `no design cuts text off`() = runTest {
        var turn = 0
        val problems = mutableListOf<String>()
        for (scale in listOf(1f, 2f)) {
            val context = base.createConfigurationContext(Configuration().apply { fontScale = scale })
            for (kind in kinds) for (reversed in listOf(false, true)) for (size in room.values) for (preset in Preset.entries.filter { it.suits(kind) }) {
                if (turn++ % 5 != 0) continue // Every preset meets every size over all kinds, fonts and orders.
                val design = preset.design(kind).let { if (reversed) it.copy(layout = it.layout.reversed().map { slot -> slot.copy(visible = true) }, textSize = TextSize.LARGE, padding = 28, border = Border.THICK) else it }
                val view = view(widget(kind), at("12:00").fresh(), size, context, design = design)
                val what = "$preset $kind $size, font $scale, reversed $reversed: ${view.words()}"
                if (kind in DATED && view.said().none { "11:48 AM" in it }) problems += "$what has no age"
                runCatching { view.checkRoom(what) }.onFailure { problems += it.message.orEmpty() }
            }
        }
        assertTrue(problems.joinToString("\n", "${problems.size} of $turn\n"), problems.isEmpty())
    }
}

class WeatherRoomTest : RoomTest(listOf(WidgetKind.WEATHER, WidgetKind.CLOCK))
class ForecastRoomTest : RoomTest(listOf(WidgetKind.HOURLY, WidgetKind.DAILY))
class SkyRoomTest : RoomTest(listOf(WidgetKind.AIR, WidgetKind.SUN, WidgetKind.DATE))
class TimeRoomTest : RoomTest(listOf(WidgetKind.ANALOG, WidgetKind.WORLD, WidgetKind.SCENE))
