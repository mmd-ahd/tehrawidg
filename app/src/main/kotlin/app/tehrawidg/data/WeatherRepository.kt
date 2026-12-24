package app.tehrawidg.data

import app.tehrawidg.data.db.WeatherCacheDao
import app.tehrawidg.data.db.WeatherCacheEntity
import app.tehrawidg.data.db.WeatherCacheEntity.Kind
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.AirQuality
import app.tehrawidg.domain.Forecast
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.PlaceWeather
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.domain.WeatherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * The cache is what everything reads. A refresh only ever replaces a cached answer with a newer one, so a failure
 * leaves the last forecast in place.
 */
class WeatherRepository(
    private val provider: WeatherProvider,
    private val dao: WeatherCacheDao,
    private val places: PlacesRepository,
    private val settings: SettingsStore,
    private val clock: Clock,
) {
    private val json = Json { ignoreUnknownKeys = true }

    // One refresh at a time: several widgets and the app can ask together, and the later ones then find fresh data.
    private val refreshing = Mutex()

    val weather: Flow<Map<String, PlaceWeather>> = dao.observeAll().map { rows ->
        rows.groupBy { it.placeId }.mapValues { (_, rows) -> rows.toWeather() }
    }

    /** Downloads what is out of date for [targets]. Returns the first problem, or null when everything is current. */
    suspend fun refresh(targets: List<Place>, force: Boolean = false): Reason? = refreshing.withLock {
        val forecastMaxAge = if (force) FORCE_MAX_AGE else settings.settings.first().refreshEvery.minus(EARLY)
        val airMaxAge = if (force) FORCE_MAX_AGE else AIR_MAX_AGE
        var problem: Reason? = null
        for (place in targets) {
            val cached = dao.forPlace(place.id).toWeather()
            val steps = listOf<suspend () -> Unit>(
                { if (isOld(cached.forecast?.fetchedAt, forecastMaxAge)) refreshForecast(place) },
                { if (isOld(cached.air?.fetchedAt, airMaxAge)) refreshAir(place) },
            )
            for (step in steps) {
                try {
                    step()
                } catch (e: WeatherException) {
                    problem = problem ?: e.reason
                    e.retryAfter?.let { settings.blockUntil(clock.instant() + it) }
                    // Nothing else can succeed while offline or over the limit.
                    if (e.reason == Reason.OFFLINE || e.reason == Reason.RATE_LIMITED) return problem
                }
            }
        }
        problem
    }

    private suspend fun refreshForecast(place: Place) {
        checkLimit()
        val forecast = provider.forecast(place.latitude, place.longitude)
        store(place, Kind.FORECAST, json.encodeToString(forecast))
        if (forecast.zoneId != place.zoneId) places.setZone(place.id, forecast.zoneId)
    }

    private suspend fun refreshAir(place: Place) {
        checkLimit()
        store(place, Kind.AIR, json.encodeToString(provider.airQuality(place.latitude, place.longitude)))
    }

    private suspend fun checkLimit() {
        if (clock.instant() < settings.blockedUntil()) throw WeatherException(Reason.RATE_LIMITED)
    }

    private suspend fun store(place: Place, kind: Kind, json: String) =
        dao.storeIfPlaceExists(WeatherCacheEntity(place.id, kind, json))

    /** A time in the future means the phone's clock was changed, so the data's age is unknown. */
    private fun isOld(fetchedAt: Instant?, maxAge: Duration): Boolean {
        val age = Duration.between(fetchedAt ?: return true, clock.instant())
        return age.isNegative || age >= maxAge
    }

    private fun List<WeatherCacheEntity>.toWeather(): PlaceWeather {
        fun read(kind: Kind) = firstOrNull { it.kind == kind }?.json
        return PlaceWeather(
            forecast = read(Kind.FORECAST)?.let { runCatching { json.decodeFromString<Forecast>(it) }.getOrNull() },
            air = read(Kind.AIR)?.let { runCatching { json.decodeFromString<AirQuality>(it) }.getOrNull() },
        )
    }

    private companion object {
        /** Stops repeated taps on refresh from using up the daily limit. */
        val FORCE_MAX_AGE: Duration = Duration.ofMinutes(5)

        /** The model behind the index is only recomputed a few times a day. */
        val AIR_MAX_AGE: Duration = Duration.ofHours(3)

        /** Periodic work can run a little early. Without this it would find 59-minute-old data and skip a turn. */
        val EARLY: Duration = Duration.ofMinutes(10)
    }
}
