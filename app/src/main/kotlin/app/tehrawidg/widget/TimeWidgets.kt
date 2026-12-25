package app.tehrawidg.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.glance.LocalContext
import app.tehrawidg.R
import app.tehrawidg.domain.JalaliDate
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Align
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.City
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.inEnglish
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.Sheet
import app.tehrawidg.ui.editor.label
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private fun format(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)

private val LONG_GREGORIAN = format("MMMM d, yyyy")
private val SHORT_GREGORIAN = format("MMM d, yyyy")
private val DAY_AND_MONTH = format("EEE, MMM d")
private val MONTH_AND_DAY = format("MMM d")
private val WEEKDAY = format("EEEE")
private val SHORT_WEEKDAY = format("EEE")

/** Hands that Android moves by itself, so they are right even when the app isn't running. */
class AnalogWidget : TehraWidget(WidgetKind.ANALOG) {
    override val previewTime: LocalTime = LocalTime.of(16, 50)

    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        // Android describes the running clock to TalkBack, and the dates speak for themselves.
        Frame(renderer, snapshot, design, snapshot.clockLight, description = null, Sheet.DISC) { room ->
            val dates = design.shown().mapNotNull {
                when (it) {
                    Element.JALALI -> JalaliDate.of(snapshot.today).let { date -> Words("${date.day} ${date.monthName}", short = "${date.day} ${date.monthName.take(3)}") }
                    Element.GREGORIAN -> Words(snapshot.today.format(DAY_AND_MONTH), short = snapshot.today.format(MONTH_AND_DAY))
                    else -> null
                }
            }
            val area = room.sheet
            val side = minOf(area.width, area.height)
            val free = area.width - side - GAP
            if (room.plate == null && dates.isNotEmpty() && free >= BESIDE_FROM) {
                val right = design.align == Align.END
                val dial = area.part(if (right) free + GAP else 0f, (area.height - side) / 2, side, side)
                val text = area.part(if (right) 0f else side + GAP, 0f, free, area.height)
                area.stack(dial.analog(), text.lines(dates))
            } else {
                val dial = area.part((area.width - side) / 2, (area.height - side) / 2, side, side)
                // Between the marks at 12 and 6 o'clock and the centre, where the hour hand hardly reaches.
                val lines = dates.zip(listOf(0.12f, 0.88f - LINE_SHARE)).mapNotNull { (date, top) ->
                    val line = dial.part(side * 0.22f, side * top, side * 0.56f, side * LINE_SHARE)
                    val size = line.lineSize(1, within = line.height - 2 * line.pixel)
                    // Longer texts would run into the marks beside them.
                    val text = date.takeIf { line.widthOf(it.text, size) <= side * 0.44f } ?: Words(date.short)
                    if (line.fit(size, listOf(text.text)) < TINIEST) null else line.lines(listOf(text))
                }
                area.stack(dial.analog(), *lines.toTypedArray())
            }
        }
    }

    private companion object {
        const val BESIDE_FROM = 80f
        const val LINE_SHARE = 0.17f
    }
}

/** Two to four cities, each with a clock that runs by itself. */
class WorldWidget : TehraWidget(WidgetKind.WORLD) {
    override val previewTime: LocalTime = LocalTime.of(16, 50)

    private class Clock(val city: City, val day: String, val spokenDay: String)

    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val context = LocalContext.current.inEnglish()
        val clocks = design.cities.mapNotNull { city -> city.zone?.let { clock(context, snapshot, city, it) } }
        // No description for the whole widget, so that TalkBack reads the clocks.
        Frame(renderer, snapshot, design, snapshot.clockLight, description = null, Sheet.LIST) { room ->
            val area = room.sheet
            val days = Element.DAY in design.shown()
            if (area.width / clocks.size >= COLUMN_FROM) area.columns(clocks, days) else area.rows(clocks, days)
        }
    }

    private fun clock(context: Context, snapshot: WidgetSnapshot, city: City, zone: ZoneId): Clock {
        val there = snapshot.now.atZone(zone)
        val minutes = (there.offset.totalSeconds - snapshot.phoneZone.rules.getOffset(snapshot.now).totalSeconds) / 60
        val hours = abs(minutes) / 60
        val rest = abs(minutes) % 60
        val difference = (if (minutes < 0) "−" else "+") + hours + if (rest == 0) "" else ":%02d".format(Locale.ENGLISH, rest)
        val spoken = listOfNotNull(
            hours.takeIf { it > 0 }?.let { context.getString(R.string.widget_hours, it) },
            rest.takeIf { it > 0 }?.let { context.getString(R.string.minutes, it) },
        ).joinToString(" ")
        val day = there.format(SHORT_WEEKDAY)
        val longDay = there.format(WEEKDAY)
        return if (minutes == 0) Clock(city, day, longDay)
        else Clock(city, "$day $difference", "$longDay, " + context.getString(if (minutes < 0) R.string.widget_behind else R.string.widget_ahead, spoken))
    }

    private fun TextArea.columns(clocks: List<Clock>, days: Boolean): RemoteViews {
        val room = width / clocks.size - 6 - edges
        val withDays = days && height >= THREE_LINES_FROM
        val lines = if (withDays) 2 else 1
        val size = fit(lineSize(lines, within = height * if (withDays) 0.58f else 0.4f), clocks.map { it.day }.filter { withDays }, room)
        val big = fitClock((height - (lines + 2) * pixel - lines * size * TextArea.LINE_HEIGHT) / TextArea.CLOCK_HEIGHT, room)
        val names = names(clocks, size, room)
        return text(listOf(cells(clocks.map { clock ->
            listOf(
                line(clock.city.name, names, bold = true),
                clock(big, clock.city.zoneId),
                if (withDays) line(clock.day, size, spoken = clock.spokenDay) else null,
            )
        })))
    }

    private fun TextArea.rows(clocks: List<Clock>, days: Boolean): RemoteViews {
        val tall = height / clocks.size - 2 * pixel
        if (width < NARROW && tall >= STACKED_FROM) return stacked(clocks, days, tall)
        val room = width / 2 - 3 - edges
        val withDays = days && tall >= 2 * SMALLEST * TextArea.LINE_HEIGHT && fit(SMALLEST, clocks.map { it.day }, room) >= TINIEST
        val lines = if (withDays) 2 else 1
        val size = fit(minOf(lineSize(lines, within = tall), tall / lines / TextArea.LINE_HEIGHT), clocks.map { it.day }.filter { withDays }, room)
        val big = fitClock(tall / TextArea.CLOCK_HEIGHT, room)
        val names = names(clocks, size, room)
        return table(clocks.map { clock ->
            listOf(
                column(listOf(line(clock.city.name, names, bold = true), if (withDays) line(clock.day, size, spoken = clock.spokenDay) else null)),
                clock(big, clock.city.zoneId),
            )
        })
    }

    /** Everything below each other, for narrow and tall widgets. */
    private fun TextArea.stacked(clocks: List<Clock>, days: Boolean, tall: Float): RemoteViews {
        val lines = if (days) 2 else 1
        val size = fit(lineSize(lines, within = tall * 0.5f), clocks.map { it.day }.filter { days })
        val big = fitClock((tall - (lines + 1) * pixel - lines * size * TextArea.LINE_HEIGHT) * 0.9f / TextArea.CLOCK_HEIGHT)
        val names = names(clocks, size, width)
        return text(clocks.flatMap { clock ->
            listOf(
                line(clock.city.name, names, bold = true),
                clock(big, clock.city.zoneId),
                if (days) line(clock.day, size, spoken = clock.spokenDay) else null,
            )
        })
    }

    /** Long names get a little smaller before they are shortened. */
    private fun TextArea.names(clocks: List<Clock>, size: Float, room: Float) =
        maxOf(fit(size, clocks.map { it.city.name }, room), minOf(size, SMALLEST))

    private companion object {
        const val COLUMN_FROM = 66f
        const val THREE_LINES_FROM = 46f
        const val NARROW = 120f
        const val STACKED_FROM = 56f
    }
}

/** The date in one calendar or both. */
class DateWidget : TehraWidget(WidgetKind.DATE) {
    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val shown = design.shown()
        val description = shown.joinToString(". ") { text(it, snapshot.today, long = true) }
        Frame(renderer, snapshot, design, snapshot.clockLight, description) { room ->
            val hero = text(shown.first(), snapshot.today, long = false)
            room.area.around(emptyList(), Hero.text(hero), shown.drop(1).map { Words(text(it, snapshot.today, long = true), short = text(it, snapshot.today, long = false)) })
        }
    }

    private fun text(element: Element, date: LocalDate, long: Boolean) = when (element) {
        Element.JALALI -> JalaliDate.of(date).toString()
        Element.GREGORIAN -> date.format(if (long) LONG_GREGORIAN else SHORT_GREGORIAN)
        else -> date.format(WEEKDAY)
    }
}

/** The art itself. The time, the temperature and the dates are there for who wants them. */
class SceneWidget : TehraWidget(WidgetKind.SCENE) {
    override val previewTime: LocalTime = LocalTime.of(16, 50)

    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val context = LocalContext.current.inEnglish()
        val weather = WeatherText.of(context, snapshot)
        val shown = design.shown().filter { it != Element.TEMPERATURE || weather.temperature != null }
        val scene = (design.background as? Background.Scene)?.let { snapshot.scene(it, snapshot.weatherLight).first }
        val description = if (shown.isEmpty() && scene != null) context.getString(R.string.widget_scene_of, context.getString(scene.label)) else null
        Frame(renderer, snapshot, design, snapshot.weatherLight, description) { room ->
            val words = shown.associateWith {
                when (it) {
                    Element.TEMPERATURE -> Words(weather.temperature.orEmpty(), bold = true)
                    Element.JALALI -> Words(JalaliDate.of(snapshot.today).toString())
                    else -> Words(snapshot.today.format(DAY_AND_MONTH))
                }
            }
            // The time is the largest, or else what comes first.
            val large = if (Element.TIME in shown) Element.TIME else shown.firstOrNull() ?: return@Frame room.area.text(emptyList())
            val at = shown.indexOf(large)
            // A temperature always says how old it is.
            val age = if (Element.TEMPERATURE in shown) listOf(Words(weather.age, short = weather.shortAge, isRequired = true)) else emptyList()
            room.area.around(
                above = shown.take(at).map(words::getValue),
                hero = if (large == Element.TIME) Hero.CLOCK else Hero.text(words.getValue(large).text),
                below = shown.drop(at + 1).map(words::getValue) + age,
            )
        }
    }
}
