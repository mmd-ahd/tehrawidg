package app.tehrawidg.data

import app.tehrawidg.data.db.DesignDao
import app.tehrawidg.data.db.DesignEntity
import app.tehrawidg.data.db.PlacementEntity
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.DesignFile
import app.tehrawidg.domain.design.WidgetDesign
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID

data class SavedDesign(val id: String, val name: String, val design: WidgetDesign, val updatedAt: Long)

/** The designs of placed widgets, each its own copy, and those saved under a name. */
class DesignRepository(private val dao: DesignDao, private val photos: PhotoStore, private val clock: Clock) {
    /** By Android widget ID. A widget placed without the editor has no entry and uses its kind's first design. */
    val placed: Flow<Map<Int, WidgetDesign>> = dao.observePlacements().distinctUntilChanged().map { rows ->
        rows.mapNotNull { row -> DesignFile.decode(row.json)?.let { row.widgetId to it } }.toMap()
    }

    /** Newest first. */
    val saved: Flow<List<SavedDesign>> = dao.observeDesigns().distinctUntilChanged().map { rows ->
        rows.mapNotNull { row -> DesignFile.decode(row.json)?.let { SavedDesign(row.id, row.name, it, row.updatedAt) } }
    }

    suspend fun place(widgetId: Int, design: WidgetDesign) = dao.place(listOf(PlacementEntity(widgetId, DesignFile.encode(design))))

    suspend fun forget(widgetIds: Set<Int>) = dao.forget(widgetIds)

    suspend fun move(newIds: Map<Int, Int>) = dao.move(newIds)

    suspend fun save(name: String, design: WidgetDesign, id: String = UUID.randomUUID().toString()): SavedDesign {
        val saved = SavedDesign(id, DesignFile.cleanName(name), design, clock.millis())
        put(saved)
        return saved
    }

    /** Stores the design exactly as it is, for example to undo its deletion. */
    suspend fun put(saved: SavedDesign) = dao.save(DesignEntity(saved.id, saved.name, DesignFile.encode(saved.design), saved.updatedAt))

    suspend fun delete(id: String) = dao.delete(id)

    suspend fun cleanUpPhotos() {
        val designs = placed.first().values + saved.first().map { it.design }
        photos.cleanUp(designs.mapNotNull { (it.background as? Background.Photo)?.file }.toSet())
    }
}
