package app.tehrawidg.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tehrawidg.R
import app.tehrawidg.domain.design.DesignFile
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.ui.common.Choice
import app.tehrawidg.ui.common.MainButton
import app.tehrawidg.ui.common.Note
import app.tehrawidg.ui.common.SideButton
import app.tehrawidg.ui.common.Wallpaper
import app.tehrawidg.ui.common.WidgetPreview

@Composable
fun EditorRoute(key: EditorKey, onClose: () -> Unit, onWidgetSaved: () -> Unit = onClose) {
    val viewModel = hiltViewModel<EditorViewModel, EditorViewModel.Factory> { it.create(key) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val pickPhoto = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let(viewModel::usePhoto) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.Message -> snackbar.showSnackbar(resources.getString(event.text), duration = SnackbarDuration.Long)
                EditorEvent.WidgetSaved -> onWidgetSaved()
            }
        }
    }
    val edits = remember(viewModel) {
        DesignEdits(
            viewModel::change, viewModel::slide, viewModel::slideDone,
            choosePhoto = { pickPhoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            installedApps = viewModel::installedApps,
        )
    }
    state?.let {
        EditorScreen(
            it, edits, snackbar, onClose,
            onUndo = viewModel::undo, onRedo = viewModel::redo, onReset = { viewModel.reset() }, onSurprise = viewModel::surprise,
            onAddToHome = viewModel::addToHome, onSaveWidget = viewModel::saveWidget, onSaveDesign = viewModel::saveDesign,
        )
    }
}

private enum class PreviewSize(val label: Int, val size: DpSize) {
    SMALL(R.string.size_small, DpSize(172.dp, 200.dp)),
    MEDIUM(R.string.size_medium, DpSize(360.dp, 200.dp)),
    LARGE(R.string.size_large, DpSize(360.dp, 420.dp)),
}

@Composable
fun EditorScreen(
    state: EditorUiState,
    edits: DesignEdits,
    snackbar: SnackbarHostState,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onSurprise: () -> Unit,
    onAddToHome: () -> Unit,
    onSaveWidget: () -> Unit,
    onSaveDesign: (String?) -> Unit,
    startTab: EditorTab = EditorTab.SCENE,
) {
    val draft = state.draft
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    val leave = { if (draft.hasChanges) discarding = true else onClose() }
    BackHandler(enabled = draft.hasChanges) { discarding = true }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
            val stage: @Composable (Modifier) -> Unit = { modifier -> PreviewStage(state, modifier) }
            val header: @Composable () -> Unit = { Header(draft, leave, onUndo, onRedo, onReset) }
            val controls: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier) {
                    PrimaryScrollableTabRow(tab.ordinal, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
                        for (one in EditorTab.entries) Tab(one == tab, { tab = one }, text = { Text(stringResource(one.title)) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(Modifier.weight(1f)) {
                        key(tab) {
                            EditorControls(tab, draft.design, state.snapshot.places, edits, Modifier.fillMaxSize().verticalScroll(rememberScrollState()))
                        }
                        // Here and not at the bottom of the screen, where it would cover the buttons.
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                    }
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val existing = state.widgetId == null && draft.savedId != null
                        SideButton(
                            stringResource(if (existing) R.string.save_changes else R.string.save_design),
                            { if (existing) onSaveDesign(null) else naming = true },
                            Modifier.weight(1f).fillMaxHeight(), enabled = !existing || draft.hasChanges,
                        )
                        val button = Modifier.weight(1.4f).fillMaxHeight()
                        if (state.widgetId != null) MainButton(stringResource(R.string.save_widget), onSaveWidget, button)
                        else MainButton(stringResource(R.string.add_to_home), onAddToHome, button)
                    }
                }
            }
            val stageHeight = minOf(maxHeight * 0.34f, 300.dp)
            // Side by side when there is width to spare, or too little height to stack.
            if (maxWidth >= 720.dp || (maxWidth >= 560.dp && maxHeight < 480.dp)) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        header()
                        stage(Modifier.weight(1f))
                        SurpriseButton(onSurprise, Modifier.align(Alignment.CenterHorizontally))
                    }
                    controls(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    header()
                    stage(Modifier.height(stageHeight))
                    SurpriseButton(onSurprise, Modifier.align(Alignment.CenterHorizontally))
                    controls(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }

    if (discarding) {
        AlertDialog(
            onDismissRequest = { discarding = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = { TextButton({ discarding = false; onClose() }) { Text(stringResource(R.string.discard)) } },
            dismissButton = { TextButton({ discarding = false }) { Text(stringResource(R.string.keep_editing)) } },
        )
    }
    if (naming) NameDialog(draft.name.ifEmpty { stringResource(R.string.name_default) }, { naming = false; onSaveDesign(it) }, { naming = false })
}

@Composable
private fun Header(draft: Draft, onBack: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit, onReset: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
        Text(
            stringResource(if (draft.design.kind == WidgetKind.WEATHER) R.string.editor_weather else R.string.editor_clock),
            Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        IconButton(onUndo, enabled = draft.history.canUndo) { Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.undo)) }
        IconButton(onRedo, enabled = draft.history.canRedo) { Icon(painterResource(R.drawable.ic_redo), stringResource(R.string.redo)) }
        TextButton(onReset, enabled = draft.design != draft.start) { Text(stringResource(R.string.reset)) }
    }
}

@Composable
private fun SurpriseButton(onClick: () -> Unit, modifier: Modifier) = TextButton(onClick, modifier) {
    Icon(painterResource(R.drawable.ic_surprise), contentDescription = null, Modifier.padding(end = 8.dp))
    Text(stringResource(R.string.surprise_me))
}

/** The widget on a stand-in wallpaper, because apps can't read the real one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewStage(state: EditorUiState, modifier: Modifier) {
    var chosen by rememberSaveable { mutableStateOf(PreviewSize.MEDIUM) }
    val night = isSystemInDarkTheme()
    var dark by rememberSaveable { mutableStateOf(night) }
    val size = state.placedSize ?: chosen.size
    val description = stringResource(R.string.preview_of, stringResource(state.draft.design.kind.label))
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Wallpaper(dark, Modifier.matchParentSize())
            val scale = minOf(1f, (maxWidth - 24.dp) / size.width, (maxHeight - 24.dp) / size.height)
            WidgetPreview(state.draft.design, state.snapshot, size, description, scale = scale)
            IconButton(
                { dark = !dark }, Modifier.align(Alignment.BottomEnd),
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground),
            ) { Icon(painterResource(R.drawable.ic_wallpaper), stringResource(if (dark) R.string.wallpaper_light else R.string.wallpaper_dark)) }
        }
        if (state.placedSize == null) {
            val title = stringResource(R.string.preview_size)
            Choice(PreviewSize.entries, chosen, { stringResource(it.label) }, { chosen = it }, Modifier.align(Alignment.CenterHorizontally).semantics { contentDescription = title })
        } else if (state.widgetId != null) {
            Note(stringResource(R.string.size_placed), Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 16.dp))
        }
    }
}

@Composable
fun NameDialog(start: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(start) }
    val clean = DesignFile.cleanName(name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.name_title)) },
        text = {
            OutlinedTextField(
                name, { name = it.take(DesignFile.MAX_NAME) },
                label = { Text(stringResource(R.string.name_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { if (clean.isNotEmpty()) onSave(clean) },
            )
        },
        confirmButton = { TextButton({ onSave(clean) }, enabled = clean.isNotEmpty()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
