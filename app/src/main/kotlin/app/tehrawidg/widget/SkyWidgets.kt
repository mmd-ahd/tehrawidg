package app.tehrawidg.widget

import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.glance.LocalContext
import app.tehrawidg.R
import app.tehrawidg.domain.AqiLevel
import app.tehrawidg.domain.MoonPhase
import app.tehrawidg.domain.Spot
import app.tehrawidg.domain.SunDay
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.domain.moonAge
import app.tehrawidg.domain.moonLight
import app.tehrawidg.domain.sunDay
import app.tehrawidg.inEnglish
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.Pixels
import app.tehrawidg.render.Sheet
import app.tehrawidg.render.outlined
import app.tehrawidg.ui.places.advice
import app.tehrawidg.ui.places.color
import app.tehrawidg.ui.places.label
import app.tehrawidg.ui.places.shortAdvice
import app.tehrawidg.ui.places.shortLabel
import app.tehrawidg.ui.places.time
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One art pixel of the pictures drawn here, in dp. */
private const val PIXEL_DP = 1.6f

private fun TextArea.scale() = px(PIXEL_DP).coerceAtLeast(1)

private fun TextArea.picture(pixels: Pixels): RemoteViews = icon(bitmap(pixels))

private fun TextArea.bitmap(pixels: Pixels): Bitmap = pixels.toTransparentBitmap(scale())

/** The US air quality index with advice in plain words. */
class AirWidget : TehraWidget(WidgetKind.AIR) {
    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val context = LocalContext.current.inEnglish()
        val place = snapshot.place
        val air = place?.let { snapshot.weather[it.id]?.air }
        val aqi = air?.aqiAt(snapshot.now)
        if (aqi == null) {
            val title = place?.name ?: context.getString(R.string.widget_no_place)
            val body = context.getString(
                when {
                    place == null -> R.string.widget_add_place
                    air == null -> R.string.widget_no_air
                    else -> R.string.widget_old_air
                },
            )
            Frame(renderer, snapshot, design, snapshot.weatherLight, "$title. $body") { it.area.message(title, body) }
            return
        }
        val level = AqiLevel.of(aqi)
        val levelName = context.getString(level.label).replaceFirstChar(Char::uppercase)
        val advice = context.getString(level.advice)
        val clock = updated(snapshot, air.fetchedAt)
        val age = context.getString(R.string.widget_estimate, clock)
        val particles = air.current.pm25?.let { fine -> air.current.pm10?.let { context.getString(R.string.widget_particles, fine.roundToInt(), it.roundToInt()) } }
        val description = listOf(place.name, context.getString(R.string.aqi_line, aqi, context.getString(level.label)), advice, age).joinToString(". ")
        val shown = design.shown()

        Frame(renderer, snapshot, design, snapshot.weatherLight, description, Sheet.LIST) { room ->
            val (top, rows) = room.halves(room.area.headingHeight())
            val beside = shown.mapNotNull {
                when (it) {
                    Element.LEVEL -> Words(levelName, bold = true, short = context.getString(level.shortLabel))
                    Element.PLACE -> Words(place.name, isName = true)
                    else -> null
                }
            }
            val below = shown.mapNotNull {
                when (it) {
                    Element.ADVICE -> Words(advice, short = context.getString(level.shortAdvice))
                    Element.AGE -> Words(age, short = clock, isRequired = true)
                    Element.PARTICLES -> particles?.let { text -> Words(text, short = context.getString(R.string.widget_particles_short, air.current.pm25.roundToInt())) }
                    else -> null
                }
            }
            val gauge = if (rows.height >= GAUGE_FROM) rows.gauge(aqi) else null
            val gaugeHeight = if (gauge == null) 0f else rows.scale() * rows.pixel * GAUGE_ROWS
            rows.stack(top.heading(aqi.toString(), beside), rows.lines(below, gauge, gaugeHeight))
        }
    }

    /** The six levels side by side with a mark at [aqi]. */
    private fun TextArea.gauge(aqi: Int): RemoteViews {
        val columns = (width / pixel / scale()).toInt()
        val steps = listOf(0, 50, 100, 150, 200, 300, 500)
        val step = AqiLevel.of(aqi).ordinal
        val within = ((aqi - steps[step]) / (steps[step + 1] - steps[step]).toFloat()).coerceIn(0f, 1f)
        val mark = ((step + within) / AqiLevel.entries.size * columns).toInt().coerceIn(2, columns - 3)
        val ink = color
        return picture(Pixels(columns, GAUGE_ROWS).also { image ->
            for (x in 0 until columns) {
                val color = AqiLevel.entries[x * AqiLevel.entries.size / columns].color.toArgb()
                for (y in 3 until GAUGE_ROWS - 2) image[x, y] = color
            }
            // An arrow that points down at the bar.
            for (y in 0..2) for (x in mark - 2 + y..mark + 2 - y) image[x, y] = ink
        })
    }

    private companion object {
        const val GAUGE_FROM = 44f

        /** Three rows for the mark, four for the bar and two of space. */
        const val GAUGE_ROWS = 9
    }
}

/** Sunrise, sunset and the moon. All of it is calculated on the phone, so it works without a connection. */
class SunWidget : TehraWidget(WidgetKind.SUN) {
    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        val context = LocalContext.current.inEnglish()
        val place = snapshot.place
        val spot = snapshot.weatherLight
        val zone = place?.zone ?: snapshot.phoneZone
        val sun = spot.sunDay(snapshot.now.atZone(zone).toLocalDate(), zone)
        val moon = Moon(moonAge(snapshot.now), isSouth = spot.latitude < 0)
        val phase = context.getString(MoonPhase.of(moon.age).label)
        val lit = context.getString(R.string.widget_moon_lit, moonLight(moon.age))
        val times = Times(context, sun, zone, snapshot.is24Hour)
        val length = daylight(context, sun)
        val shown = design.shown()
        val description = shown.mapNotNull {
            when (it) {
                Element.PLACE -> place?.name ?: context.getString(R.string.widget_no_place)
                Element.SUN -> "${context.getString(R.string.widget_sunrise)} ${times.rise}. ${context.getString(R.string.widget_sunset)} ${times.set}"
                Element.DAYLIGHT -> length
                Element.MOON -> "$phase, $lit"
                else -> null
            }
        }.joinToString(". ")

        Frame(renderer, snapshot, design, spot, description, Sheet.LIST.takeIf { Element.SUN in shown || Element.MOON in shown }) { room ->
            val words = shown.mapNotNull {
                when (it) {
                    Element.PLACE -> Words(place?.name ?: context.getString(R.string.widget_no_place), bold = true, isName = true)
                    Element.DAYLIGHT -> Words(length, short = daylight(context, sun, short = true))
                    else -> null
                }
            }
            val withSun = Element.SUN in shown
            val withMoon = Element.MOON in shown
            if (!withSun && !withMoon) return@Frame room.area.lines(words)
            val (top, rows) = if (words.isEmpty()) room.area to room.sheet else room.halves(room.area.headingHeight())
            val parts = (if (withSun) 3 else 0) + if (withMoon) 1 else 0
            val table = if (withSun && rows.width / parts < COLUMN_FROM) rows.narrow(context, times, moon.takeIf { withMoon })
            else rows.wide(context, times, sunPlace(sun, snapshot.now).takeIf { withSun }, moon.takeIf { withMoon }, phase, lit)
            rows.stack(if (words.isEmpty()) null else top.lines(words), table)
        }
    }

    private class Times(context: Context, sun: SunDay, zone: ZoneId, is24Hour: Boolean) {
        val rise = sun.sunrise?.let { time(it.atZone(zone).toLocalTime(), is24Hour) } ?: context.getString(R.string.widget_never)
        val set = sun.sunset?.let { time(it.atZone(zone).toLocalTime(), is24Hour) } ?: context.getString(R.string.widget_never)
    }

    private fun daylight(context: Context, sun: SunDay, short: Boolean = false): String {
        val length = sun.length?.takeUnless(Duration::isNegative) ?: return context.getString(R.string.widget_no_sunset)
        return context.getString(if (short) R.string.widget_daylight_short else R.string.widget_daylight, length.toHours().toInt(), (length.toMinutes() % 60).toInt())
    }

    /** How far the sun is along its way, from 0 at sunrise to 1 at sunset. Outside that it is below the horizon. */
    private fun sunPlace(sun: SunDay, now: Instant): Float {
        val length = sun.length ?: return -1f
        return Duration.between(sun.sunrise, now).toMillis() / length.toMillis().toFloat()
    }

    private fun TextArea.wide(context: Context, times: Times, sun: Float?, moon: Moon?, phase: String, lit: String): RemoteViews {
        val columns = (if (sun != null) 3 else 0) + if (moon != null) 1 else 0
        val room = width / columns - 4 - edges
        val rise = context.getString(R.string.widget_sunrise)
        val set = context.getString(R.string.widget_sunset)
        // The moon has a picture above two lines when there is room, or else only its light.
        val lines = if (height >= MOON_LINES_FROM) 2 else 1
        val size = fit(
            lineSize(2, within = minOf(height - 3 * pixel, height * 0.62f + 6)),
            listOfNotNull(rise.takeIf { sun != null }, set.takeIf { sun != null }, times.rise.takeIf { sun != null }, times.set.takeIf { sun != null }, lit.takeIf { moon != null }, phase.takeIf { moon != null && lines == 2 }),
            room,
        )
        val moonRoom = height - lines * size * TextArea.LINE_HEIGHT - 4 * pixel
        return text(listOf(cells(listOfNotNull(
            if (sun != null) listOf(line(rise, size), line(times.rise, size, bold = true)) else null,
            if (sun != null) listOf(arc(sun, room, minOf(height - 2, room * 0.6f))) else null,
            if (sun != null) listOf(line(set, size), line(times.set, size, bold = true)) else null,
            moon?.let { listOf(moon(it, moonRoom), if (lines == 2) line(phase, size, bold = true) else null, line(lit, size)) },
        ))))
    }

    private fun TextArea.narrow(context: Context, times: Times, moon: Moon?): RemoteViews {
        val labels = listOfNotNull(R.string.widget_sunrise, R.string.widget_sunset, R.string.widget_moon.takeIf { moon != null }).map(context::getString)
        val values = listOf(times.rise, times.set)
        val lit = moon?.let { context.getString(R.string.percent, moonLight(it.age)) }
        val tall = height / labels.size - 2 * pixel
        val size = fit(minOf(lineSize(1, within = tall), tall / TextArea.LINE_HEIGHT), labels + values, width / 2 - 2 - edges)
        if (size < SMALLEST) {
            // Labels and values below each other are larger when the widget is tall.
            val stacked = fit(minOf(lineSize(1), height / (2 * labels.size) / TextArea.LINE_HEIGHT - pixel), labels + values)
            if (stacked > size) return text(labels.flatMapIndexed { i, label -> listOf(line(label, stacked), line(values.getOrNull(i) ?: lit!!, stacked, bold = true)) })
        }
        return table(labels.mapIndexed { i, label ->
            listOf(line(label, size), if (i < values.size) line(values[i], size, bold = true) else row(moon(moon!!, size * 1.2f), column(listOf(line(lit!!, size, bold = true)), left = 4f)))
        })
    }

    /** The sun's way across the sky in dots, above a flat horizon. */
    private fun TextArea.arc(place: Float, wide: Float, tall: Float): RemoteViews {
        val columns = (wide / pixel / scale()).toInt().coerceAtLeast(12)
        val rows = (tall / pixel / scale()).toInt().coerceAtLeast(9)
        val ink = color
        val image = Pixels(columns, rows)
        fun spot(share: Float) = Pair(
            (columns / 2.0 - cos(share * PI) * (columns / 2.0 - 3)).roundToInt().coerceIn(2, columns - 3),
            (rows - 2 - sin(share * PI) * (rows - 5)).roundToInt().coerceIn(2, rows - 2),
        )
        for (x in 0 until columns) image[x, rows - 1] = ink
        val dots = columns / 3
        for (i in 1 until dots) spot(i / dots.toFloat()).let { (x, y) -> image[x, y] = ink }
        if (place in 0f..1f) {
            val (x, y) = spot(place)
            val edge = if (isOnLight) Swatch.CLAY.color else Swatch.LAMP.color
            for (dy in -2..2) for (dx in -2..2) {
                if (dx * dx + dy * dy > 5 || y + dy !in 0 until rows - 1) continue
                image[x + dx, y + dy] = if (dx * dx + dy * dy > 2) edge else Swatch.TAXI.color
            }
        }
        return picture(image)
    }

    private fun TextArea.moon(moon: Moon, size: Float): RemoteViews {
        val side = (size / pixel / scale()).toInt().coerceIn(7, 23).let { it - 1 + it % 2 }
        return picture(moon.draw(side - 2).outlined(if (isOnLight) Swatch.SLATE.color else Swatch.HAZE.color))
    }

    private companion object {
        const val COLUMN_FROM = 56f
        const val MOON_LINES_FROM = 52f
    }
}

/** The moon as it looks tonight. South of the equator it stands on its head, so the lit side changes. */
internal class Moon(val age: Double, private val isSouth: Boolean) {
    fun draw(side: Int) = Pixels(side, side).also { image ->
        val radius = side / 2.0
        val edge = cos(2 * PI * age)
        for (y in 0 until side) for (x in 0 until side) {
            val dx = (x + 0.5 - radius).let { if (isSouth) -it else it }
            val dy = y + 0.5 - radius
            if (dx * dx + dy * dy > radius * radius) continue
            val half = sqrt(radius * radius - dy * dy)
            val lit = if (age < 0.5) dx > edge * half else dx < -edge * half
            image[x, y] = if (lit) Swatch.LAMP.color else Swatch.DUSK.color
        }
    }
}

/** The time of a download, with the weekday if it wasn't today. */
internal fun updated(snapshot: WidgetSnapshot, fetchedAt: Instant): String {
    val fetched = fetchedAt.atZone(snapshot.phoneZone)
    val clock = time(fetched.toLocalTime(), snapshot.is24Hour)
    return if (fetched.toLocalDate() == snapshot.today) clock else "${fetched.format(WeatherText.DAY)} $clock"
}
