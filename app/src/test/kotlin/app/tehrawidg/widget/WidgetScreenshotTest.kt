package app.tehrawidg.widget

import android.view.View.MeasureSpec
import android.widget.TextClock
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.tehrawidg.Isfahan
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.design.Align
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.Corners
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.Face
import app.tehrawidg.domain.design.Slot
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.TextColor
import app.tehrawidg.domain.design.TextSize
import app.tehrawidg.domain.design.UnitChoice
import app.tehrawidg.domain.design.Vertical
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.previews
import java.time.Duration
import java.util.Locale
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class WidgetScreenshotTest : WidgetTest() {
    @Test
    fun `weather at every size and time of day`() = runTest {
        for ((time, part) in listOf("07:11" to "dawn", "12:00" to "day", "16:50" to "sunset", "21:07" to "night")) {
            view(WeatherWidget(), at(time).fresh(), medium).capture("weather_medium_$part")
        }
        view(WeatherWidget(), at("12:00").fresh(), small).capture("weather_small_day")
        view(WeatherWidget(), at("16:50").fresh(), large).capture("weather_large_sunset")
    }

    @Test
    fun `clock at every size and time of day`() = runTest {
        for ((time, part) in listOf("07:11" to "dawn", "12:00" to "day", "16:50" to "sunset", "21:07" to "night")) {
            view(ClockWidget(), at(time), medium).withClock(at(time).now).capture("clock_medium_$part")
        }
        view(ClockWidget(), at("16:50"), small).withClock(at("16:50").now).capture("clock_small_sunset")
        view(ClockWidget(), at("21:07"), large).withClock(at("21:07").now).capture("clock_large_night")
    }

    /** Large text, a changed order, right alignment and all the extras at once. */
    @Test
    fun `a design with everything changed`() = runTest {
        val extras = { kind: WidgetKind ->
            WidgetDesign(
                kind, Background.Solid(Swatch.MARBLE_LIT.color), TextColor.Custom(Swatch.TAXI.color), textSize = TextSize.LARGE, bold = true,
                align = Align.END, vertical = Vertical.BOTTOM, padding = 20, corners = Corners.R24, border = Border.THICK, borderColor = Swatch.ANAR.color, shadow = true,
            )
        }
        val weather = extras(WidgetKind.WEATHER)
        view(WeatherWidget(), at("12:00").fresh(), medium, design = weather.copy(layout = weather.layout.drop(1) + weather.layout.take(1))).capture("custom_weather")
        val clock = extras(WidgetKind.CLOCK)
        view(ClockWidget(), at("12:00"), medium, design = clock.copy(layout = clock.layout.drop(1) + clock.layout.take(1), face = Face.PIXEL)).withClock(at("12:00").now).capture("custom_clock")
    }

    @Test
    fun `two widgets with different designs share nothing`() = runTest {
        val snapshot = at("12:00").fresh().copy(places = listOf(Place.Tehran, Isfahan))
        val first = view(WeatherWidget(), snapshot, medium, design = WidgetDesign(WidgetKind.WEATHER, unit = UnitChoice.FAHRENHEIT))
        val second = view(WeatherWidget(), snapshot, medium, design = WidgetDesign(WidgetKind.WEATHER, placeId = Isfahan.id))
        assertTrue(first.words().toString(), "Tehran" in first.words() && "48°" in first.words())
        assertEquals(listOf("Isfahan", "Tap to load weather"), second.words())
    }

    @Test
    fun `lines keep the order of the design and hidden ones are gone`() = runTest {
        val order = listOf(Element.AGE, Element.CONDITION, Element.TEMPERATURE, Element.RANGE)
        val design = WidgetDesign(WidgetKind.WEATHER, Background.Solid(Swatch.SNOW.color), layout = order.map { Slot(it) } + Slot(Element.PLACE, visible = false))
        val words = view(WeatherWidget(), at("12:00").fresh(), large, design = design).words()
        assertEquals(listOf("Updated 11:48 AM", "Clear, feels 7°", "9°", "H 10° L 1°"), words)
    }

    @Test
    fun `weather says so when there is nothing to show`() = runTest {
        val now = at("12:00")
        view(WeatherWidget(), now.copy(weather = emptyMap()), medium).capture("weather_no_data")
        view(WeatherWidget(), now.copy(places = emptyList()), medium).capture("weather_no_place")
        // A forecast that ended two days ago.
        val nineDaysAgo = now.fresh(Duration.ofDays(9)).let { it.copy(weather = it.weather.mapValues { (_, weather) -> weather.copy(forecast = weather.forecast!!.copy(hours = emptyList(), days = emptyList())) }) }
        val old = view(WeatherWidget(), nineDaysAgo, medium)
        assertTrue(old.words().toString(), "Tap to update weather" in old.words())
    }

    /** Launchers don't tell how large they show a preview. The text has to stay on its plate anyway. */
    @Test
    fun `a preview in a larger space keeps its text in place`() = runTest {
        val previews = previews().renderer
        for (kind in listOf(WidgetKind.HOURLY, WidgetKind.ANALOG)) {
            val drawnFor = if (kind == WidgetKind.ANALOG) TehraWidget.SQUARE else TehraWidget.WIDE
            val views = WidgetDesign(kind).draw(base, at("12:00").fresh(), drawnFor, previews, isPreview = true)
            place(views, DpSize(drawnFor.width + 40.dp, drawnFor.height + 30.dp)).capture("${kind.name.lowercase()}_preview")
        }
    }

    /** Before Android 12 the phone doesn't round widgets, so the picture has its own corners, cut in whole pixels. */
    @Test
    @Config(sdk = [26])
    fun `Android 8 draws both widgets with their own corners`() = runTest {
        view(WeatherWidget(), at("12:00").fresh(), medium).capture("weather_medium_android8")
        view(ClockWidget(), at("16:50"), small).withClock(at("16:50").now).capture("clock_small_android8")
    }

    @Test
    fun `a Persian or Arabic phone does not mirror the widget`() = runTest {
        for (widget in listOf(WeatherWidget(), ClockWidget())) for ((name, size) in sizes) {
            suspend fun lines(launcher: Locale) = inLocale(launcher) {
                view(widget, at("12:00").fresh(), size, rightToLeft = launcher != Locale.ENGLISH).texts()
                    // The launcher runs the clock and picks its digits.
                    .map { text -> listOf(if (text is TextClock) "clock" else text.text.toString(), text.left(), text.layout.getParagraphDirection(0)) }
                    .toList()
            }
            assertEquals("${widget::class.simpleName} $name", lines(Locale.ENGLISH), lines(Locale.forLanguageTag("fa-IR")))
        }
    }

    /** Persian and Arabic digits come from another font, with taller lines. They must not push the next line away. */
    @Test
    fun `clocks with Persian or Arabic digits are no taller`() = runTest {
        for (kind in listOf(WidgetKind.WORLD, WidgetKind.CLOCK)) for ((name, size) in sizes) for (digits in listOf("۰۰:۵۰", "٢٣:٥٦")) {
            val view = view(widget(kind), at("12:00").fresh(), size)
            for (clock in view.texts().filterIsInstance<TextClock>()) clock.text = digits
            view.measure(MeasureSpec.makeMeasureSpec(view.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(view.height, MeasureSpec.EXACTLY))
            view.layout(0, 0, view.width, view.height)
            for (clock in view.texts().filterIsInstance<TextClock>()) {
                assertTrue("$kind $name $digits: ${clock.layout.height} for ${clock.textSize}", clock.layout.height <= clock.textSize * TextArea.CLOCK_HEIGHT + 1)
            }
            view.checkRoom("$kind $name $digits")
            if (kind == WidgetKind.WORLD && name == "medium" && digits.startsWith("۰")) view.capture("world_persian_digits")
        }
    }

    /** Where the first letter is on the screen. */
    private fun TextView.left(): Int {
        val place = IntArray(2).also(::getLocationInWindow)
        return place[0] + totalPaddingLeft + layout.getLineLeft(0).toInt()
    }

    /** Glance's own layouts take their direction from the launcher's language. */
    private suspend fun <T> inLocale(locale: Locale, block: suspend () -> T): T {
        val before = Locale.getDefault()
        Locale.setDefault(locale)
        return try { block() } finally { Locale.setDefault(before) }
    }

    @Test
    fun `TalkBack gets whole sentences`() = runTest {
        val described = view(WeatherWidget(), at("12:00").fresh(), medium).all().mapNotNull { it.contentDescription?.toString() }.toList()
        assertEquals(listOf("Tehran. 9°. Clear, feels 7°. High 10°, low 1°. Updated 11:48 AM"), described)
    }


}
