package app.tehrawidg.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.glance.LocalContext
import app.tehrawidg.R
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Reading
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.inEnglish
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.domain.isSunUp
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.Symbol
import app.tehrawidg.ui.places.label
import app.tehrawidg.ui.places.temperature
import app.tehrawidg.ui.places.windSpeed
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class WeatherWidget : TehraWidget(WidgetKind.WEATHER) {
    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val text = WeatherText.of(LocalContext.current.inEnglish(), snapshot)
        val description = if (design.shows(Element.WIND) && text.wind != null) "${text.description}. ${text.wind}" else text.description
        Frame(renderer, snapshot, design, snapshot.weatherLight, description) { room ->
            val area = room.area
            when {
                text.temperature == null -> area.message(text.place, text.condition)
                area.height >= TextArea.COMFORTABLE -> full(area, text, design, symbol(snapshot, design, renderer))
                else -> compact(area, text, design)
            }
        }
    }

    /** Drawn at the size it is given. Null when the user didn't ask for it, or the service sent no condition. */
    private fun symbol(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer): ((TextArea, Float) -> RemoteViews)? {
        if (!design.shows(Element.ICON)) return null
        val condition = snapshot.forecast?.at(snapshot.now)?.condition ?: return null
        val symbol = Symbol.of(condition, snapshot.weatherLight.isSunUp(snapshot.now))
        return { area, size -> area.symbol(renderer.symbols, symbol, size) }
    }

    private class Line(val text: String, val bold: Boolean)

    private fun lines(text: WeatherText, elements: List<Element>, short: Boolean = false): List<Line> = elements.mapNotNull {
        when (it) {
            Element.PLACE -> Line(text.place, bold = true)
            Element.RANGE -> text.range?.let { range -> Line(range, bold = false) }
            Element.CONDITION -> Line(if (short) text.shortCondition else text.condition, bold = short)
            Element.WIND -> text.wind?.let { wind -> Line(wind, bold = false) }
            Element.AGE -> Line(if (short) text.shortAge else text.age, bold = false)
            else -> null
        }
    }.filter { it.text.isNotEmpty() }

    /** The temperature with up to two lines beside it, and the other lines above and below in the user's order. */
    private fun full(area: TextArea, text: WeatherText, design: WidgetDesign, symbol: ((TextArea, Float) -> RemoteViews)?): RemoteViews {
        val shown = design.layout.filter { it.visible }.map { it.element }
        val at = shown.indexOf(Element.TEMPERATURE)
        if (at < 0) return plain(area, lines(text, shown), symbol)
        // Beside the temperature is best, unless that makes the lines too small.
        fun best(short: Boolean): Arrangement {
            val above = lines(text, shown.take(at), short)
            val after = lines(text, shown.drop(at + 1), short)
            return (minOf(2, after.size) downTo 0).map { beside -> Arrangement(area, text.temperature!!, above, after.take(beside), after.drop(beside), symbol) }
                .maxWith(compareBy({ !it.isCut && it.line >= SMALLEST }, { (it.line * 2).roundToInt() }, { it.beside.size }))
        }
        val long = best(short = false)
        return (if (long.line >= SMALLEST) long else best(short = true)).build(area)
    }

    private class Arrangement(
        area: TextArea,
        val temperature: String,
        val above: List<Line>,
        val beside: List<Line>,
        val below: List<Line>,
        val symbol: ((TextArea, Float) -> RemoteViews)?,
    ) {
        private val top = area.headline.takeIf { above.isEmpty() }
        val room = top?.width?.value ?: area.width
        val big: Float
        val line: Float

        /** A name beside the temperature is shortened. */
        val isCut: Boolean

        init {
            val rows = above.size + below.size
            val wanted = area.lineSize(lines = 2)
            val share = area.height * SHARES[rows.coerceAtMost(SHARES.lastIndex)]
            val lines = rows * wanted * TextArea.LINE_HEIGHT
            val tall = if (top != null) top.height.value / TextArea.LINE_HEIGHT * minOf(1f, area.factor)
            else ((area.height - lines) / TextArea.LINE_HEIGHT).coerceIn(share * 0.85f, share * area.factor)
            // Leaves at least a third of the width to the lines beside it.
            val within = if (beside.isEmpty()) room else room * 2 / 3 - GAP
            big = minOf(tall, within / (area.widthOf(temperature, 1f) + if (symbol == null) 0f else SYMBOL))
            // Every line is rounded up to whole pixels.
            val left = area.height - big * TextArea.LINE_HEIGHT - (rows + 1) * area.pixel
            val fitted = area.fit(
                size = if (rows == 0) wanted else minOf(wanted, left / rows / TextArea.LINE_HEIGHT),
                texts = (above + below).map { it.text },
            )
            // A long city name may be shortened. Numbers may not.
            val rest = room - area.widthOf(temperature, big) - (if (symbol == null) 0f else big * SYMBOL) - GAP - area.edges
            line = area.fit(
                size = if (beside.isEmpty()) fitted else minOf(fitted, big / beside.size),
                texts = beside.filterNot { it.bold }.map { it.text },
                within = rest,
            )
            isCut = beside.any { area.widthOf(it.text, line) > rest }
        }

        fun build(area: TextArea): RemoteViews {
            fun List<Line>.draw() = map { area.line(it.text, line, it.bold) }
            val number = area.line(temperature, big)
            val picture = symbol?.invoke(area, big * SYMBOL)
            val hero = if (beside.isEmpty() && picture == null) number
            else area.row(picture, number, if (beside.isEmpty()) null else area.column(beside.draw(), left = GAP))
            return area.text(above.draw() + hero + below.draw(), room)
        }
    }

    /** Small widgets keep the temperature, one more line and the age. */
    private fun compact(area: TextArea, text: WeatherText, design: WidgetDesign): RemoteViews {
        val shown = design.layout.filter { it.visible }.map { it.element }
        val extra = listOf(Element.CONDITION, Element.PLACE, Element.RANGE).firstOrNull { it in shown }
        val lines = lines(text, shown.filter { it == Element.AGE || it == extra }, short = true)
        if (Element.TEMPERATURE !in shown) return plain(area, lines)
        // The temperature gives way where the lines beside it would become too small to read.
        val (big, line) = COMPACT_SHARES.map { share ->
            val big = area.fit(minOf(area.height / TextArea.LINE_HEIGHT, 34f), listOf(text.temperature!!), within = area.width * share)
            val beside = area.width - area.widthOf(text.temperature, big) - GAP
            big to area.fit(area.lineSize(lines = 2), lines.map { it.text }, within = beside)
        }.let { sizes -> sizes.firstOrNull { it.second >= SMALLEST } ?: sizes.last() }
        return area.text(listOf(area.row(area.line(text.temperature!!, big), area.column(lines.map { area.line(it.text, line, it.bold) }, left = GAP))))
    }

    private fun plain(area: TextArea, lines: List<Line>, symbol: ((TextArea, Float) -> RemoteViews)? = null): RemoteViews {
        val picture = if (symbol == null) 0f else area.height * 0.4f
        val size = area.fit(area.lineSize(lines.size, within = area.height - picture), lines.map { it.text })
        return area.text(listOf(symbol?.invoke(area, picture)) + lines.map { area.line(it.text, size, it.bold) })
    }

    private companion object {
        /** Side of the weather symbol as a share of the size of the temperature. */
        const val SYMBOL = 1f
        val COMPACT_SHARES = listOf(0.5f, 0.4f, 0.3f, 0.24f)

        /** How much of the height the temperature takes, by the number of lines above and below it. */
        val SHARES = floatArrayOf(0.6f, 0.5f, 0.4f, 0.34f, 0.3f)
    }
}

/** The words on the weather widget. [temperature] is null when there is nothing to show yet or any more. */
data class WeatherText(
    val temperature: String?,
    val place: String,
    val condition: String,
    val shortCondition: String,
    val range: String?,
    /** Null once the measured value is old, because the hourly forecast has no wind. */
    val wind: String?,
    val age: String,
    val shortAge: String,
    val description: String,
) {
    companion object {
        internal val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

        fun of(context: Context, snapshot: WidgetSnapshot): WeatherText {
            val place = snapshot.place
                ?: return message(context.getString(R.string.widget_no_place), context.getString(R.string.widget_add_place))
            val forecast = snapshot.forecast ?: return message(place.name, context.getString(R.string.widget_no_weather))
            val reading = forecast.at(snapshot.now) ?: return message(place.name, context.getString(R.string.widget_too_old))
            return of(context, snapshot, place.name, forecast, reading)
        }

        private fun of(context: Context, snapshot: WidgetSnapshot, place: String, forecast: Forecast, reading: Reading): WeatherText {
            fun degrees(celsius: Double) = temperature(celsius, snapshot.temperatureUnit)
            val condition = reading.condition?.let { context.getString(it.label) }
            val feels = reading.feelsLike?.let { context.getString(R.string.widget_feels, degrees(it)) }
            val today = snapshot.now.atZone(snapshot.place?.zone ?: snapshot.phoneZone).toLocalDate()
            val day = forecast.days.firstOrNull { it.date == today }
            // A time of day stays true however late the widget is redrawn. "5 min ago" would not.
            val updated = updated(snapshot, forecast.fetchedAt)
            val age = context.getString(if (reading.isForecast) R.string.widget_forecast_from else R.string.widget_updated, updated)
            val conditionLine = listOfNotNull(condition, feels).joinToString(", ").replaceFirstChar { it.uppercase() }
            return WeatherText(
                temperature = degrees(reading.temperature),
                place = place,
                condition = conditionLine,
                shortCondition = condition ?: place,
                range = day?.let { context.getString(R.string.widget_range, degrees(it.high), degrees(it.low)) },
                wind = reading.windSpeed?.let { context.getString(R.string.wind, windSpeed(context, it, snapshot.windUnit)) },
                age = age,
                shortAge = updated,
                description = listOfNotNull(
                    place,
                    degrees(reading.temperature),
                    conditionLine.ifEmpty { null },
                    day?.let { context.getString(R.string.high_low, degrees(it.high), degrees(it.low)) },
                    age,
                ).joinToString(". "),
            )
        }

        private fun message(title: String, body: String) = WeatherText(
            temperature = null, place = title, condition = body, shortCondition = body,
            range = null, wind = null, age = "", shortAge = "", description = "$title. $body",
        )
    }
}
