package app.tehrawidg.ui

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.tehrawidg.FakeClock
import app.tehrawidg.FakeDeviceLocation
import app.tehrawidg.FakeWeatherProvider
import app.tehrawidg.Isfahan
import app.tehrawidg.R
import app.tehrawidg.Toronto
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.db.TehraDatabase
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.settingsStore
import app.tehrawidg.ui.places.PlacesEvent
import app.tehrawidg.ui.places.PlacesUiState
import app.tehrawidg.ui.places.PlacesViewModel
import app.tehrawidg.ui.places.SearchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalTime
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlacesViewModelTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val clock = FakeClock()
    private val provider = FakeWeatherProvider(clock)
    private val location = FakeDeviceLocation(DeviceLocation.Result.NotFound)
    private lateinit var database: TehraDatabase
    private lateinit var places: PlacesRepository
    private lateinit var viewModel: PlacesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Default)
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), TehraDatabase::class.java).build()
        val settings = settingsStore(folder, scope)
        places = PlacesRepository(database.places(), database.weather(), settings)
        val weather = WeatherRepository(provider, database.weather(), places, settings, clock)
        viewModel = PlacesViewModel(places, weather, settings, provider, location, clock)
    }

    @After
    fun tearDown() {
        // Wait for running work to end, or it may still use the main dispatcher while it is being reset.
        runBlocking { viewModel.viewModelScope.coroutineContext.job.cancelAndJoin() }
        scope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(condition: (PlacesUiState) -> Boolean) =
        withTimeout(10.seconds) { viewModel.state.filterNotNull().first(condition) }

    private suspend fun nextEvent() = withTimeout(10.seconds) { viewModel.events.first() }

    @Test
    fun `adding a city shows its weather and its own local time`() = runBlocking {
        viewModel.add(Toronto)
        val row = awaitState { it.rows.singleOrNull()?.reading != null }.rows.single()
        assertEquals(7.5, row.reading!!.temperature, 0.0)
        assertEquals("08:30 UTC is 03:30 in Toronto", LocalTime.of(3, 30), row.localTime)
        assertEquals(7.6, row.today!!.high, 0.0)
    }

    @Test
    fun `a failed refresh is reported and cleared by the next good one`() = runBlocking {
        places.add(Place.Tehran)
        provider.forecastFailure = WeatherException(WeatherException.Reason.OFFLINE)
        viewModel.refresh()
        awaitState { it.problem == WeatherException.Reason.OFFLINE && !it.refreshing }
        provider.forecastFailure = null
        viewModel.refresh()
        val state = awaitState { it.problem == null && it.rows.single().reading != null }
        assertEquals("Tehran", state.rows.single().place.name)
    }

    @Test
    fun `remove can be undone`() = runBlocking {
        places.add(Place.Tehran)
        places.add(Isfahan)
        viewModel.remove(Place.Tehran)
        val event = nextEvent() as PlacesEvent.Removed
        awaitState { state -> state.rows.map { it.place.name } == listOf("Isfahan") }
        viewModel.undoRemove(event)
        awaitState { state -> state.rows.map { it.place.name } == listOf("Tehran", "Isfahan") }
        Unit
    }

    @Test
    fun `every location problem explains itself and offers a way on`() = runBlocking {
        val expected = mapOf(
            DeviceLocation.Result.NoPermission to PlacesEvent.LocationProblem(R.string.location_denied, PlacesEvent.Fix.APP_SETTINGS),
            DeviceLocation.Result.TurnedOff to PlacesEvent.LocationProblem(R.string.location_off, PlacesEvent.Fix.LOCATION_SETTINGS),
            DeviceLocation.Result.NotFound to PlacesEvent.LocationProblem(R.string.location_not_found, null),
        )
        for ((result, event) in expected) {
            location.result = result
            viewModel.useMyLocation("Current location")
            assertEquals(event, nextEvent())
            awaitState { !it.locating }
        }
    }

    @Test
    fun `search waits for typing to stop and can be retried`() = runBlocking {
        val asked = mutableListOf<String>()
        provider.cities = { asked += it; throw WeatherException(WeatherException.Reason.OFFLINE) }
        val states = viewModel.search
        withTimeout(10.seconds) {
            viewModel.search("T")
            assertEquals(SearchState.Idle, states.first())
            "Tor".indices.forEach { viewModel.search("Toronto".take(it + 3)) }
            states.first { it is SearchState.Failed }
            assertTrue("typing pauses are respected: $asked", asked == listOf("Toron"))
            provider.cities = { listOf(Toronto) }
            viewModel.retrySearch()
            assertEquals(SearchState.Results(listOf(Toronto)), states.first { it is SearchState.Results })
        }
    }
}
