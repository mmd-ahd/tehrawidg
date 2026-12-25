package app.tehrawidg.widget

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Rect
import android.text.format.DateFormat
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextClock
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.domain.PlaceWeather
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.SceneRenderer
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.GregorianCalendar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/** How many widgets a test can look at side by side. */
private const val OPEN = 6

/** Draws the real widget: Glance makes the RemoteViews and Android inflates them, as a launcher would. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h914dp-420dpi")
abstract class WidgetTest {
    protected val base = ApplicationProvider.getApplicationContext<Context>()
    protected val tiny = DpSize(110.dp, 110.dp)
    protected val small = DpSize(172.dp, 200.dp)
    protected val medium = DpSize(360.dp, 200.dp)
    protected val large = DpSize(360.dp, 420.dp)

    /** The activities that show the last few widgets. One that stays open keeps all its pictures in memory. */
    private val open = ArrayDeque<ActivityController<ComponentActivity>>()
    private val renderers = mutableMapOf<Context, BackdropRenderer>()

    @After
    fun closeAll() = open.forEach { it.close() }

    protected val sizes = mapOf("small" to small, "medium" to medium, "large" to large)

    protected fun widget(kind: WidgetKind) = WIDGETS.values.single { it.kind == kind }

    protected fun at(time: String): WidgetSnapshot = previewSnapshot().let {
        it.copy(now = LocalDate.of(2026, 12, 24).atTime(LocalTime.parse(time)).atZone(it.phoneZone).toInstant())
    }

    /** The preview's weather, as if it had been downloaded [ago] before the snapshot. */
    protected fun WidgetSnapshot.fresh(ago: Duration = Duration.ofMinutes(12)): WidgetSnapshot {
        val time = now - ago
        val old = forecast!!
        val air = weather.getValue(place!!.id).air?.let { it.copy(fetchedAt = time, current = it.current.copy(time = time)) }
        return copy(weather = mapOf(place!!.id to PlaceWeather(old.copy(fetchedAt = time, current = old.current.copy(time = time)), air)))
    }

    protected suspend fun view(
        widget: TehraWidget,
        snapshot: WidgetSnapshot,
        size: DpSize,
        context: Context = base,
        rightToLeft: Boolean = false,
        design: WidgetDesign = WidgetDesign(widget.kind),
    ): View {
        val renderer = renderers.getOrPut(context) { BackdropRenderer(context, SceneRenderer(context), PhotoStore(context, Clock.systemUTC())) }
        val views = GlanceRemoteViews().compose(context, size) { widget.Content(snapshot, design, renderer) }.remoteViews
        return place(views, size, context, rightToLeft)
    }

    /** Puts [views] on a home screen that gives them this [size]. */
    protected fun place(views: RemoteViews, size: DpSize, context: Context = base, rightToLeft: Boolean = false): View {
        if (open.size == OPEN) open.removeFirst().close()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { open += it }.get()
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

    protected fun View.capture(name: String) = captureRoboImage("src/test/screenshots/widget_$name.png")

    /** Clocks run by themselves, so a picture of them needs a fixed time. */
    protected fun View.withClock(time: Instant) = apply {
        for (clock in texts().filterIsInstance<TextClock>()) {
            val zone = clock.timeZone?.let(ZoneId::of) ?: ZoneId.of("Asia/Tehran")
            clock.text = DateFormat.format(clock.format24Hour, GregorianCalendar.from(time.atZone(zone)))
        }
    }

    /** Text has room and isn't shortened, and everything lies inside the widget. */
    protected fun View.checkRoom(what: String) {
        // The widget may be drawn for another screen than the one the test runs on.
        val density = texts().firstOrNull()?.resources?.displayMetrics?.density ?: 1f
        val drawn = all().filterIsInstance<ImageView>().filter { it.contentDescription != null }.toList()
        for (text in texts()) {
            assertTrue("$what: '${text.text}' has no room, ${text.layout.height} in ${text.height}, all ${texts().map { it.textSize to it.layout.height }.toList()} of $height", text.height > 0 && text.layout.height <= text.height + 1)
            // A long city name may be shortened. Tehran must not be.
            assertEquals("$what: '${text.text}' is shortened", 0, text.layout.getEllipsisCount(0))
            assertTrue("$what: '${text.text}' is too small, ${text.textSize / density} dp", text.textSize >= 7 * density)
        }
        for (line in texts() + drawn) {
            val place = Rect(0, 0, line.width, line.height).also { (this as ViewGroup).offsetDescendantRectToMyCoords(line, it) }
            assertTrue("$what: $place is outside", place.top >= -1 && place.left >= -1 && place.bottom <= height + 1 && place.right <= width + 1)
        }
    }

    protected fun View.all(): Sequence<View> = sequence {
        yield(this@all)
        if (this@all is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).all())
    }

    protected fun View.texts() = all().filterIsInstance<TextView>()

    protected fun View.words() = texts().map { it.text.toString() }.toList()

    protected fun View.described() = all().mapNotNull { it.contentDescription?.toString() }.toList()

    /** Words that are text, and words that are drawn. */
    protected fun View.said() = words() + described()
}
