package app.tehrawidg.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import app.tehrawidg.domain.Place
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "zone_id") val zoneId: String,
    @ColumnInfo(name = "is_current_location") val isCurrentLocation: Boolean,
    val position: Int,
) {
    fun toPlace() = Place(id, name, region, country, latitude, longitude, zoneId, isCurrentLocation)
}

fun Place.toEntity(position: Int) =
    PlaceEntity(id, name, region, country, latitude, longitude, zoneId, isCurrentLocation, position)

/** The last good answer for a place. [json] is a serialized domain object; a row that no longer parses is ignored. */
@Entity(
    tableName = "weather_cache",
    primaryKeys = ["place_id", "kind"],
    foreignKeys = [ForeignKey(PlaceEntity::class, ["id"], ["place_id"], onDelete = ForeignKey.CASCADE)],
)
data class WeatherCacheEntity(
    @ColumnInfo(name = "place_id") val placeId: String,
    val kind: Kind,
    val json: String,
) {
    enum class Kind { FORECAST, AIR }
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY position")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places ORDER BY position")
    suspend fun all(): List<PlaceEntity>

    // Upsert, not REPLACE: replacing a row deletes it first, which would also delete its cached weather.
    @Upsert
    suspend fun upsert(places: List<PlaceEntity>)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun delete(id: String)

    /** Reads the list, changes it and stores the new order in one step. */
    @Transaction
    suspend fun edit(change: (List<Place>) -> List<Place>) {
        val before = all().map { it.toPlace() }
        val after = change(before)
        (before.map { it.id } - after.map { it.id }.toSet()).forEach { delete(it) }
        upsert(after.mapIndexed { i, place -> place.toEntity(i) })
    }
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache")
    fun observeAll(): Flow<List<WeatherCacheEntity>>

    @Query("SELECT * FROM weather_cache WHERE place_id = :placeId")
    suspend fun forPlace(placeId: String): List<WeatherCacheEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM places WHERE id = :placeId)")
    suspend fun placeExists(placeId: String): Boolean

    @Upsert
    suspend fun upsert(row: WeatherCacheEntity)

    @Query("DELETE FROM weather_cache WHERE place_id = :placeId")
    suspend fun clear(placeId: String)

    /** The place can be removed while its download is still running. */
    @Transaction
    suspend fun storeIfPlaceExists(row: WeatherCacheEntity) {
        if (placeExists(row.placeId)) upsert(row)
    }
}

@Database(entities = [PlaceEntity::class, WeatherCacheEntity::class], version = 1)
abstract class TehraDatabase : RoomDatabase() {
    abstract fun places(): PlaceDao
    abstract fun weather(): WeatherCacheDao
}
