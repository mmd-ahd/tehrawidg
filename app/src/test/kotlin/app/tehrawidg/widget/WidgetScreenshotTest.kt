package app.tehrawidg.widget

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.tehrawidg.domain.PlaceWeather
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.render.SceneRenderer
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/** Draws the real widget: Glance makes the RemoteViews and Android inflates them, as a launcher would. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h914dp-420dpi")
class WidgetScreenshotTest {
    private val base = ApplicationProvider.getApplicationContext<Context>()
    private val small = DpSize(172.dp, 200.dp)
    private val medium = DpSize(360.dp, 200.dp)
    private val large = DpSize(360.dp, 420.dp)
    private val sizes = mapOf("small" to small, "medium" to medium, "large" to large)

    private fun at(time: String): WidgetSnapshot = previewSnapshot().let {
        it.copy(now = LocalDate.of(2026, 12, 24).atTime(LocalTime.parse(time)).atZone(it.phoneZone).toInstant())
    }

    /** The preview's weather, as if it had been downloaded [ago] before the snapshot. */
    private fun WidgetSnapshot.fresh(ago: Duration = Duration.ofMinutes(12)): WidgetSnapshot {
        val time = now - ago
        val old = forecast!!
        return copy(weather = mapOf(place!!.id to PlaceWeather(old.copy(fetchedAt = time, current = old.current.copy(time = time)), null)))
    }

    private suspend fun view(widget: SceneWidget, snapshot: WidgetSnapshot, size: DpSize, context: Context = base, rightToLeft: Boolean = false): View {
        val views = GlanceRemoteViews().compose(context, size) { widget.Content(snapshot, SceneRenderer(context)) }.remoteViews
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val parent = FrameLayout(activity)
        val pixels = { dp: Float -> (dp * context.resources.displayMetrics.density).toInt() }
        if (rightToLeft) {
            // A launcher supports right-to-left layouts, this app doesn't. The launcher's choice is the one that counts.
            for (info in listOf(activity.applicationInfo, context.applicationInfo)) info.flags = info.flags or ApplicationInfo.FLAG_SUPPORTS_RTL
            parent.layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        activity.setContentView(parent, ViewGroup.LayoutParams(pixels(size.width.value), pixels(size.height.value)))
        val view = views.apply(context, parent)
        parent.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        views.reapply(context, view) // Launchers keep the views and apply the next update to them.
        parent.measure(
            MeasureSpec.makeMeasureSpec(pixels(size.width.value), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(pixels(size.height.value), MeasureSpec.EXACTLY),
        )
        parent.layout(0, 0, parent.measuredWidth, parent.measuredHeight)
        return parent
    }

    private fun View.capture(name: String) = captureRoboImage("src/test/screenshots/widget_$name.png")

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
            view(ClockWidget(), at(time), medium).withClock(time).capture("clock_medium_$part")
        }
        view(ClockWidget(), at("16:50"), small).withClock("16:50").capture("clock_small_sunset")
        view(ClockWidget(), at("21:07"), large).withClock("21:07").capture("clock_large_night")
    }

    /** The clock runs by itself, so a picture of it needs a fixed text. */
    private fun View.withClock(time: String) = apply { texts().filterIsInstance<TextClock>().single().text = time }

    @Test
    fun `weather says so when there is nothing to show`() = runTest {
        val now = at("12:00")
        view(WeatherWidget(), now.copy(weather = emptyMap()), medium).capture("weather_no_data")
        view(WeatherWidget(), now.copy(places = emptyList()), medium).capture("weather_no_place")
        val old = view(WeatherWidget(), now.fresh(Duration.ofDays(9)), medium)
        assertTrue(old.words().toString(), "Tap to update weather" in old.words())
    }

    /** Before Android 12 the phone doesn't round widgets, so the picture has its own corners, cut in whole pixels. */
    @Test
    @Config(sdk = [26])
    fun `Android 8 draws both widgets with their own corners`() = runTest {
        view(WeatherWidget(), at("12:00").fresh(), medium).capture("weather_medium_android8")
        view(ClockWidget(), at("16:50"), small).withClock("16:50").capture("clock_small_android8")
    }

    @Test
    fun `every size keeps the age of the data, and nothing is cut off, even with large fonts`() = runTest {
        for (scale in listOf(1f, 1.3f, 2f)) {
            val context = base.createConfigurationContext(Configuration().apply { fontScale = scale })
            for ((name, size) in sizes + mapOf("tiny" to DpSize(110.dp, 110.dp), "wide" to DpSize(640.dp, 180.dp))) {
                for (widget in listOf(WeatherWidget(), ClockWidget())) {
                    val view = view(widget, at("12:00").fresh(), size, context)
                    val what = "${widget::class.simpleName} $name, font $scale: ${view.words()}"
                    if (widget is WeatherWidget) assertTrue(what, view.words().any { "11:48 AM" in it })
                    for (text in view.texts()) {
                        assertTrue("$what: '${text.text}' has no room", text.height > 0 && text.layout.height <= text.height + 1)
                        // A long city name may be shortened. Tehran must not be.
                        assertEquals("$what: '${text.text}' is shortened", 0, text.layout.getEllipsisCount(0))
                    }
                }
            }
            if (scale == 2f) view(WeatherWidget(), at("12:00").fresh(), medium, context).capture("weather_font_200")
        }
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

    private fun View.all(): Sequence<View> = sequence {
        yield(this@all)
        if (this@all is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).all())
    }

    private fun View.texts() = all().filterIsInstance<TextView>()

    private fun View.words() = texts().map { it.text.toString() }.toList()
}
