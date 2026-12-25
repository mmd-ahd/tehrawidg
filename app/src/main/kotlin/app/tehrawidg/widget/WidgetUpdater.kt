package app.tehrawidg.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.WidgetSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Feeds the placed widgets and redraws them when what they show has changed. */
@Singleton
class WidgetUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context,
    places: PlacesRepository,
    weather: WeatherRepository,
    designs: DesignRepository,
    settings: SettingsStore,
    private val clock: Clock,
) {
    /** Changes on every update, so a widget that is still running looks at the clock again. */
    private val updates = MutableStateFlow(0)

    val snapshots: Flow<WidgetSnapshot> = combine(
        places.places, weather.weather, settings.settings, designs.placed, updates,
    ) { places, weather, settings, designs, _ ->
        WidgetSnapshot(
            now = clock.instant(),
            phoneZone = ZoneId.systemDefault(),
            is24Hour = DateFormat.is24HourFormat(context),
            temperatureUnit = settings.temperatureUnit,
            windUnit = settings.windUnit,
            places = places,
            weather = weather,
            designs = designs,
        )
    }

    /** What the last update showed, apart from the time. */
    @Volatile private var drawn: WidgetSnapshot? = null

    private suspend fun content() = snapshots.first().copy(now = Instant.EPOCH)

    suspend fun updateAll() {
        drawn = content()
        updates.update { it + 1 }
        WIDGETS.values.forEach { it.updateAll(context) }
    }

    /** The background refresh already redraws the widgets itself, so its new data doesn't have to be drawn twice. */
    suspend fun updateIfChanged() {
        if (content() != drawn) updateAll()
    }

    /**
     * Shows the real widgets in the launcher's widget picker, from Android 15 on. Older phones, and phones where the app
     * was never opened, show a still picture. Android accepts about two calls an hour, so this runs only when there is
     * no preview. Android drops the old ones when the app is updated.
     */
    suspend fun publishPreviews() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val published = AppWidgetManager.getInstance(context).getInstalledProvidersForPackage(context.packageName, null)
            .filter { it.generatedPreviewCategories != 0 }.map { it.provider.className }
        for (receiver in WIDGETS.keys) {
            if (receiver.name in published) continue
            val result = GlanceAppWidgetManager(context).setWidgetPreviews(receiver.kotlin)
            if (result != GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) Log.i("TehraWidg", "No preview for ${receiver.simpleName} now")
        }
    }

    /**
     * Sets one alarm for the next moment a widget would look different. It doesn't wake the phone: a widget is only
     * seen while the screen is on, and a late alarm is delivered then. It needs no permission.
     */
    fun scheduleNextChange(snapshot: WidgetSnapshot) {
        val intent = Intent(context, WidgetEventReceiver::class.java).setAction(WidgetEventReceiver.ACTION_CHANGE)
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java)
            .setWindow(AlarmManager.RTC, snapshot.nextChange().toEpochMilli(), WINDOW.toMillis(), pending)
    }

    private companion object {
        /** The shortest window Android 12 and later accept. */
        val WINDOW: Duration = Duration.ofMinutes(10)
    }
}
