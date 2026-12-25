package app.tehrawidg.ui.places

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tehrawidg.R
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.settings.Settings
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.PlaceWeather
import app.tehrawidg.domain.Reading
import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WindUnit
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.domain.WeatherProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject

data class PlaceRow(
    val place: Place,
    val localTime: LocalTime?,
    val reading: Reading?,
    val today: Forecast.Day?,
    val aqi: Int?,
    val fetchedAt: Instant?,
)

data class PlacesUiState(
    val rows: List<PlaceRow>,
    val now: Instant,
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val refreshing: Boolean = false,
    val locating: Boolean = false,
    val problem: WeatherException.Reason? = null,
)

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Results(val places: List<Place>) : SearchState
    data class Failed(val reason: WeatherException.Reason) : SearchState
}

sealed interface PlacesEvent {
    data class Removed(val place: Place, val index: Int) : PlacesEvent
    data class LocationProblem(@param:StringRes val message: Int, val fix: Fix?) : PlacesEvent

    enum class Fix { APP_SETTINGS, LOCATION_SETTINGS }
}

@HiltViewModel
class PlacesViewModel @Inject constructor(
    private val places: PlacesRepository,
    private val weather: WeatherRepository,
    settings: SettingsStore,
    private val provider: WeatherProvider,
    private val location: DeviceLocation,
    private val clock: Clock,
) : ViewModel() {

    private data class Activity(val refreshing: Boolean = false, val locating: Boolean = false, val problem: WeatherException.Reason? = null)

    private val activity = MutableStateFlow(Activity())
    private val eventChannel = Channel<PlacesEvent>(Channel.BUFFERED)
    private val searchText = MutableStateFlow("")
    private val searchAttempt = MutableStateFlow(0)

    val events: Flow<PlacesEvent> = eventChannel.receiveAsFlow()

    private val ticks = flow {
        while (true) {
            emit(clock.instant())
            delay(TICK_MS)
        }
    }

    /** Null until the list has been read once, so an empty list is never shown by mistake. */
    val state: StateFlow<PlacesUiState?> =
        combine(places.places, weather.weather, settings.settings, ticks, activity, ::uiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val search: StateFlow<SearchState> = combine(searchText, searchAttempt) { text, _ -> text.trim() }
        .transformLatest { text ->
            if (text.length < 2) return@transformLatest emit(SearchState.Idle)
            emit(SearchState.Loading)
            delay(TYPING_PAUSE_MS)
            emit(
                try {
                    SearchState.Results(provider.searchCities(text))
                } catch (e: WeatherException) {
                    SearchState.Failed(e.reason)
                },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchState.Idle)

    private fun uiState(
        places: List<Place>,
        weather: Map<String, PlaceWeather>,
        settings: Settings,
        now: Instant,
        activity: Activity,
    ) = PlacesUiState(
        rows = places.map { place ->
            val forecast = weather[place.id]?.forecast
            val local = place.zone?.let(now::atZone)
            PlaceRow(
                place = place,
                localTime = local?.toLocalTime(),
                reading = forecast?.at(now),
                today = forecast?.days?.firstOrNull { it.date == local?.toLocalDate() },
                aqi = weather[place.id]?.air?.aqiAt(now),
                fetchedAt = forecast?.fetchedAt,
            )
        },
        now = now,
        unit = settings.temperatureUnit,
        windUnit = settings.windUnit,
        refreshing = activity.refreshing,
        locating = activity.locating,
        problem = activity.problem,
    )

    fun refresh(force: Boolean = false) {
        viewModelScope.launch {
            activity.value = activity.value.copy(refreshing = true)
            val problem = weather.refresh(places.places.first(), force)
            activity.value = activity.value.copy(refreshing = false, problem = problem)
        }
    }

    fun search(text: String) {
        searchText.value = text
    }

    fun retrySearch() {
        searchAttempt.value++
    }

    fun add(place: Place) {
        viewModelScope.launch {
            places.add(place)
            refresh()
        }
    }

    fun remove(place: Place) {
        viewModelScope.launch {
            val index = places.places.first().indexOfFirst { it.id == place.id }
            places.remove(place.id)
            eventChannel.send(PlacesEvent.Removed(place, index))
        }
    }

    fun undoRemove(removed: PlacesEvent.Removed) {
        viewModelScope.launch {
            places.restore(removed.place, removed.index)
            refresh()
        }
    }

    fun move(place: Place, by: Int) {
        viewModelScope.launch { places.move(place.id, by) }
    }

    fun hasLocationPermission() = location.hasPermission()

    fun useMyLocation(fallbackName: String) {
        if (activity.value.locating) return
        viewModelScope.launch {
            activity.value = activity.value.copy(locating = true)
            val result = location.find()
            activity.value = activity.value.copy(locating = false)
            when (result) {
                is DeviceLocation.Result.Found -> {
                    places.setCurrentLocation(result, fallbackName)
                    refresh()
                }
                DeviceLocation.Result.NoPermission -> onPermissionDenied()
                DeviceLocation.Result.TurnedOff ->
                    eventChannel.send(PlacesEvent.LocationProblem(R.string.location_off, PlacesEvent.Fix.LOCATION_SETTINGS))
                DeviceLocation.Result.NotFound -> eventChannel.send(PlacesEvent.LocationProblem(R.string.location_not_found, null))
            }
        }
    }

    fun onPermissionDenied() {
        eventChannel.trySend(PlacesEvent.LocationProblem(R.string.location_denied, PlacesEvent.Fix.APP_SETTINGS))
    }

    private companion object {
        const val TICK_MS = 30_000L
        const val TYPING_PAUSE_MS = 350L
    }
}
