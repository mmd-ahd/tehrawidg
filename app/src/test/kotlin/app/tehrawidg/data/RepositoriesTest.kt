package app.tehrawidg.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.tehrawidg.FakeClock
import app.tehrawidg.FakeWeatherProvider
import app.tehrawidg.Isfahan
import app.tehrawidg.Toronto
import app.tehrawidg.data.db.TehraDatabase
import app.tehrawidg.data.db.WeatherCacheEntity
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.settingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class RepositoriesTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val clock = FakeClock()
    private val provider = FakeWeatherProvider(clock)
    private lateinit var database: TehraDatabase
    private lateinit var settings: SettingsStore
    private lateinit var places: PlacesRepository
    private lateinit var weather: WeatherRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), TehraDatabase::class.java).build()
        settings = settingsStore(folder, scope)
        places = PlacesRepository(database.places(), database.weather(), settings)
        weather = WeatherRepository(provider, database.weather(), places, settings, clock)
    }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
    }

    private suspend fun names() = places.places.first().map { it.name }
    private suspend fun cached(place: Place = Place.Tehran) = weather.weather.first()[place.id]
    private suspend fun refresh(force: Boolean = false) = weather.refresh(places.places.first(), force)

    // Places

    @Test
    fun `Tehran is added once and stays gone when removed`() = runBlocking {
        places.addTehranOnFirstRun()
        assertEquals(listOf("Tehran"), names())
        places.remove(Place.Tehran.id)
        places.addTehranOnFirstRun()
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun `places keep their order, move and come back after undo`() = runBlocking {
        listOf(Place.Tehran, Toronto, Isfahan, Toronto).forEach { places.add(it) }
        assertEquals(listOf("Tehran", "Toronto", "Isfahan"), names())
        places.move(Isfahan.id, -1)
        assertEquals(listOf("Tehran", "Isfahan", "Toronto"), names())
        places.move(Place.Tehran.id, -1)
        assertEquals(listOf("Tehran", "Isfahan", "Toronto"), names())
        places.remove(Isfahan.id)
        places.restore(Isfahan, 1)
        assertEquals(listOf("Tehran", "Isfahan", "Toronto"), names())
    }

    @Test
    fun `reordering keeps cached weather and removing deletes it`() = runBlocking {
        places.add(Place.Tehran)
        places.add(Toronto)
        refresh()
        places.move(Toronto.id, -1)
        assertNotNull(cached(Toronto)?.forecast)
        places.remove(Toronto.id)
        assertNull(cached(Toronto))
        assertNotNull(cached()?.forecast)
    }

    @Test
    fun `current location comes first and drops old weather only after a real move`() = runBlocking {
        places.add(Place.Tehran)
        val here = DeviceLocation.Result.Found(35.70, 51.40, null, null)
        assertEquals("Current location", places.setCurrentLocation(here, "Current location").name)
        assertEquals(listOf("Current location", "Tehran"), names())
        refresh()
        val current = places.places.first().first()

        places.setCurrentLocation(here.copy(latitude = 35.72), "Current location")
        assertNotNull(cached(current)?.forecast)

        places.setCurrentLocation(DeviceLocation.Result.Found(43.70, -79.40, "Toronto", "Canada"), "Current location")
        assertNull(cached(current))
        assertEquals(listOf("Toronto", "Tehran"), names())
    }

    // Weather

    @Test
    fun `fresh data is not downloaded again`() = runBlocking {
        places.add(Place.Tehran)
        assertNull(refresh())
        clock += Duration.ofMinutes(49)
        assertNull(refresh())
        assertEquals(1 to 1, provider.forecastCalls to provider.airCalls)
        clock += Duration.ofMinutes(2)
        refresh()
        assertEquals("the forecast is due after an hour, air quality after three", 2 to 1, provider.forecastCalls to provider.airCalls)
        clock += Duration.ofHours(3)
        refresh()
        assertEquals(3 to 2, provider.forecastCalls to provider.airCalls)
    }

    @Test
    fun `repeated taps on refresh do not use up the limit`() = runBlocking {
        places.add(Place.Tehran)
        repeat(5) { refresh(force = true) }
        assertEquals(1, provider.forecastCalls)
        clock += Duration.ofMinutes(5)
        refresh(force = true)
        assertEquals(2, provider.forecastCalls)
    }

    @Test
    fun `several refreshes at once download once`() = runBlocking {
        places.add(Place.Tehran)
        List(8) { async(Dispatchers.Default) { refresh() } }.awaitAll()
        assertEquals(1 to 1, provider.forecastCalls to provider.airCalls)
    }

    @Test
    fun `a failure keeps the last forecast`() = runBlocking {
        places.add(Place.Tehran)
        refresh()
        val before = cached()
        clock += Duration.ofHours(5)
        provider.forecastFailure = WeatherException(Reason.OFFLINE)
        assertEquals(Reason.OFFLINE, refresh())
        assertEquals(before, cached())
        assertEquals("offline stops at once", 1, provider.airCalls)
    }

    @Test
    fun `broken air quality does not hold back the forecast`() = runBlocking {
        places.add(Place.Tehran)
        places.add(Toronto)
        provider.airFailure = WeatherException(Reason.SERVICE_DOWN)
        assertEquals(Reason.SERVICE_DOWN, refresh())
        assertNotNull(cached(Toronto)?.forecast)
        assertNull(cached(Toronto)?.air)
    }

    @Test
    fun `after a limit nothing is sent until it opens, even after a restart`() = runBlocking {
        places.add(Place.Tehran)
        provider.forecastFailure = WeatherException(Reason.RATE_LIMITED, Duration.ofHours(1))
        assertEquals(Reason.RATE_LIMITED, refresh())
        provider.forecastFailure = null

        val restarted = WeatherRepository(provider, database.weather(), places, settings, clock)
        assertEquals(Reason.RATE_LIMITED, restarted.refresh(places.places.first()))
        assertEquals(1, provider.forecastCalls)
        clock += Duration.ofHours(1)
        assertNull(restarted.refresh(places.places.first()))
        assertEquals(2, provider.forecastCalls)
    }

    @Test
    fun `an unreadable cache row is treated as missing`() = runBlocking {
        places.add(Place.Tehran)
        database.weather().upsert(WeatherCacheEntity(Place.Tehran.id, WeatherCacheEntity.Kind.FORECAST, "{\"old\":true}"))
        assertNull(cached()?.forecast)
        refresh()
        assertNotNull(cached()?.forecast)
    }

    @Test
    fun `a phone clock moved back still refreshes`() = runBlocking {
        places.add(Place.Tehran)
        refresh()
        clock += Duration.ofDays(-2)
        refresh()
        assertEquals(2, provider.forecastCalls)
    }

    @Test
    fun `the weather service corrects the time zone of a place`() = runBlocking {
        places.add(Place.Tehran.copy(id = "here", zoneId = "UTC", isCurrentLocation = true))
        refresh()
        assertEquals("Asia/Tehran", places.places.first().single().zoneId)
        assertNotNull(weather.weather.first()["here"]?.forecast)
    }

    @Test
    fun `weather for a place removed during the download is dropped`() = runBlocking {
        weather.refresh(listOf(Place.Tehran))
        assertTrue(weather.weather.first().isEmpty())
    }

    // Settings

    @Test
    fun `settings are kept and refresh time stays between 30 and 60 minutes`() = runBlocking {
        settings.update { it.copy(temperatureUnit = TemperatureUnit.FAHRENHEIT, refreshEvery = Duration.ofMinutes(5)) }
        val saved = settings.settings.first()
        assertEquals(TemperatureUnit.FAHRENHEIT, saved.temperatureUnit)
        assertEquals(Duration.ofMinutes(30), saved.refreshEvery)
        assertTrue(settings.claimFirstRun())
        assertFalse(settings.claimFirstRun())
    }
}
