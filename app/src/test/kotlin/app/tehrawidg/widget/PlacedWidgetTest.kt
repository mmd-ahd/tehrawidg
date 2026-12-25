package app.tehrawidg.widget

import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.ConnectivityManager
import android.view.View
import android.view.View.MeasureSpec
import android.widget.TextClock
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.compose
import androidx.room.Room
import app.tehrawidg.ConfigureActivity
import app.tehrawidg.FakeWeatherProvider
import app.tehrawidg.TehraApp
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.db.TehraDatabase
import app.tehrawidg.domain.design.DesignFile
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant

/** The app as it runs on a phone, from the launcher's request to the finished widget. Nothing is replaced but the network. */
@Config(application = TehraApp::class)
class PlacedWidgetTest : WidgetTest() {
    private val app = base as TehraApp
    private val manager = AppWidgetManager.getInstance(base)

    /** A second look at the files on the phone, as the app gets after a restart. */
    private val restarted = Room.databaseBuilder(base, TehraDatabase::class.java, "tehrawidg.db").build()

    @Before
    fun setUp() = runBlocking {
        shadowOf(base.getSystemService(ConnectivityManager::class.java)).setActiveNetworkInfo(null)
        app.designs.placed.first()
        val clock = Clock.systemUTC()
        val places = withTimeout(10_000) { app.places.places.first { it.isNotEmpty() } }
        WeatherRepository(FakeWeatherProvider(clock), restarted.weather(), app.places, app.settings, clock).refresh(places, force = true)
        Unit
    }

    private fun bind(widgetId: Int, kind: WidgetKind) = shadowOf(manager).addBoundWidget(
        widgetId, AppWidgetProviderInfo().apply { provider = ComponentName(base, kind.receiver) },
    )

    /** What Android sends once the user has placed a widget that the app asked for. */
    private suspend fun place(widgetId: Int, design: WidgetDesign) {
        bind(widgetId, design.kind)
        base.sendBroadcast(
            Intent(base, WidgetPinnedReceiver::class.java)
                .putExtra(WidgetPinnedReceiver.EXTRA_DESIGN, DesignFile.encode(design))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
        )
        shadowOf(base.mainLooper).idle()
        withTimeout(10_000) { app.designs.placed.first { widgetId in it } }
    }

    private suspend fun onHomeScreen(widgetId: Int, kind: WidgetKind, size: DpSize) =
        widget(kind).compose(base, GlanceAppWidgetManager(base).getGlanceIdBy(widgetId), size = size)

    /** The same time on both, laid out again, as a clock does when its text gets longer. */
    private fun View.at(time: Instant) = withClock(time).apply {
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        layout(0, 0, width, height)
    }

    private fun View.picture(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    @Test
    fun `the editor shows exactly what stands on the home screen, for every widget at every size`() = runBlocking {
        for ((index, kind) in WidgetKind.entries.withIndex()) {
            val design = Preset.entries[index].design(kind)
            place(index + 1, design)
            for ((name, size) in sizes + ("tiny" to tiny)) {
                val snapshot = app.widgets.snapshots.first()
                val time = snapshot.now
                val editor = place(design.draw(base, snapshot, size, WidgetEntryPoint.of(base).renderer), size).at(time)
                val placed = place(onHomeScreen(index + 1, kind, size), size).at(time)
                assertEquals("$kind $name", editor.words(), placed.words())
                if (kind != WidgetKind.ANALOG) assertTrue("$kind $name looks different", editor.picture().sameAs(placed.picture()))
            }
        }
    }

    @Test
    fun `two copies of one widget keep their own looks after a restart`() = runBlocking {
        val dusk = Preset.DUSK.design(WidgetKind.CLOCK)
        val taxi = Preset.TAXI_STAND.design(WidgetKind.CLOCK)
        place(1, dusk)
        place(2, taxi)
        val after = DesignRepository(restarted.designs(), PhotoStore(base, Clock.systemUTC()), Clock.systemUTC(), ThisPhone(base))
        assertEquals(mapOf(1 to dusk, 2 to taxi), after.placed.first())
        val (one, two) = listOf(1, 2).map { place(onHomeScreen(it, WidgetKind.CLOCK, small), small).picture() }
        assertFalse("both look the same", one.sameAs(two))
    }

    /** The clock is Android's own view. The app only sets its place and format. */
    @Test
    fun `every clock runs without the app`() = runBlocking {
        for ((index, kind) in listOf(WidgetKind.CLOCK, WidgetKind.WORLD).withIndex()) {
            place(index + 1, WidgetDesign(kind))
            val view = place(onHomeScreen(index + 1, kind, medium), medium)
            assertTrue("$kind", view.texts().any { it is TextClock })
            val written = view.texts().filter { it !is TextClock }.map { it.text.toString() }.filter { Regex("(?<![−+\\d])\\d{1,2}:\\d\\d").containsMatchIn(it) } // "−8:30" is the distance to Tehran
            assertEquals("$kind writes a time that would stand still", emptyList<String>(), written.toList())
        }
    }

    @Test
    fun `the next change is one alarm that doesn't wake the phone`() = runBlocking {
        val snapshot = app.widgets.snapshots.first()
        repeat(3) { app.widgets.scheduleNextChange(snapshot) }
        val alarms = shadowOf(base.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(AlarmManager.RTC, alarms.single().getType())
        assertEquals(snapshot.nextChange().toEpochMilli(), alarms.single().getTriggerAtMs())
    }

    /** Any app can start the editor, with any number. */
    @Test
    fun `the editor opens only for the app's own widgets`() {
        shadowOf(manager).addBoundWidget(8, AppWidgetProviderInfo().apply { provider = ComponentName("com.example.other", "com.example.other.Widget") })
        for (widgetId in listOf(8, 99, AppWidgetManager.INVALID_APPWIDGET_ID)) {
            val intent = Intent(base, ConfigureActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            val activity = Robolectric.buildActivity(ConfigureActivity::class.java, intent).create().get()
            assertTrue("$widgetId", activity.isFinishing)
            assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        }
    }

}
