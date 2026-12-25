package app.tehrawidg.data.db

import androidx.room.AutoMigration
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

/** The design of one placed widget. [json] is a serialized [app.tehrawidg.domain.design.WidgetDesign]. */
@Entity(tableName = "placements")
data class PlacementEntity(
    @PrimaryKey @ColumnInfo(name = "widget_id") val widgetId: Int,
    val json: String,
)

/** A design the user saved under a name. */
@Entity(tableName = "designs")
data class DesignEntity(
    @PrimaryKey val id: String,
    val name: String,
    val json: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
interface DesignDao {
    @Query("SELECT * FROM placements")
    fun observePlacements(): Flow<List<PlacementEntity>>

    @Query("SELECT * FROM placements")
    suspend fun placements(): List<PlacementEntity>

    @Upsert
    suspend fun place(rows: List<PlacementEntity>)

    @Query("DELETE FROM placements WHERE widget_id IN (:widgetIds)")
    suspend fun forget(widgetIds: Set<Int>)

    /**
     * A backup brings the rows of another phone, whose widget IDs mean nothing here. They get negative numbers, which
     * Android never gives out, so that a new widget can't take one over by chance.
     */
    @Transaction
    suspend fun setAside(widgetIds: Set<Int>) = move(widgetIds.filter { it > 0 }.associateWith { -it })

    /** New IDs can be the same numbers as old ones, so all rows are read before any is written. */
    @Transaction
    suspend fun move(newIds: Map<Int, Int>) {
        val rows = placements().filter { it.widgetId in newIds }
        forget(newIds.keys)
        place(rows.map { it.copy(widgetId = newIds.getValue(it.widgetId)) })
    }

    @Query("SELECT * FROM designs ORDER BY updated_at DESC")
    fun observeDesigns(): Flow<List<DesignEntity>>

    @Query("SELECT * FROM designs")
    suspend fun designs(): List<DesignEntity>

    @Upsert
    suspend fun save(design: DesignEntity)

    @Query("DELETE FROM designs WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(
    entities = [PlaceEntity::class, WeatherCacheEntity::class, PlacementEntity::class, DesignEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class TehraDatabase : RoomDatabase() {
    abstract fun places(): PlaceDao
    abstract fun weather(): WeatherCacheDao
    abstract fun designs(): DesignDao
}
