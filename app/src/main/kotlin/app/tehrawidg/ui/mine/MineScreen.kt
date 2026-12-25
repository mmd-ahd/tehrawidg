package app.tehrawidg.ui.mine

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tehrawidg.R
import app.tehrawidg.data.SavedDesign
import app.tehrawidg.ui.common.EmptyCat
import app.tehrawidg.ui.common.Note
import app.tehrawidg.ui.common.ScreenTitle
import app.tehrawidg.ui.common.SideButton
import app.tehrawidg.ui.editor.EditorKey
import app.tehrawidg.ui.editor.NameDialog
import app.tehrawidg.ui.editor.label
import app.tehrawidg.ui.gallery.CardGrid
import app.tehrawidg.ui.gallery.DesignCard
import app.tehrawidg.ui.gallery.DesignCardType

@Composable
fun MineRoute(onEdit: (EditorKey) -> Unit, onOpenGallery: () -> Unit, viewModel: MineViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var exporting by rememberSaveable { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        val design = state?.saved?.firstOrNull { it.id == exporting }
        if (uri != null && design != null) viewModel.export(design, uri)
        exporting = null
    }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(viewModel::import) }
    LifecycleStartEffect(viewModel) {
        viewModel.lookAgain()
        onStopOrDispose {}
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MineEvent.Message -> snackbar.showSnackbar(resources.getString(event.text, event.name), duration = SnackbarDuration.Long)
                is MineEvent.Deleted -> {
                    val result = snackbar.showSnackbar(
                        resources.getString(R.string.deleted_design, event.design.name), resources.getString(R.string.undo), duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(event.design)
                }
                is MineEvent.Dropped -> {
                    val name = resources.getString(event.widget.design.kind.label)
                    val result = snackbar.showSnackbar(resources.getString(R.string.removed_place, name), resources.getString(R.string.undo), duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDrop(event.widget)
                }
            }
        }
    }
    state?.let {
        MineScreen(
            it, snackbar, onEdit, onOpenGallery,
            onImport = { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            onExport = { design ->
                exporting = design.id
                export.launch(fileName(design.name))
            },
            onDuplicate = { design -> viewModel.duplicate(design, resources.getString(R.string.copy_name, design.name)) },
            onRename = viewModel::rename,
            onDelete = viewModel::delete,
            onPlaceAgain = viewModel::placeAgain,
            onDrop = viewModel::drop,
        )
    }
}

private fun fileName(name: String) = name.map { if (it.isLetterOrDigit() || it in " -_") it else '-' }.joinToString("") + ".tehrawidg.json"

@Composable
fun MineScreen(
    state: MineUiState,
    snackbar: SnackbarHostState,
    onEdit: (EditorKey) -> Unit,
    onOpenGallery: () -> Unit,
    onImport: () -> Unit,
    onExport: (SavedDesign) -> Unit,
    onDuplicate: (SavedDesign) -> Unit,
    onRename: (SavedDesign, String) -> Unit,
    onDelete: (SavedDesign) -> Unit,
    onPlaceAgain: (PlacedWidget) -> Unit,
    onDrop: (PlacedWidget) -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        CardGrid(insets) {
            line("title") { ScreenTitle(stringResource(R.string.mine_title), Modifier.padding(top = 24.dp)) }
            line("placed") { Section(stringResource(R.string.mine_placed)) }
            if (state.placed.isEmpty()) {
                line("placed empty") {
                    Column {
                        EmptyCat(Modifier.padding(vertical = 8.dp))
                        Note(stringResource(R.string.mine_placed_empty))
                    }
                }
                line("open gallery") { Box { SideButton(stringResource(R.string.open_gallery), onOpenGallery) } }
            }
            items(state.placed, key = { "widget ${it.id}" }, contentType = { DesignCardType }) { widget ->
                val kind = widget.design.kind
                val place = state.snapshot.forDesign(widget.design).place?.name
                DesignCard(
                    widget.design, state.snapshot,
                    title = stringResource(kind.label),
                    detail = if (kind.hasPlace && place != null) place else widget.size?.let { "${it.width.value.toInt()} × ${it.height.value.toInt()} dp" }.orEmpty(),
                    onClick = { onEdit(EditorKey(kind, widgetId = widget.id)) },
                )
            }
            if (state.lost.isNotEmpty()) line("lost") {
                Column {
                    Section(stringResource(R.string.mine_lost))
                    Note(stringResource(R.string.mine_lost_note))
                }
            }
            items(state.lost, key = { "lost ${it.id}" }, contentType = { DesignCardType }) { widget ->
                val name = stringResource(widget.design.kind.label)
                DesignCard(widget.design, state.snapshot, name, stringResource(R.string.place_again), { onPlaceAgain(widget) }, Modifier.animateItem()) {
                    Menu(name, R.string.place_again to { onPlaceAgain(widget) }, R.string.remove to { onDrop(widget) })
                }
            }
            line("saved") {
                Section(stringResource(R.string.mine_saved)) { TextButton(onImport) { Text(stringResource(R.string.import_design)) } }
            }
            if (state.saved.isEmpty()) line("saved empty") { Note(stringResource(R.string.mine_saved_empty)) }
            items(state.saved, key = { it.id }, contentType = { DesignCardType }) { saved ->
                DesignCard(
                    saved.design, state.snapshot, saved.name, stringResource(saved.design.kind.label),
                    onClick = { onEdit(EditorKey(saved.design.kind, savedId = saved.id)) },
                    modifier = Modifier.animateItem(),
                ) {
                    Menu(
                        saved.name, R.string.duplicate to { onDuplicate(saved) }, R.string.rename to { renaming = saved.id },
                        R.string.export to { onExport(saved) }, R.string.delete to { onDelete(saved) },
                    )
                }
            }
        }
    }
    state.saved.firstOrNull { it.id == renaming }?.let { design ->
        NameDialog(design.name, { renaming = null; onRename(design, it) }, { renaming = null })
    }
}

private fun LazyGridScope.line(key: String, content: @Composable () -> Unit) = item(key, span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun Section(title: String, action: @Composable () -> Unit = {}) = Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    action()
}

@Composable
private fun Menu(name: String, vararg actions: Pair<Int, () -> Unit>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.place_options, name)) }
        DropdownMenu(open, { open = false }) {
            for ((text, action) in actions) {
                DropdownMenuItem({ Text(stringResource(text)) }, { open = false; action() })
            }
        }
    }
}
