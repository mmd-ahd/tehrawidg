package app.tehrawidg

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.SceneRenderer
import app.tehrawidg.ui.common.Previews
import kotlinx.coroutines.Dispatchers
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.AirQuality
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.domain.WeatherProvider
import kotlinx.coroutines.CoroutineScope
import org.junit.rules.TemporaryFolder
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

val Noon: Instant = Instant.parse("2026-12-24T08:30:00Z") // 12:00 in Tehran

val Toronto = Place("geonames:6167865", "Toronto", "Ontario", "Canada", 43.70643, -79.39864, "America/Toronto")
val Isfahan = Place("geonames:418863", "Isfahan", "Isfahan", "Iran", 32.65246, 51.67462, "Asia/Tehran")

fun forecast(at: Instant = Noon, temperature: Double = 7.5, zoneId: String = "Asia/Tehran") = Forecast(
    fetchedAt = at,
    zoneId = zoneId,
    current = Forecast.Current(at, temperature, 3.9, 44, 6.6, Condition.CLEAR),
    hours = List(48) { Forecast.Hour(at.plus(Duration.ofHours(it.toLong())), temperature - it, Condition.CLOUDY, 10) },
    days = List(7) { Forecast.Day(LocalDate.of(2026, 12, 24).plusDays(it.toLong()), 7.6, -2.6, Condition.CLOUDY, 10) },
)

fun air(at: Instant = Noon, aqi: Int = 142) = AirQuality(
    fetchedAt = at,
    current = AirQuality.Current(at, aqi, 26.3, 26.7, 99.8, 11.0, 1.0),
    hours = List(24) { AirQuality.Hour(at.plus(Duration.ofHours(it.toLong())), aqi) },
)

class FakeClock(var now: Instant = Noon) : Clock() {
    override fun instant() = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = throw UnsupportedOperationException()
    operator fun plusAssign(duration: Duration) {
        now += duration
    }
}

class FakeWeatherProvider(private val clock: Clock) : WeatherProvider {
    var forecastCalls = 0
    var airCalls = 0
    var temperature = 7.5
    var zoneId: String? = null
    var forecastFailure: WeatherException? = null
    var airFailure: WeatherException? = null
    var cities: suspend (String) -> List<Place> = { emptyList() }

    override suspend fun forecast(latitude: Double, longitude: Double): Forecast {
        forecastCalls++
        forecastFailure?.let { throw it }
        return forecast(clock.instant(), temperature, zoneId ?: if (longitude < 0) "America/Toronto" else "Asia/Tehran")
    }

    override suspend fun airQuality(latitude: Double, longitude: Double): AirQuality {
        airCalls++
        airFailure?.let { throw it }
        return air(clock.instant())
    }

    override suspend fun searchCities(query: String) = cities(query)
}

class FakeDeviceLocation(var result: DeviceLocation.Result) : DeviceLocation {
    override fun hasPermission() = result != DeviceLocation.Result.NoPermission
    override suspend fun find() = result
}

fun preferences(folder: TemporaryFolder, scope: CoroutineScope) =
    PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("settings.preferences_pb") }

fun settingsStore(folder: TemporaryFolder, scope: CoroutineScope) = SettingsStore(preferences(folder, scope))

/** Draws in the app's screens at once, on the test's own thread. */
fun previews(): Previews {
    val context = ApplicationProvider.getApplicationContext<Context>()
    return Previews(BackdropRenderer(context, SceneRenderer(context), PhotoStore(context, FakeClock())), Dispatchers.Unconfined)
}
