package app.tehrawidg.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.glance.LocalContext
import app.tehrawidg.R
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.domain.isSunUp
import app.tehrawidg.inEnglish
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.Sheet
import app.tehrawidg.render.Symbol
import app.tehrawidg.ui.places.label
import app.tehrawidg.ui.places.temperature
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The city, the temperature now and the age of the data, above the hours or days. */
private fun TextArea.now(text: WeatherText, design: WidgetDesign): RemoteViews {
    val shown = design.shown()
    val words = shown.mapNotNull {
        when (it) {
            Element.PLACE -> Words(text.place, bold = true, isName = true)
            Element.AGE -> Words(text.age, short = text.shortAge, isRequired = true)
            else -> null
        }
    }
    return heading(text.temperature.takeIf { Element.TEMPERATURE in shown }, words)
}

/** The parts of the forecast and what TalkBack says about them. */
private class Part(val cell: Cell, val description: String)

/** The next hours. */
class HourlyWidget : TehraWidget(WidgetKind.HOURLY) {
    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val context = LocalContext.current.inEnglish()
        val text = WeatherText.of(context, snapshot)
        val hours = if (text.temperature == null) emptyList() else parts(context, snapshot, design, renderer)
        if (hours.size < FEWEST) return Message(renderer, snapshot, design, text, context)
        val description = (listOf(text.description) + hours.take(MOST).map { it.description }).joinToString(". ")
        Frame(renderer, snapshot, design, snapshot.weatherLight, description, Sheet.LIST) { room ->
            val (top, rows) = room.halves(room.area.headingHeight())
            val fits = (rows.width / CELL_WIDTH / rows.grow).toInt().coerceIn(FEWEST, MOST)
            val lines = if (rows.height >= TWO_ROWS_FROM * rows.grow && fits * 2 <= hours.size) 2 else 1
            // A small widget skips hours, so that it still looks at least six hours ahead.
            val step = if (fits * lines < MOST / 2) 2 else 1
            val picked = hours.filterIndexed { i, _ -> i % step == 0 }.take(minOf(fits * lines, MOST)).map { it.cell }
            val list = if (lines == 1) rows.columns(picked) else {
                val half = rows.height / 2
                val (upper, lower) = rows.split(half)
                val (first, second) = picked.chunked((picked.size + 1) / 2)
                rows.stack(upper.columns(first), lower.columns(second))
            }
            rows.stack(top.now(text, design), list)
        }
    }

    private fun parts(context: Context, snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer): List<Part> {
        val forecast = snapshot.forecast ?: return emptyList()
        val zone = forecast.zone(snapshot)
        val format = if (snapshot.is24Hour) HOUR_24 else HOUR_12
        val hours = forecast.hours.filter { it.time > snapshot.now }.take(2 * MOST)
        val rain = Element.RAIN in design.shown() && hours.any { (it.precipitationChance ?: 0) >= RAIN_FROM }
        return hours.map { hour ->
            val degrees = temperature(hour.temperature, snapshot.temperatureUnit)
            val time = hour.time.atZone(zone).format(format)
            val chance = hour.precipitationChance?.takeIf { it >= RAIN_FROM }?.let { context.getString(R.string.percent, it) }
            Part(
                Cell(time, picture(renderer, hour.condition?.let { Symbol.of(it, snapshot.weatherLight.isSunUp(hour.time)) }), degrees, extra = if (rain) chance.orEmpty() else null),
                description = listOfNotNull(time, degrees, hour.condition?.let { context.getString(it.label) }, chance?.let { context.getString(R.string.widget_rain, it) }).joinToString(", "),
            )
        }
    }

    private companion object {
        const val FEWEST = 3
        const val MOST = 12
        const val CELL_WIDTH = 46f
        const val TWO_ROWS_FROM = 130f
        val HOUR_24: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH)
        val HOUR_12: DateTimeFormatter = DateTimeFormatter.ofPattern("h a", Locale.ENGLISH)
    }
}

/** Today and the days after it. */
class DailyWidget : TehraWidget(WidgetKind.DAILY) {
    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val context = LocalContext.current.inEnglish()
        val text = WeatherText.of(context, snapshot)
        val days = if (text.temperature == null) emptyList() else parts(context, snapshot, design, renderer)
        if (days.size < FEWEST) return Message(renderer, snapshot, design, text, context)
        val description = (listOf(text.description) + days.map { it.description }).joinToString(". ")
        Frame(renderer, snapshot, design, snapshot.weatherLight, description, Sheet.LIST) { room ->
            val (top, rows) = room.halves(room.area.headingHeight())
            val across = (rows.width / CELL_WIDTH / rows.grow).toInt()
            val down = (rows.height / ROW_HEIGHT / rows.grow).toInt()
            val list = if (across < FULL && down > across || down >= FULL) rows.days(days.take(down.coerceIn(FEWEST, days.size)))
            else rows.columns(days.take(across.coerceIn(FEWEST, days.size)).map { it.cell })
            rows.stack(top.now(text, design), list)
        }
    }

    /** One day per row, for narrow and tall widgets. */
    private fun TextArea.days(days: List<Part>): RemoteViews {
        val cells = days.map { it.cell }
        val tall = height / cells.size - pixel
        val most = minOf(LINE * factor * (tall / ROW_HEIGHT).coerceIn(1f, maxOf(1.4f, grow)), tall / TextArea.LINE_HEIGHT)

        class Plan(val rain: Boolean, val picture: Boolean, val low: Boolean) {
            private val columns = 2 + listOf(rain, picture, low).count { it }
            val size = fit(most, cells.flatMap { listOfNotNull(it.label, it.value, it.second.takeIf { low }, it.extra.takeIf { rain }) }, width / columns - 2 - edges)
            fun draw(cell: Cell) = listOfNotNull(
                line(cell.label, size),
                if (picture) cell.picture(this@days, minOf(tall, size * 1.8f)) else null,
                if (rain) line(cell.extra.orEmpty(), size) else null,
                line(cell.value, size, bold = true),
                if (low) line(cell.second.orEmpty(), size) else null,
            )
        }
        val rain = width >= RAIN_COLUMN_FROM && cells.any { it.extra != null }
        val plans = listOf(Plan(rain, picture = true, low = true), Plan(rain = false, picture = true, low = true), Plan(rain = false, picture = true, low = false), Plan(rain = false, picture = false, low = false))
        val plan = plans.firstOrNull { it.size >= minOf(most, SMALLEST) } ?: plans.last()
        return table(cells.map(plan::draw))
    }

    private fun parts(context: Context, snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer): List<Part> {
        val forecast = snapshot.forecast ?: return emptyList()
        val today = snapshot.now.atZone(forecast.zone(snapshot)).toLocalDate()
        val days = forecast.days.filter { it.date >= today }.take(MOST)
        val rain = Element.RAIN in design.shown() && days.any { (it.precipitationChance ?: 0) >= RAIN_FROM }
        return days.map { day ->
            val high = temperature(day.high, snapshot.temperatureUnit)
            val low = temperature(day.low, snapshot.temperatureUnit)
            val chance = day.precipitationChance?.takeIf { it >= RAIN_FROM }?.let { context.getString(R.string.percent, it) }
            Part(
                Cell(day.date.format(SHORT_DAY), picture(renderer, day.condition?.let { Symbol.of(it, isDay = true) }), high, second = low, extra = if (rain) chance.orEmpty() else null),
                description = listOfNotNull(
                    if (day.date == today) context.getString(R.string.widget_today) else day.date.format(LONG_DAY),
                    day.condition?.let { context.getString(it.label) },
                    context.getString(R.string.high_low, high, low),
                    chance?.let { context.getString(R.string.widget_rain, it) },
                ).joinToString(", "),
            )
        }
    }

    private companion object {
        const val FEWEST = 2
        const val FULL = 5
        const val MOST = 7
        const val LINE = 12f
        const val CELL_WIDTH = 40f
        const val ROW_HEIGHT = 16f
        const val RAIN_COLUMN_FROM = 200f
        val SHORT_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
        val LONG_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)
    }
}

/** Smaller chances are left out, because they are nearly always dry. */
private const val RAIN_FROM = 10

/** Nothing at all when the service sent no condition. */
private fun picture(renderer: BackdropRenderer, symbol: Symbol?): (TextArea, Float) -> RemoteViews = { area, size ->
    if (symbol == null) area.row() else area.symbol(renderer.symbols, symbol, size)
}

private fun Forecast.zone(snapshot: WidgetSnapshot): ZoneId = runCatching { ZoneId.of(zoneId) }.getOrDefault(snapshot.phoneZone)

/** No city, nothing downloaded yet, or a forecast that has run out. */
@Composable
private fun Message(renderer: BackdropRenderer, snapshot: WidgetSnapshot, design: WidgetDesign, text: WeatherText, context: Context) {
    val body = if (text.temperature == null) text.condition else context.getString(R.string.widget_too_old)
    Frame(renderer, snapshot, design, snapshot.weatherLight, "${text.place}. $body") { it.area.message(text.place, body) }
}
