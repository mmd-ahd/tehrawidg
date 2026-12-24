package app.tehrawidg.data

import app.tehrawidg.data.db.PlaceDao
import app.tehrawidg.data.db.WeatherCacheDao
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.DeviceLocation
import app.tehrawidg.domain.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.cos

class PlacesRepository(
    private val dao: PlaceDao,
    private val cache: WeatherCacheDao,
    private val settings: SettingsStore,
) {
    val places: Flow<List<Place>> = dao.observeAll().map { rows -> rows.map { it.toPlace() } }

    suspend fun addTehranOnFirstRun() {
        if (settings.claimFirstRun()) dao.edit { it.ifEmpty { listOf(Place.Tehran) } }
    }

    /** Adding a city twice keeps the first one where it is. */
    suspend fun add(place: Place) = dao.edit { list -> if (list.any { it.id == place.id }) list else list + place }

    suspend fun remove(id: String) = dao.edit { list -> list.filter { it.id != id } }

    /** Puts a removed place back where it was. */
    suspend fun restore(place: Place, index: Int) = dao.edit { list ->
        if (list.any { it.id == place.id }) list else list.toMutableList().apply { add(index.coerceIn(0, size), place) }
    }

    suspend fun move(id: String, by: Int) = dao.edit { list ->
        val from = list.indexOfFirst { it.id == id }
        val to = from + by
        if (from < 0 || to !in list.indices) list else list.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Adds or moves the "current location" place. Its cached weather is dropped when the phone really moved. */
    suspend fun setCurrentLocation(found: DeviceLocation.Result.Found, fallbackName: String): Place {
        val new = Place(
            id = Place.CURRENT_LOCATION_ID,
            name = found.name ?: fallbackName,
            region = null,
            country = found.country,
            latitude = found.latitude,
            longitude = found.longitude,
            // Right for someone standing there. The weather service confirms it on the next refresh.
            zoneId = ZoneId.systemDefault().id,
            isCurrentLocation = true,
        )
        var moved = false
        dao.edit { list ->
            val old = list.firstOrNull { it.id == new.id }
            moved = old != null && !old.isNear(new)
            if (old == null) listOf(new) + list else list.map { if (it.id == new.id) new else it }
        }
        if (moved) cache.clear(new.id)
        return new
    }

    suspend fun setZone(id: String, zoneId: String) = dao.edit { list ->
        list.map { if (it.id == id) it.copy(zoneId = zoneId) else it }
    }

    /** Within roughly 5 km, where the forecast would be the same. */
    private fun Place.isNear(other: Place): Boolean {
        val north = abs(latitude - other.latitude) * KM_PER_DEGREE
        val east = abs(longitude - other.longitude) * KM_PER_DEGREE * cos(Math.toRadians(latitude))
        return north < 5 && east < 5
    }

    private companion object {
        const val KM_PER_DEGREE = 111.0
    }
}
