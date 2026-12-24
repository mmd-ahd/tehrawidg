package app.tehrawidg.ui.editor

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.compose.ui.unit.DpSize
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.tehrawidg.R
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.History
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.domain.design.surprise
import app.tehrawidg.widget.WidgetPinner
import app.tehrawidg.widget.WidgetUpdater
import app.tehrawidg.widget.placedSize
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What to edit: a placed widget, a saved design, or a new one that starts from a preset. */
@Serializable
data class EditorKey(
    val kind: WidgetKind,
    val preset: Preset = Preset.AZADI,
    val savedId: String? = null,
    val widgetId: Int? = null,
) : NavKey

/** One editing session. It survives when Android stops the app. */
@Serializable
data class Draft(
    val history: History<WidgetDesign>,
    /** What Reset goes back to. */
    val start: WidgetDesign,
    /** What is stored now, so unsaved changes can be told apart. */
    val stored: WidgetDesign,
    val savedId: String? = null,
    val name: String = "",
) {
    val design get() = history.current
    val hasChanges get() = design != stored
}

data class EditorUiState(
    val draft: Draft,
    val snapshot: WidgetSnapshot,
    val widgetId: Int? = null,
    /** The size of the placed widget, once the launcher has told it. */
    val placedSize: DpSize? = null,
)

sealed interface EditorEvent {
    data class Message(@param:StringRes val text: Int) : EditorEvent
    data object WidgetSaved : EditorEvent
}

data class InstalledApp(val name: String, val packageName: String)

@HiltViewModel(assistedFactory = EditorViewModel.Factory::class)
class EditorViewModel @AssistedInject constructor(
    @Assisted private val key: EditorKey,
    savedState: SavedStateHandle,
    @param:ApplicationContext private val context: Context,
    private val designs: DesignRepository,
    private val photos: PhotoStore,
    private val pinner: WidgetPinner,
    private val updater: WidgetUpdater,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(key: EditorKey): EditorViewModel
    }

    private val draft = MutableStateFlow(savedState.get<Bundle>(DRAFT)?.getString(DRAFT)?.let { Json.decodeFromString<Draft>(it) })
    private val eventChannel = Channel<EditorEvent>(Channel.BUFFERED)
    val events: Flow<EditorEvent> = eventChannel.receiveAsFlow()

    /** The slider being dragged. All its changes are one step to undo. */
    private var sliding: String? = null

    /** Null until the design has been read. */
    val state: StateFlow<EditorUiState?> = combine(draft, updater.snapshots) { draft, snapshot ->
        draft?.let { EditorUiState(it, snapshot, key.widgetId, key.widgetId?.let { id -> AppWidgetManager.getInstance(context).placedSize(id) }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        savedState.setSavedStateProvider(DRAFT) { Bundle().apply { putString(DRAFT, draft.value?.let { Json.encodeToString(it) }) } }
        if (draft.value == null) viewModelScope.launch { draft.value = open() }
    }

    private suspend fun open(): Draft {
        val saved = key.savedId?.let { id -> designs.saved.first().firstOrNull { it.id == id } }
        val placed = key.widgetId?.let { id -> designs.placed.first()[id] ?: pinner.requested?.takeIf { it.kind == key.kind } }
        val design = saved?.design ?: placed ?: if (key.widgetId != null) WidgetDesign(key.kind) else key.preset.design(key.kind)
        return Draft(History(design), start = design, stored = design, savedId = saved?.id, name = saved?.name ?: key.preset.title.takeIf { key.widgetId == null }.orEmpty())
    }

    fun change(new: (WidgetDesign) -> WidgetDesign) {
        sliding = null
        edit { it.change(new(it.current)) }
    }

    /** For a slider: call this for every value on the way, and [slideDone] at the end. */
    fun slide(slider: String, new: (WidgetDesign) -> WidgetDesign) {
        val merge = sliding == slider
        val before = draft.value?.design
        edit { it.change(new(it.current), merge) }
        if (draft.value?.design != before) sliding = slider
    }

    fun slideDone() {
        sliding = null
    }

    fun undo() = edit { it.undo() }

    fun redo() = edit { it.redo() }

    fun reset() = draft.value?.start?.let { start -> change { start } }

    fun surprise() = change { it.surprise() }

    private fun edit(change: (History<WidgetDesign>) -> History<WidgetDesign>) =
        draft.update { it?.copy(history = change(it.history)) }

    fun usePhoto(uri: Uri) {
        viewModelScope.launch {
            val file = photos.add(uri) ?: return@launch eventChannel.send(EditorEvent.Message(R.string.photo_failed))
            change { design ->
                val old = design.background as? Background.Photo
                design.copy(background = old?.copy(file = file) ?: Background.Photo(file))
            }
        }
    }

    fun saveWidget() {
        val widgetId = key.widgetId ?: return
        val design = draft.value?.design ?: return
        viewModelScope.launch {
            designs.place(widgetId, design)
            draft.update { it?.copy(stored = design) }
            updater.updateAll()
            eventChannel.send(EditorEvent.WidgetSaved)
        }
    }

    /** Stores a new design under [name], or the changes to the one that was opened. */
    fun saveDesign(name: String? = null) {
        val now = draft.value ?: return
        viewModelScope.launch {
            val id = now.savedId.takeIf { name == null }
            val saved = if (id == null) designs.save(name ?: now.name, now.design) else designs.save(now.name, now.design, id)
            // A placed widget keeps its own copy, so saving a design doesn't save the widget.
            if (key.widgetId == null) draft.update { it?.copy(stored = now.design, savedId = saved.id, name = saved.name) }
            eventChannel.send(EditorEvent.Message(if (id == null) R.string.design_saved else R.string.design_changed))
        }
    }

    fun addToHome() {
        val now = state.value ?: return
        viewModelScope.launch {
            if (!pinner.pin(now.draft.design, now.snapshot)) eventChannel.send(EditorEvent.Message(R.string.pin_unsupported))
        }
    }

    /** The apps with an icon in the launcher, by name. */
    suspend fun installedApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val packages = context.packageManager
        packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { InstalledApp(it.loadLabel(packages).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }.sortedBy { it.name.lowercase() }
    }

    private companion object {
        const val DRAFT = "draft"
    }
}
