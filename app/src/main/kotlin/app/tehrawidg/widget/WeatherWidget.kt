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
import app.tehrawidg.render.SceneRenderer
import app.tehrawidg.ui.places.label
import app.tehrawidg.ui.places.temperature
import app.tehrawidg.ui.places.time
import java.time.format.DateTimeFormatter
import java.util.Locale

class WeatherWidget : SceneWidget() {
    @Composable
    override fun Content(snapshot: WidgetSnapshot, renderer: SceneRenderer) {
        val text = WeatherText.of(LocalContext.current.inEnglish(), snapshot)
        Scene(renderer, snapshot, snapshot.weatherLight, text.description) { area ->
            when {
                text.temperature == null -> message(area, text)
                area.height >= TextArea.COMFORTABLE -> full(area, text, text.temperature)
                else -> compact(area, text, text.temperature)
            }
        }
    }

    /** Temperature with place and range beside it, then the condition and the age of the data. */
    private fun full(area: TextArea, text: WeatherText, temperature: String): RemoteViews {
        val top = area.headline
        val big = if (top == null) area.height * 0.4f else top.height.value / TextArea.LINE_HEIGHT
        val room = top?.width?.value ?: area.width
        val beside = room - area.widthOf(temperature, big) - GAP
        val line = area.fit(
            size = area.fit(
                size = area.lineSize(lines = 2, within = area.height - big * TextArea.LINE_HEIGHT),
                texts = listOf(text.condition, text.age),
            ),
            texts = listOfNotNull(text.range),
            within = beside,
        )
        val names = area.column(area.line(text.place, line, bold = true), text.range?.let { area.line(it, line) }, left = GAP)
        return area.text(area.row(area.line(temperature, big), names), area.line(text.condition, line), area.line(text.age, line), room = room)
    }

    /** Small widgets keep the temperature, the condition and the age. */
    private fun compact(area: TextArea, text: WeatherText, temperature: String): RemoteViews {
        val big = minOf(area.height / TextArea.LINE_HEIGHT, 34f)
        val beside = area.width - area.widthOf(temperature, big) - GAP
        val line = area.fit(area.lineSize(lines = 2), listOf(text.shortCondition, text.shortAge), within = beside)
        val words = area.column(area.line(text.shortCondition, line, bold = true), area.line(text.shortAge, line), left = GAP)
        return area.text(area.row(area.line(temperature, big), words))
    }

    private fun message(area: TextArea, text: WeatherText): RemoteViews {
        val line = area.fit(area.lineSize(lines = 2), listOf(text.condition))
        return area.text(area.line(text.place, line, bold = true), area.line(text.condition, line))
    }

    private companion object {
        const val GAP = 8f
    }
}

/** The words on the weather widget. [temperature] is null when there is nothing to show yet or any more. */
data class WeatherText(
    val temperature: String?,
    val place: String,
    val condition: String,
    val shortCondition: String,
    val range: String?,
    val age: String,
    val shortAge: String,
    val description: String,
) {
    companion object {
        private val DAY = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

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
            val fetched = forecast.fetchedAt.atZone(snapshot.phoneZone)
            val clock = time(fetched.toLocalTime(), snapshot.is24Hour)
            val updated = if (fetched.toLocalDate() == snapshot.today) clock else "${fetched.format(DAY)} $clock"
            val age = context.getString(if (reading.isForecast) R.string.widget_forecast_from else R.string.widget_updated, updated)
            val conditionLine = listOfNotNull(condition, feels).joinToString(", ").replaceFirstChar { it.uppercase() }
            return WeatherText(
                temperature = degrees(reading.temperature),
                place = place,
                condition = conditionLine,
                shortCondition = condition ?: place,
                range = day?.let { context.getString(R.string.widget_range, degrees(it.high), degrees(it.low)) },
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
            range = null, age = "", shortAge = "", description = "$title. $body",
        )
    }
}
