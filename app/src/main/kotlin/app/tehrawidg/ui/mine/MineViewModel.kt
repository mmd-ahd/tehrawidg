package app.tehrawidg.ui.mine

import android.appwidget.AppWidgetManager
import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.ui.unit.DpSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tehrawidg.R
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.SavedDesign
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.DesignFile
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.widget.WidgetPinner
import app.tehrawidg.widget.WidgetUpdater
import app.tehrawidg.widget.placedSize
import app.tehrawidg.widget.placedWidgets
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlacedWidget(val id: Int, val design: WidgetDesign, val size: DpSize?)

data class MineUiState(
    val placed: List<PlacedWidget>,
    val saved: List<SavedDesign>,
    val snapshot: WidgetSnapshot,
    /** Widgets of an old phone that the launcher of this one didn't bring back. */
    val lost: List<PlacedWidget> = emptyList(),
)

sealed interface MineEvent {
    data class Message(@param:StringRes val text: Int, val name: String? = null) : MineEvent
    data class Deleted(val design: SavedDesign) : MineEvent
    data class Dropped(val widget: PlacedWidget) : MineEvent
}

@HiltViewModel
class MineViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val designs: DesignRepository,
    private val pinner: WidgetPinner,
    updater: WidgetUpdater,
) : ViewModel() {
    private val eventChannel = Channel<MineEvent>(Channel.BUFFERED)
    val events: Flow<MineEvent> = eventChannel.receiveAsFlow()

    /** Changes when the screen comes back, because Android doesn't announce new or resized widgets to it. */
    private val looks = MutableStateFlow(0)

    val state: StateFlow<MineUiState?> = combine(designs.saved, updater.snapshots, looks) { saved, snapshot, _ ->
        val placed = placed(snapshot.designs)
        val lost = snapshot.designs.filterKeys { id -> placed.none { it.id == id } }.map { (id, design) -> PlacedWidget(id, design, size = null) }
        MineUiState(placed, saved, snapshot, lost)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun placed(designs: Map<Int, WidgetDesign>): List<PlacedWidget> = context.placedWidgets().flatMap { (kind, ids) ->
        ids.map { PlacedWidget(it, designs[it] ?: WidgetDesign(kind), AppWidgetManager.getInstance(context).placedSize(it)) }
    }

    fun lookAgain() = looks.update { it + 1 }

    fun placeAgain(widget: PlacedWidget) {
        val snapshot = state.value?.snapshot ?: return
        viewModelScope.launch {
            if (!pinner.pin(widget.design, snapshot, replaces = widget.id)) eventChannel.send(MineEvent.Message(R.string.pin_unsupported))
        }
    }

    fun drop(widget: PlacedWidget) {
        viewModelScope.launch {
            designs.forget(setOf(widget.id))
            eventChannel.send(MineEvent.Dropped(widget))
        }
    }

    fun undoDrop(widget: PlacedWidget) {
        viewModelScope.launch { designs.place(widget.id, widget.design) }
    }

    fun duplicate(design: SavedDesign, name: String) {
        viewModelScope.launch { designs.save(name, design.design) }
    }

    fun rename(design: SavedDesign, name: String) {
        viewModelScope.launch { designs.save(name, design.design, design.id) }
    }

    fun delete(design: SavedDesign) {
        viewModelScope.launch {
            designs.delete(design.id)
            eventChannel.send(MineEvent.Deleted(design))
        }
    }

    fun undoDelete(design: SavedDesign) {
        viewModelScope.launch { designs.put(design) }
    }

    fun export(design: SavedDesign, to: Uri) {
        viewModelScope.launch {
            val done = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(to, "wt")?.use { it.write(DesignFile.export(design.name, design.design).toByteArray()) } != null
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            }
            eventChannel.send(MineEvent.Message(if (done) R.string.exported else R.string.export_failed))
        }
    }

    fun import(from: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { read(from) }
            val result = text?.let { DesignFile.import(it) { app -> context.packageManager.getLaunchIntentForPackage(app) != null } }
            val message = when (result) {
                null, DesignFile.Import.NotADesign -> MineEvent.Message(R.string.import_not_design)
                DesignFile.Import.Newer -> MineEvent.Message(R.string.import_newer)
                is DesignFile.Import.Ok -> {
                    val saved = designs.save(result.name.ifEmpty { context.getString(R.string.name_default) }, result.design)
                    MineEvent.Message(if (result.lostPhoto) R.string.imported_without_photo else R.string.imported, saved.name)
                }
            }
            eventChannel.send(message)
        }
    }

    /** Null for a file that can't be read or is far too large for a design. */
    private fun read(uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = ByteArray(DesignFile.MAX_BYTES + 1)
            var length = 0
            while (length < bytes.size) {
                val read = input.read(bytes, length, bytes.size - length)
                if (read < 0) break
                length += read
            }
            String(bytes, 0, length).takeIf { length <= DesignFile.MAX_BYTES }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
